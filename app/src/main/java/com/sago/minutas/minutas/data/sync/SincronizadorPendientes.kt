package com.sago.minutas.minutas.data.sync

import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.minutas.data.local.MinutaDao
import com.sago.minutas.minutas.data.local.MinutaEntity
import com.sago.minutas.minutas.data.local.parteFoto
import com.sago.minutas.minutas.data.remote.dto.ActividadesDto
import com.sago.minutas.minutas.data.remote.dto.NuevaMinutaDto
import java.io.File
import javax.inject.Inject

enum class ResultadoSincronizacion {
    /** No quedan pendientes que subir (o quedaron marcadas con error no recuperable). */
    COMPLETADA,

    /** Sin red o error del servidor: conviene reintentar con backoff. */
    REINTENTAR,

    /** 401: la sesion no sirve; reintentar no cambia nada hasta que el usuario vuelva a entrar. */
    SESION_INVALIDA,
}

/**
 * Sube las minutas locales con `pendienteSync = true` y despues las fotos con
 * `fotoPendiente = true` (WP18).
 *
 * Cada `POST` de minuta lleva el `id` local como `idLocal`, asi que repetir un envio (por
 * ejemplo tras perder la respuesta) no crea duplicados: el backend responde 200 con la minuta
 * ya guardada. La foto se sube cuando la minuta ya existe en el servidor.
 */
class SincronizadorPendientes @Inject constructor(
    private val dao: MinutaDao,
    private val remota: MinutaRemotaSync,
) {

    suspend fun ejecutar(): ResultadoSincronizacion {
        while (true) {
            val pendiente = dao.pendientesParaSincronizar().firstOrNull()
            if (pendiente != null) {
                when (val resultado = remota.crear(pendiente.aDto())) {
                    is ApiResult.Success -> {
                        val minuta = resultado.data
                        dao.marcarSincronizada(
                            id = pendiente.id,
                            estatus = minuta.estatus,
                            fotoUrl = minuta.fotoUrl,
                            createdAt = minuta.createdAt,
                            updatedAt = minuta.updatedAt,
                            intentosSync = pendiente.intentosSync + 1,
                        )
                    }

                    ApiResult.NetworkError, is ApiResult.UnknownError -> {
                        dao.incrementarIntentos(pendiente.id)
                        return ResultadoSincronizacion.REINTENTAR
                    }

                    is ApiResult.HttpError -> when {
                        resultado.status == 401 -> {
                            dao.incrementarIntentos(pendiente.id)
                            return ResultadoSincronizacion.SESION_INVALIDA
                        }
                        resultado.status >= 500 -> {
                            dao.incrementarIntentos(pendiente.id)
                            return ResultadoSincronizacion.REINTENTAR
                        }
                        else -> dao.marcarError(
                            id = pendiente.id,
                            error = "${resultado.code}: ${resultado.message}",
                        )
                    }
                }
                continue
            }

            val conFoto = dao.fotosPendientes().firstOrNull()
                ?: return ResultadoSincronizacion.COMPLETADA
            cuandoSubaLaFoto(conFoto)?.let { return it }
        }
    }

    /** Sube la foto de una fila ya sincronizada. Devuelve un resultado distinto de null si hay que parar. */
    private suspend fun cuandoSubaLaFoto(fila: MinutaEntity): ResultadoSincronizacion? {
        val archivo = fila.fotoLocal?.let(::File)
        if (archivo == null || !archivo.isFile) {
            dao.marcarError(fila.id, "foto local no encontrada")
            return null
        }

        return when (val resultado = remota.subirFoto(fila.id, parteFoto(archivo))) {
            is ApiResult.Success -> {
                val url = resultado.data.fotoUrl
                if (url != null) {
                    dao.marcarFotoSubida(fila.id, url)
                } else {
                    dao.marcarError(fila.id, "la API no devolvio fotoUrl")
                }
                null
            }

            ApiResult.NetworkError, is ApiResult.UnknownError -> {
                dao.incrementarIntentos(fila.id)
                ResultadoSincronizacion.REINTENTAR
            }

            is ApiResult.HttpError -> when {
                resultado.status == 401 -> {
                    dao.incrementarIntentos(fila.id)
                    ResultadoSincronizacion.SESION_INVALIDA
                }
                resultado.status >= 500 -> {
                    dao.incrementarIntentos(fila.id)
                    ResultadoSincronizacion.REINTENTAR
                }
                else -> {
                    dao.marcarError(fila.id, "foto ${resultado.code}: ${resultado.message}")
                    null
                }
            }
        }
    }
}

internal fun MinutaEntity.aDto(): NuevaMinutaDto = NuevaMinutaDto(
    cliente = clienteNombre ?: cliente.orEmpty(),
    vendedor = vendedorNombre ?: vendedor.orEmpty(),
    clienteId = clienteId,
    vendedorId = vendedorId,
    fecha = fecha,
    hora = hora,
    detalles = detalles,
    actividades = ActividadesDto(
        talachear = talachear,
        semaforear = semaforear,
        recolectarDesecho = recolectarDesecho,
        recolectarRenovado = recolectarRenovado,
    ),
    latitud = latitud,
    longitud = longitud,
    ubicacionTexto = ubicacionTexto,
    idLocal = id,
)

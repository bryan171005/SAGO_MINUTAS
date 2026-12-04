package com.sago.minutas.minutas.data.sync

import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.minutas.data.local.MinutaDao
import com.sago.minutas.minutas.data.local.MinutaEntity
import com.sago.minutas.minutas.data.remote.dto.ActividadesDto
import com.sago.minutas.minutas.data.remote.dto.NuevaMinutaDto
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
 * Sube las minutas locales con `pendienteSync = true`. Cada `POST` lleva el `id` local como
 * `idLocal`, asi que repetir un envio (por ejemplo tras perder la respuesta) no crea duplicados:
 * el backend responde 200 con la minuta ya guardada.
 */
class SincronizadorPendientes @Inject constructor(
    private val dao: MinutaDao,
    private val remota: MinutaRemotaSync,
) {

    suspend fun ejecutar(): ResultadoSincronizacion {
        while (true) {
            val pendiente = dao.pendientesParaSincronizar().firstOrNull()
                ?: return ResultadoSincronizacion.COMPLETADA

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

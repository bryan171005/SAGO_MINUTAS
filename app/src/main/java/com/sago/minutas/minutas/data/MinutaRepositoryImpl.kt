package com.sago.minutas.minutas.data

import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.core.network.map
import com.sago.minutas.core.network.safeApiCall
import com.sago.minutas.core.session.SessionManager
import com.sago.minutas.minutas.data.local.MinutaDao
import com.sago.minutas.minutas.data.local.toDomain as entidadToDomain
import com.sago.minutas.minutas.data.local.toEntity
import com.sago.minutas.minutas.data.remote.MinutaApi
import com.sago.minutas.minutas.data.remote.dto.CambioEstatusDto
import com.sago.minutas.minutas.data.remote.dto.ResumenRequestDto
import com.sago.minutas.minutas.data.remote.dto.toDomain as dtoToDomain
import com.sago.minutas.minutas.data.remote.dto.toDto
import com.sago.minutas.minutas.domain.FiltroMinutas
import com.sago.minutas.minutas.domain.ListaMinutas
import com.sago.minutas.minutas.domain.Minuta
import com.sago.minutas.minutas.domain.MinutaRepository
import com.sago.minutas.minutas.domain.NuevaMinuta
import com.sago.minutas.minutas.domain.Sincronizador
import com.sago.minutas.minutas.domain.Ubicacion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import okhttp3.MultipartBody
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import javax.inject.Inject

class MinutaRepositoryImpl @Inject constructor(
    private val minutaApi: MinutaApi,
    private val minutaDao: MinutaDao,
    private val sessionManager: SessionManager,
    private val sincronizador: Sincronizador,
) : MinutaRepository {

    // --- Lectura local (offline-first, WP16) ---

    override fun observarMinutas(filtro: FiltroMinutas): Flow<List<Minuta>> =
        minutaDao.observar(filtro.vendedor, filtro.estatus)
            .map { filas -> filas.map { it.entidadToDomain() } }

    override fun observarMinuta(id: String): Flow<Minuta?> =
        minutaDao.observarPorId(id).map { fila -> fila?.entidadToDomain() }

    override suspend fun refrescar(filtro: FiltroMinutas): ApiResult<Unit> {
        val result = safeApiCall {
            minutaApi.listar(
                page = 1,
                limit = LIMITE_REFRESCO,
                estatus = filtro.estatus,
                vendedor = filtro.vendedor,
            )
        }
        return when (result) {
            is ApiResult.Success -> {
                guardarRefresco(result.data.items.map { it.dtoToDomain() })
                ApiResult.Success(Unit)
            }
            ApiResult.NetworkError -> ApiResult.NetworkError
            is ApiResult.HttpError -> result
            is ApiResult.UnknownError -> result
        }
    }

    override suspend fun refrescarMinuta(id: String): ApiResult<Unit> {
        // Una fila local aun no existe en el servidor: pedirla daria 404 (o error de red
        // sin conexion) y la UI mostraria un error sobre una minuta que si esta en Room.
        if (minutaDao.obtenerPorId(id)?.pendienteSync == true) {
            return ApiResult.Success(Unit)
        }
        val result = safeApiCall { minutaApi.obtener(id = id) }
        return when (result) {
            is ApiResult.Success -> {
                guardarRefresco(listOf(result.data.minuta.dtoToDomain()))
                ApiResult.Success(Unit)
            }
            ApiResult.NetworkError -> ApiResult.NetworkError
            is ApiResult.HttpError -> result
            is ApiResult.UnknownError -> result
        }
    }

    override suspend fun crearLocal(nuevaMinuta: NuevaMinuta): Minuta {
        val sesion = sessionManager.session.firstOrNull()
        val ahora = ahoraIsoUtc()
        val minuta = Minuta(
            id = UUID.randomUUID().toString(),
            cliente = nuevaMinuta.cliente,
            vendedor = nuevaMinuta.vendedor,
            clienteId = nuevaMinuta.clienteId,
            clienteNombre = nuevaMinuta.cliente,
            vendedorId = nuevaMinuta.vendedorId ?: sesion?.uid,
            vendedorNombre = nuevaMinuta.vendedor,
            fecha = nuevaMinuta.fecha,
            fechaISO = fechaAIso(nuevaMinuta.fecha),
            hora = nuevaMinuta.hora,
            detalles = nuevaMinuta.detalles,
            actividades = nuevaMinuta.actividades,
            estatus = ESTATUS_PENDIENTE,
            fotoUrl = null,
            ubicacion = if (
                nuevaMinuta.latitud != null ||
                nuevaMinuta.longitud != null ||
                nuevaMinuta.ubicacionTexto != null
            ) {
                Ubicacion(
                    latitud = nuevaMinuta.latitud,
                    longitud = nuevaMinuta.longitud,
                    texto = nuevaMinuta.ubicacionTexto,
                )
            } else {
                null
            },
            createdAt = ahora,
            updatedAt = ahora,
            pendienteSync = true,
            fotoLocal = null,
        )
        minutaDao.upsert(minuta.toEntity(pendienteSync = true))
        sincronizador.encolarSincronizacion()
        return minuta
    }

    override suspend fun reintentarPendientes() {
        minutaDao.limpiarErrores()
        sincronizador.reintentarPendientes()
    }

    override suspend fun registrarFotoLocal(id: String, ruta: String) {
        // El encolado lo decide AdjuntarFotoUseCase: si la minuta ya existe en la API se
        // intenta subir en la misma llamada y solo se encola si esa subida falla.
        minutaDao.registrarFotoLocal(id, ruta)
    }

    override suspend fun reintentarFoto(id: String) {
        minutaDao.reintentarFoto(id)
        sincronizador.encolarSincronizacion()
    }

    // --- Operaciones contra la API (se conservan de WP13) ---

    override suspend fun listar(
        page: Int,
        limit: Int,
        estatus: String?,
        cliente: String?,
        vendedor: String?,
    ): ApiResult<ListaMinutas> = safeApiCall {
        minutaApi.listar(
            page = page,
            limit = limit,
            estatus = estatus,
            cliente = cliente,
            vendedor = vendedor,
        )
    }.map { response ->
        response.dtoToDomain()
    }

    override suspend fun obtener(id: String): ApiResult<Minuta> = safeApiCall {
        minutaApi.obtener(id = id)
    }.map { response ->
        response.minuta.dtoToDomain()
    }

    override suspend fun crear(nuevaMinuta: NuevaMinuta): ApiResult<Minuta> {
        val vendedorId = sessionManager.session.firstOrNull()?.uid
        return safeApiCall {
            minutaApi.crear(body = nuevaMinuta.toDto(vendedorId = vendedorId))
        }.map { response ->
            response.minuta.dtoToDomain()
        }
    }

    override suspend fun cambiarEstatus(id: String, estatus: String): ApiResult<Minuta> {
        val result = safeApiCall {
            minutaApi.cambiarEstatus(
                id = id,
                body = CambioEstatusDto(estatus = estatus),
            )
        }.map { response ->
            response.minuta.dtoToDomain()
        }
        if (result is ApiResult.Success) {
            guardarRespuestaServidor(result.data)
        }
        return result
    }

    override suspend fun subirFoto(id: String, foto: MultipartBody.Part): ApiResult<Minuta> {
        val result = safeApiCall {
            minutaApi.subirFoto(id = id, foto = foto)
        }.map { response ->
            response.minuta.dtoToDomain()
        }
        if (result is ApiResult.Success) {
            guardarRespuestaServidor(result.data)
            result.data.fotoUrl?.let { url -> minutaDao.marcarFotoSubida(id, url) }
        }
        return result
    }

    override suspend fun generarResumen(id: String, forzar: Boolean): ApiResult<Minuta> {
        val result = safeApiCall {
            minutaApi.generarResumen(id = id, body = ResumenRequestDto(forzar = forzar))
        }.map { response ->
            response.minuta.dtoToDomain()
        }
        if (result is ApiResult.Success) {
            guardarRespuestaServidor(result.data)
            // `marcarSincronizada` no toca las columnas del resumen; se guardan aparte (WP23).
            minutaDao.guardarResumen(
                id = result.data.id,
                resumen = result.data.resumenIA,
                resumenAt = result.data.resumenIAAt,
            )
        }
        return result
    }

    /** Upsert del refresco: nunca pisa filas que aun no confirma el servidor. */
    private suspend fun guardarRefresco(minutas: List<Minuta>) {
        if (minutas.isEmpty()) return
        val pendientes = minutaDao.idsPendientesDeSync().toSet()
        val filas = minutas
            .filterNot { it.id in pendientes }
            .map { minuta ->
                val actual = minutaDao.obtenerPorId(minuta.id)
                minuta.toEntity(
                    fotoLocal = actual?.fotoLocal,
                    fotoPendiente = actual?.fotoPendiente ?: false,
                    intentosSync = actual?.intentosSync ?: 0,
                )
            }
        if (filas.isNotEmpty()) {
            minutaDao.upsertAll(filas)
        }
    }

    /** Copia a Room la respuesta de la API conservando la foto local y el contador de intentos. */
    private suspend fun guardarRespuestaServidor(minuta: Minuta) {
        val actual = minutaDao.obtenerPorId(minuta.id)
        if (actual == null) {
            minutaDao.upsert(minuta.toEntity())
        } else if (actual.pendienteSync) {
            // Una fila local no deja de ser pendiente porque el servidor responda a otra
            // operacion; solo el sincronizador (WP17) limpia ese flag.
            minutaDao.upsert(
                minuta.toEntity(
                    pendienteSync = true,
                    fotoLocal = actual.fotoLocal,
                    fotoPendiente = actual.fotoPendiente,
                    intentosSync = actual.intentosSync,
                )
            )
        } else {
            minutaDao.marcarSincronizada(
                id = minuta.id,
                estatus = minuta.estatus,
                fotoUrl = minuta.fotoUrl,
                createdAt = minuta.createdAt,
                updatedAt = minuta.updatedAt,
                intentosSync = actual.intentosSync,
            )
        }
    }

    companion object {
        private const val ESTATUS_PENDIENTE = "Pendiente"
        private const val LIMITE_REFRESCO = 100

        private fun ahoraIsoUtc(): String {
            val formato = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            formato.timeZone = TimeZone.getTimeZone("UTC")
            return formato.format(Date())
        }

        /**
         * Acepta los dos formatos que documenta el formulario (y que valida el backend):
         * `dd/MM/yyyy` y `yyyy-MM-dd`. Devuelve `null` si el texto no es una fecha real.
         */
        private fun fechaAIso(fecha: String): String? {
            val limpia = fecha.trim()
            if (limpia.isEmpty()) return null
            for (patron in FORMATOS_FECHA_ENTRADA) {
                val posicion = ParsePosition(0)
                val entrada = SimpleDateFormat(patron, Locale.US).apply { isLenient = false }
                val parsed = entrada.parse(limpia, posicion) ?: continue
                if (posicion.index != limpia.length) continue
                return SimpleDateFormat(FORMATO_FECHA_ISO, Locale.US).format(parsed)
            }
            return null
        }

        private val FORMATOS_FECHA_ENTRADA = listOf("dd/MM/yyyy", "yyyy-MM-dd")
        private const val FORMATO_FECHA_ISO = "yyyy-MM-dd"
    }
}

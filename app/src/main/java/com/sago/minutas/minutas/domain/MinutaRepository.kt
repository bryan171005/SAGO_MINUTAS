package com.sago.minutas.minutas.domain

import com.sago.minutas.core.network.ApiResult
import kotlinx.coroutines.flow.Flow
import okhttp3.MultipartBody

interface MinutaRepository {

    // --- Lectura local (offline-first, WP16) ---

    fun observarMinutas(filtro: FiltroMinutas): Flow<List<Minuta>>

    fun observarMinuta(id: String): Flow<Minuta?>

    /** Trae la pagina de la API y la mezcla con Room sin pisar filas pendientes. */
    suspend fun refrescar(filtro: FiltroMinutas): ApiResult<Unit>

    /** Refresca una sola minuta desde la API y actualiza su fila local. */
    suspend fun refrescarMinuta(id: String): ApiResult<Unit>

    /** Crea la minuta solo en Room (`pendienteSync = true`) y encola su sincronizacion. */
    suspend fun crearLocal(nuevaMinuta: NuevaMinuta): Minuta

    /** Reintento manual de las minutas pendientes. */
    suspend fun reintentarPendientes()

    /** Deja constancia de la foto local; el worker la subira cuando la minuta exista en la API. */
    suspend fun registrarFotoLocal(id: String, ruta: String)

    /** Reintento manual de la foto de una minuta ya sincronizada. */
    suspend fun reintentarFoto(id: String)

    // --- Operaciones contra la API (se conservan de WP13) ---

    suspend fun listar(
        page: Int = 1,
        limit: Int = 20,
        estatus: String? = null,
        cliente: String? = null,
        vendedor: String? = null,
    ): ApiResult<ListaMinutas>

    suspend fun obtener(id: String): ApiResult<Minuta>

    suspend fun crear(nuevaMinuta: NuevaMinuta): ApiResult<Minuta>

    suspend fun cambiarEstatus(id: String, estatus: String): ApiResult<Minuta>

    suspend fun subirFoto(id: String, foto: MultipartBody.Part): ApiResult<Minuta>

    /**
     * Genera (o reutiliza, salvo [forzar]) el resumen IA de una minuta ya sincronizada y lo
     * guarda en Room (WP23).
     */
    suspend fun generarResumen(id: String, forzar: Boolean = false): ApiResult<Minuta>
}

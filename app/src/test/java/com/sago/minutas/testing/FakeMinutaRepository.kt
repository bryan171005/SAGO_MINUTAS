package com.sago.minutas.testing

import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.minutas.domain.Actividades
import com.sago.minutas.minutas.domain.FiltroMinutas
import com.sago.minutas.minutas.domain.ListaMinutas
import com.sago.minutas.minutas.domain.Meta
import com.sago.minutas.minutas.domain.Minuta
import com.sago.minutas.minutas.domain.MinutaRepository
import com.sago.minutas.minutas.domain.NuevaMinuta
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import okhttp3.MultipartBody

/**
 * Repositorio de minutas para tests JVM. Permite fijar la respuesta de cada operación y, opcionalmente,
 * dejar la petición colgada con [bloqueo] para probar guardias de "petición en curso".
 */
class FakeMinutaRepository : MinutaRepository {

    var listarResult: ApiResult<ListaMinutas> = ApiResult.Success(ListaMinutas(emptyList(), metaVacia()))
    var obtenerResult: ApiResult<Minuta>? = null
    var crearResult: ApiResult<Minuta>? = null
    var cambiarEstatusResult: ApiResult<Minuta>? = null
    var subirFotoResult: ApiResult<Minuta>? = null
    var generarResumenResult: ApiResult<Minuta>? = null

    /** Si no es null, cada operación espera a que se complete antes de devolver su resultado. */
    var bloqueo: CompletableDeferred<Unit>? = null

    var listarLlamadas = 0
    var cambiarEstatusLlamadas = 0
    var generarResumenLlamadas = 0
    var ultimoForzar: Boolean? = null
    var ultimoVendedor: String? = null
    var ultimoEstatus: String? = null
    var ultimoId: String? = null

    override suspend fun listar(
        page: Int,
        limit: Int,
        estatus: String?,
        cliente: String?,
        vendedor: String?,
    ): ApiResult<ListaMinutas> {
        listarLlamadas++
        ultimoVendedor = vendedor
        bloqueo?.await()
        return listarResult
    }

    override suspend fun obtener(id: String): ApiResult<Minuta> {
        ultimoId = id
        bloqueo?.await()
        return obtenerResult ?: error("obtenerResult sin configurar")
    }

    override suspend fun crear(nuevaMinuta: NuevaMinuta): ApiResult<Minuta> {
        bloqueo?.await()
        return crearResult ?: error("crearResult sin configurar")
    }

    override suspend fun cambiarEstatus(id: String, estatus: String): ApiResult<Minuta> {
        cambiarEstatusLlamadas++
        ultimoId = id
        ultimoEstatus = estatus
        bloqueo?.await()
        return cambiarEstatusResult ?: error("cambiarEstatusResult sin configurar")
    }

    override suspend fun subirFoto(id: String, foto: MultipartBody.Part): ApiResult<Minuta> {
        ultimoId = id
        bloqueo?.await()
        return subirFotoResult ?: error("subirFotoResult sin configurar")
    }

    override suspend fun generarResumen(id: String, forzar: Boolean): ApiResult<Minuta> {
        generarResumenLlamadas++
        ultimoId = id
        ultimoForzar = forzar
        bloqueo?.await()
        return generarResumenResult ?: error("generarResumenResult sin configurar")
    }

    // --- Contrato offline-first (WP16) ---

    /** Estado local simulado para los ViewModels que observan Room. */
    val minutasFlow = MutableStateFlow<List<Minuta>>(emptyList())

    var refrescarResult: ApiResult<Unit> = ApiResult.Success(Unit)
    var refrescarLlamadas = 0
    var reintentosLlamadas = 0
    var registrarFotoLlamadas = 0
    var reintentarFotoLlamadas = 0
    var crearLocalResult: Minuta? = null
    var ultimoFiltro: FiltroMinutas? = null

    override fun observarMinutas(filtro: FiltroMinutas): Flow<List<Minuta>> = minutasFlow

    override fun observarMinuta(id: String): Flow<Minuta?> =
        minutasFlow.map { lista -> lista.firstOrNull { it.id == id } }

    override suspend fun refrescar(filtro: FiltroMinutas): ApiResult<Unit> {
        refrescarLlamadas++
        ultimoFiltro = filtro
        ultimoVendedor = filtro.vendedor
        bloqueo?.await()
        return refrescarResult
    }

    override suspend fun refrescarMinuta(id: String): ApiResult<Unit> {
        refrescarLlamadas++
        ultimoId = id
        bloqueo?.await()
        return refrescarResult
    }

    override suspend fun crearLocal(nuevaMinuta: NuevaMinuta): Minuta {
        bloqueo?.await()
        return crearLocalResult ?: error("crearLocalResult sin configurar")
    }

    override suspend fun reintentarPendientes() {
        reintentosLlamadas++
        bloqueo?.await()
    }

    override suspend fun registrarFotoLocal(id: String, ruta: String) {
        registrarFotoLlamadas++
        ultimoId = id
        bloqueo?.await()
    }

    override suspend fun reintentarFoto(id: String) {
        reintentarFotoLlamadas++
        ultimoId = id
        bloqueo?.await()
    }

    companion object {
        fun metaVacia() = Meta(page = 1, limit = 20, total = 0, totalPages = 0)

        fun minuta(
            id: String = "min-1",
            cliente: String? = "Acme",
            vendedor: String? = "Juan Perez",
            estatus: String = "Pendiente",
            fecha: String = "25/11/2026",
            hora: String = "17:55:02",
            pendienteSync: Boolean = false,
        ) = Minuta(
            id = id,
            cliente = cliente,
            vendedor = vendedor,
            clienteId = "cli-1",
            clienteNombre = cliente,
            vendedorId = "uid-1",
            vendedorNombre = vendedor,
            fecha = fecha,
            fechaISO = "2026-11-25",
            hora = hora,
            detalles = "detalle de prueba",
            actividades = Actividades(talachear = true),
            estatus = estatus,
            fotoUrl = null,
            ubicacion = null,
            createdAt = null,
            updatedAt = null,
            pendienteSync = pendienteSync,
        )
    }
}

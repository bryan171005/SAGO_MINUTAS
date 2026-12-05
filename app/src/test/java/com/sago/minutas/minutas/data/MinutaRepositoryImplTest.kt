package com.sago.minutas.minutas.data

import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.core.session.Rol
import com.sago.minutas.core.session.Session
import com.sago.minutas.minutas.data.local.MinutaDao
import com.sago.minutas.minutas.data.local.MinutaEntity
import com.sago.minutas.minutas.data.remote.MinutaApi
import com.sago.minutas.minutas.data.remote.dto.ActividadesDto
import com.sago.minutas.minutas.data.remote.dto.CambioEstatusDto
import com.sago.minutas.minutas.data.remote.dto.ListaMinutasDto
import com.sago.minutas.minutas.data.remote.dto.MetaDto
import com.sago.minutas.minutas.data.remote.dto.MinutaDto
import com.sago.minutas.minutas.data.remote.dto.MinutaEnvelope
import com.sago.minutas.minutas.data.remote.dto.NuevaMinutaDto
import com.sago.minutas.minutas.data.remote.dto.ResumenRequestDto
import com.sago.minutas.minutas.domain.Actividades
import com.sago.minutas.minutas.domain.FiltroMinutas
import com.sago.minutas.minutas.domain.NuevaMinuta
import com.sago.minutas.minutas.domain.Sincronizador
import com.sago.minutas.testing.FakeSessionManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import okhttp3.MultipartBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class MinutaRepositoryImplTest {

    @Test
    fun crear_local_guarda_pendiente_y_encola() = runTest {
        val dao = FakeMinutaDao()
        val sincronizador = FakeSincronizador()
        val repo = repo(dao = dao, sincronizador = sincronizador)

        val creada = repo.crearLocal(
            NuevaMinuta(
                cliente = "Acme",
                vendedor = "Juan Perez",
                clienteId = "cli-1",
                fecha = "02/12/2026",
                hora = "20:15:00",
                detalles = "demo offline",
                actividades = Actividades(talachear = true),
            )
        )

        assertTrue(creada.id.isNotBlank())
        assertTrue(creada.pendienteSync)
        assertEquals("Pendiente", creada.estatus)
        assertEquals("uid-1", creada.vendedorId)
        assertEquals("Acme", creada.clienteNombre)
        assertEquals("2026-12-02", creada.fechaISO)

        val fila = dao.obtenerPorId(creada.id)
        assertNotNull(fila)
        assertTrue(fila!!.pendienteSync)
        assertEquals("Pendiente", fila.estatus)
        assertEquals(1, sincronizador.encolados)
    }

    @Test
    fun refrescar_no_pisa_las_filas_pendientes() = runTest {
        val dao = FakeMinutaDao().apply {
            precargar(entidad("m-1", estatus = "Pendiente", pendienteSync = true))
        }
        val api = FakeMinutaApi().apply {
            listarResultado = {
                Response.success(
                    lista(
                        minutaDto("m-1", estatus = "Autorizado"),
                        minutaDto("m-2"),
                    )
                )
            }
        }
        val repo = repo(dao = dao, api = api)

        val result = repo.refrescar(FiltroMinutas(vendedor = "Juan Perez"))

        assertTrue(result is ApiResult.Success)
        val pendiente = dao.fila("m-1")
        assertNotNull(pendiente)
        assertTrue(pendiente!!.pendienteSync)
        assertEquals("Pendiente", pendiente.estatus)
        assertNotNull(dao.fila("m-2"))
    }

    @Test
    fun refrescar_actualiza_filas_sincronizadas_y_conserva_la_foto_local() = runTest {
        val dao = FakeMinutaDao().apply {
            precargar(
                entidad(
                    id = "m-1",
                    estatus = "Pendiente",
                    pendienteSync = false,
                    fotoLocal = "/data/foto.jpg",
                )
            )
        }
        val api = FakeMinutaApi().apply {
            listarResultado = {
                Response.success(
                    lista(minutaDto("m-1", estatus = "Autorizado", fotoUrl = "https://x/foto.jpg"))
                )
            }
        }
        val repo = repo(dao = dao, api = api)

        assertTrue(repo.refrescar(FiltroMinutas(vendedor = "Juan Perez")) is ApiResult.Success)

        val fila = dao.fila("m-1")
        assertNotNull(fila)
        assertEquals("Autorizado", fila!!.estatus)
        assertFalse(fila.pendienteSync)
        assertEquals("https://x/foto.jpg", fila.fotoUrl)
        assertEquals("/data/foto.jpg", fila.fotoLocal)
    }

    @Test
    fun refrescar_con_error_de_red_no_toca_room() = runTest {
        val dao = FakeMinutaDao().apply { precargar(entidad("m-1")) }
        val api = FakeMinutaApi().apply {
            listarResultado = { throw IOException("sin red") }
        }
        val repo = repo(dao = dao, api = api)

        val result = repo.refrescar(FiltroMinutas())

        assertEquals(ApiResult.NetworkError, result)
        assertNotNull(dao.fila("m-1"))
    }

    @Test
    fun refrescar_minuta_upserta_solo_esa_fila() = runTest {
        val dao = FakeMinutaDao()
        val api = FakeMinutaApi().apply {
            obtenerResultado = {
                Response.success(MinutaEnvelope(minutaDto("m-9", estatus = "Autorizado")))
            }
        }
        val repo = repo(dao = dao, api = api)

        assertTrue(repo.refrescarMinuta("m-9") is ApiResult.Success)

        assertEquals("Autorizado", dao.fila("m-9")?.estatus)
    }

    @Test
    fun cambiar_estatus_deja_room_al_dia() = runTest {
        val dao = FakeMinutaDao().apply {
            precargar(entidad("m-1", estatus = "Pendiente", pendienteSync = false))
        }
        val api = FakeMinutaApi().apply {
            cambiarResultado = {
                Response.success(MinutaEnvelope(minutaDto("m-1", estatus = "Autorizado")))
            }
        }
        val repo = repo(dao = dao, api = api)

        val result = repo.cambiarEstatus("m-1", "Autorizado")

        assertTrue(result is ApiResult.Success)
        assertEquals("Autorizado", dao.fila("m-1")?.estatus)
        assertEquals("Autorizado", api.ultimoCambio?.estatus)
    }

    @Test
    fun cambiar_estatus_no_limpia_el_flag_de_pendiente_local() = runTest {
        val dao = FakeMinutaDao().apply {
            precargar(entidad("m-1", estatus = "Pendiente", pendienteSync = true))
        }
        val api = FakeMinutaApi().apply {
            cambiarResultado = {
                Response.success(MinutaEnvelope(minutaDto("m-1", estatus = "Autorizado")))
            }
        }
        val repo = repo(dao = dao, api = api)

        assertTrue(repo.cambiarEstatus("m-1", "Autorizado") is ApiResult.Success)

        val fila = dao.fila("m-1")
        assertNotNull(fila)
        assertTrue(fila!!.pendienteSync)
    }

    @Test
    fun generar_resumen_persiste_el_texto_en_room() = runTest {
        val dao = FakeMinutaDao().apply {
            precargar(entidad("m-1", estatus = "Pendiente", pendienteSync = false))
        }
        val api = FakeMinutaApi().apply {
            generarResumenResultado = {
                Response.success(
                    MinutaEnvelope(
                        minutaDto("m-1").copy(
                            resumenIA = "Se talachearon dos llantas.",
                            resumenIAAt = "2026-12-04T21:00:00.000Z",
                        )
                    )
                )
            }
        }
        val repo = repo(dao = dao, api = api)

        val result = repo.generarResumen("m-1")

        assertTrue(result is ApiResult.Success)
        assertEquals(false, api.ultimoResumen?.forzar)
        val fila = dao.fila("m-1")
        assertNotNull(fila)
        assertEquals("Se talachearon dos llantas.", fila!!.resumenIA)
        assertEquals("2026-12-04T21:00:00.000Z", fila.resumenIAAt)
    }

    @Test
    fun generar_resumen_forzado_se_lo_dice_al_backend() = runTest {
        val dao = FakeMinutaDao().apply { precargar(entidad("m-1")) }
        val api = FakeMinutaApi()
        val repo = repo(dao = dao, api = api)

        assertTrue(repo.generarResumen("m-1", forzar = true) is ApiResult.Success)
        assertEquals(true, api.ultimoResumen?.forzar)
    }

    @Test
    fun un_error_de_red_al_resumir_no_toca_room() = runTest {
        val dao = FakeMinutaDao().apply { precargar(entidad("m-1")) }
        val api = FakeMinutaApi().apply {
            generarResumenResultado = { throw IOException("sin red") }
        }
        val repo = repo(dao = dao, api = api)

        val result = repo.generarResumen("m-1")

        assertEquals(ApiResult.NetworkError, result)
        assertNull(dao.fila("m-1")?.resumenIA)
    }

    private fun repo(
        dao: FakeMinutaDao = FakeMinutaDao(),
        api: FakeMinutaApi = FakeMinutaApi(),
        sincronizador: FakeSincronizador = FakeSincronizador(),
    ) = MinutaRepositoryImpl(
        minutaApi = api,
        minutaDao = dao,
        sessionManager = FakeSessionManager(sesion()),
        sincronizador = sincronizador,
    )

    private fun sesion() = Session(
        token = "token-de-prueba",
        uid = "uid-1",
        rol = Rol.OPERADOR,
        nombre = "Juan Perez",
        email = "juan@test.local",
    )
}

private class FakeSincronizador : Sincronizador {
    var encolados = 0
    var reintentos = 0

    override fun encolarSincronizacion() {
        encolados++
    }

    override fun reintentarPendientes() {
        reintentos++
    }
}

private class FakeMinutaDao : MinutaDao {

    private val filas = MutableStateFlow<Map<String, MinutaEntity>>(emptyMap())

    fun precargar(vararg entities: MinutaEntity) {
        filas.value = filas.value + entities.associateBy { it.id }
    }

    fun fila(id: String): MinutaEntity? = filas.value[id]

    override fun observarPorVendedor(vendedor: String): Flow<List<MinutaEntity>> =
        filas.map { mapa ->
            mapa.values
                .filter { it.vendedorNombre == vendedor }
                .sortedByDescending { it.createdAt ?: "" }
        }

    override fun observarPendientes(estatus: String): Flow<List<MinutaEntity>> =
        filas.map { mapa ->
            mapa.values
                .filter { it.estatus == estatus }
                .sortedByDescending { it.createdAt ?: "" }
        }

    override fun observar(vendedor: String?, estatus: String?): Flow<List<MinutaEntity>> =
        filas.map { mapa ->
            mapa.values
                .filter { vendedor == null || it.vendedorNombre == vendedor }
                .filter { estatus == null || it.estatus == estatus }
                .sortedByDescending { it.createdAt ?: "" }
        }

    override fun observarPorId(id: String): Flow<MinutaEntity?> = filas.map { it[id] }

    override suspend fun obtenerPorId(id: String): MinutaEntity? = filas.value[id]

    override suspend fun upsert(minuta: MinutaEntity) {
        filas.value = filas.value + (minuta.id to minuta)
    }

    override suspend fun upsertAll(minutas: List<MinutaEntity>) {
        filas.value = filas.value + minutas.associateBy { it.id }
    }

    override suspend fun idsPendientesDeSync(): List<String> =
        filas.value.values.filter { it.pendienteSync }.map { it.id }

    override suspend fun pendientesDeSync(): List<MinutaEntity> =
        filas.value.values.filter { it.pendienteSync }.sortedBy { it.createdAt ?: "" }

    override suspend fun pendientesParaSincronizar(): List<MinutaEntity> =
        filas.value.values
            .filter { it.pendienteSync && it.errorSync == null }
            .sortedBy { it.createdAt ?: "" }

    override suspend fun marcarError(id: String, error: String) {
        val actual = filas.value[id] ?: return
        filas.value = filas.value + (
            id to actual.copy(errorSync = error, intentosSync = actual.intentosSync + 1)
        )
    }

    override suspend fun limpiarErrores() {
        filas.value = filas.value.mapValues { (_, fila) ->
            if (fila.errorSync != null) fila.copy(errorSync = null) else fila
        }
    }

    override suspend fun marcarSincronizada(
        id: String,
        estatus: String,
        fotoUrl: String?,
        createdAt: String?,
        updatedAt: String?,
        intentosSync: Int,
    ) {
        val actual = filas.value[id] ?: return
        filas.value = filas.value + (
            id to actual.copy(
                pendienteSync = false,
                estatus = estatus,
                fotoUrl = fotoUrl,
                createdAt = createdAt,
                updatedAt = updatedAt,
                intentosSync = intentosSync,
                errorSync = null,
            )
        )
    }

    override suspend fun marcarFotoSubida(id: String, url: String) {
        val actual = filas.value[id] ?: return
        filas.value = filas.value + (id to actual.copy(fotoUrl = url, fotoPendiente = false))
    }

    override suspend fun registrarFotoLocal(id: String, ruta: String) {
        val actual = filas.value[id] ?: return
        filas.value = filas.value + (
            id to actual.copy(fotoLocal = ruta, fotoPendiente = true, errorSync = null)
        )
    }

    override suspend fun fotosPendientes(): List<MinutaEntity> =
        filas.value.values
            .filter {
                !it.pendienteSync && it.fotoPendiente && it.fotoLocal != null && it.errorSync == null
            }
            .sortedBy { it.createdAt ?: "" }

    override suspend fun reintentarFoto(id: String) {
        val actual = filas.value[id] ?: return
        filas.value = filas.value + (id to actual.copy(errorSync = null, fotoPendiente = true))
    }

    override suspend fun guardarResumen(id: String, resumen: String?, resumenAt: String?) {
        val actual = filas.value[id] ?: return
        filas.value = filas.value + (
            id to actual.copy(resumenIA = resumen, resumenIAAt = resumenAt)
        )
    }

    override suspend fun incrementarIntentos(id: String) {
        val actual = filas.value[id] ?: return
        filas.value = filas.value + (id to actual.copy(intentosSync = actual.intentosSync + 1))
    }

    override suspend fun eliminar(id: String) {
        filas.value = filas.value - id
    }

    override suspend fun contar(): Int = filas.value.size
}

private class FakeMinutaApi : MinutaApi {

    var listarResultado: () -> Response<ListaMinutasDto> = { Response.success(lista()) }
    var obtenerResultado: () -> Response<MinutaEnvelope> = {
        Response.success(MinutaEnvelope(minutaDto("m-1")))
    }
    var crearResultado: () -> Response<MinutaEnvelope> = {
        Response.success(MinutaEnvelope(minutaDto("m-1")))
    }
    var cambiarResultado: () -> Response<MinutaEnvelope> = {
        Response.success(MinutaEnvelope(minutaDto("m-1", estatus = "Autorizado")))
    }
    var subirFotoResultado: () -> Response<MinutaEnvelope> = {
        Response.success(MinutaEnvelope(minutaDto("m-1")))
    }
    var generarResumenResultado: () -> Response<MinutaEnvelope> = {
        Response.success(MinutaEnvelope(minutaDto("m-1", resumenIA = "Resumen de prueba")))
    }

    var ultimoCambio: CambioEstatusDto? = null
    var ultimoResumen: ResumenRequestDto? = null

    override suspend fun listar(
        page: Int,
        limit: Int,
        estatus: String?,
        cliente: String?,
        vendedor: String?,
        ordenarPor: String?,
        orden: String?,
    ): Response<ListaMinutasDto> = listarResultado()

    override suspend fun obtener(id: String): Response<MinutaEnvelope> = obtenerResultado()

    override suspend fun crear(body: NuevaMinutaDto): Response<MinutaEnvelope> = crearResultado()

    override suspend fun cambiarEstatus(
        id: String,
        body: CambioEstatusDto,
    ): Response<MinutaEnvelope> {
        ultimoCambio = body
        return cambiarResultado()
    }

    override suspend fun subirFoto(
        id: String,
        foto: MultipartBody.Part,
    ): Response<MinutaEnvelope> = subirFotoResultado()

    override suspend fun generarResumen(
        id: String,
        body: ResumenRequestDto,
    ): Response<MinutaEnvelope> {
        ultimoResumen = body
        return generarResumenResultado()
    }
}

private fun lista(vararg items: MinutaDto): ListaMinutasDto = ListaMinutasDto(
    items = items.toList(),
    meta = MetaDto(page = 1, limit = 100, total = items.size, totalPages = 1),
)

private fun minutaDto(
    id: String,
    estatus: String = "Pendiente",
    vendedor: String = "Juan Perez",
    fotoUrl: String? = null,
    resumenIA: String? = null,
): MinutaDto = MinutaDto(
    id = id,
    cliente = "Acme",
    vendedor = vendedor,
    clienteId = "cli-1",
    clienteNombre = "Acme",
    vendedorId = "uid-1",
    vendedorNombre = vendedor,
    fecha = "02/12/2026",
    fechaISO = "2026-12-02",
    hora = "20:15:00",
    detalles = "demo",
    actividades = ActividadesDto(talachear = true),
    estatus = estatus,
    fotoUrl = fotoUrl,
    ubicacion = null,
    createdAt = "2026-12-02T20:15:00.000Z",
    updatedAt = "2026-12-02T20:15:00.000Z",
    resumenIA = resumenIA,
)

private fun entidad(
    id: String,
    estatus: String = "Pendiente",
    pendienteSync: Boolean = false,
    fotoLocal: String? = null,
): MinutaEntity = MinutaEntity(
    id = id,
    cliente = "Acme",
    vendedor = "Juan Perez",
    clienteId = "cli-1",
    clienteNombre = "Acme",
    vendedorId = "uid-1",
    vendedorNombre = "Juan Perez",
    fecha = "02/12/2026",
    fechaISO = "2026-12-02",
    hora = "20:15:00",
    detalles = "demo",
    talachear = true,
    semaforear = false,
    recolectarDesecho = false,
    recolectarRenovado = false,
    estatus = estatus,
    fotoUrl = null,
    latitud = null,
    longitud = null,
    ubicacionTexto = null,
    createdAt = "2026-12-02T20:15:00.000Z",
    updatedAt = "2026-12-02T20:15:00.000Z",
    pendienteSync = pendienteSync,
    fotoLocal = fotoLocal,
)

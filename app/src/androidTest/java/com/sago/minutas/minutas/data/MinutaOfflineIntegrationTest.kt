package com.sago.minutas.minutas.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.util.Log
import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.core.session.Rol
import com.sago.minutas.core.session.Session
import com.sago.minutas.core.session.SessionManager
import com.sago.minutas.minutas.data.local.MinutaDao
import com.sago.minutas.minutas.data.local.MinutaEntity
import com.sago.minutas.minutas.data.local.SagoDatabase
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import okhttp3.MultipartBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response
import java.io.IOException

/**
 * Integracion real de WP16 sobre Room en memoria: la minuta creada en el dispositivo
 * queda en la base, sobrevive a un refresco sin red y el refresco con red no la pisa.
 */
@RunWith(AndroidJUnit4::class)
class MinutaOfflineIntegrationTest {

    private val TAG = "WP16"

    private lateinit var db: SagoDatabase
    private lateinit var dao: MinutaDao
    private lateinit var api: FakeMinutaApi
    private lateinit var sincronizador: FakeSincronizador
    private lateinit var repo: MinutaRepositoryImpl

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, SagoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.minutaDao()
        api = FakeMinutaApi()
        sincronizador = FakeSincronizador()
        repo = MinutaRepositoryImpl(
            minutaApi = api,
            minutaDao = dao,
            sessionManager = FakeSessionManager(),
            sincronizador = sincronizador,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun crear_local_persiste_y_sobrevive_a_un_refresco_sin_red() = runBlocking {
        Log.i(TAG, "crear en modo offline: no se llama a POST /api/v1/minutas")
        val creada = repo.crearLocal(nuevaMinuta())
        Log.i(TAG, "minuta local id=${creada.id} pendienteSync=${creada.pendienteSync} estatus=${creada.estatus}")

        assertTrue(creada.pendienteSync)
        assertEquals("Pendiente", creada.estatus)
        assertEquals(1, dao.contar())
        assertEquals(0, api.crearLlamadas)
        assertEquals(1, sincronizador.encolados)

        Log.i(TAG, "refresco con IOException: la lista conserva la fila local")
        api.listarResultado = { throw IOException("sin red") }
        val refresco = repo.refrescar(FiltroMinutas(vendedor = "Juan Perez"))

        assertEquals(ApiResult.NetworkError, refresco)
        val filas = repo.observarMinutas(FiltroMinutas(vendedor = "Juan Perez")).first()
        assertEquals(1, filas.size)
        assertEquals(creada.id, filas.first().id)
        assertTrue(filas.first().pendienteSync)
        assertEquals(0, api.crearLlamadas)
        Log.i(TAG, "tras el refresco sin red siguen ${filas.size} filas, pendienteSync=${filas.first().pendienteSync}")
        Unit
    }

    @Test
    fun refrescar_con_red_agrega_la_del_servidor_y_conserva_la_local() = runBlocking {
        val creada = repo.crearLocal(nuevaMinuta())

        api.listarResultado = {
            Response.success(lista(minutaDto("servidor-1")))
        }
        val refresco = repo.refrescar(FiltroMinutas(vendedor = "Juan Perez"))

        assertTrue(refresco is ApiResult.Success)
        val filas = repo.observarMinutas(FiltroMinutas(vendedor = "Juan Perez")).first()
        assertEquals(2, filas.size)
        val local = filas.firstOrNull { it.id == creada.id }
        assertNotNull(local)
        assertTrue(local!!.pendienteSync)
        val remota = filas.firstOrNull { it.id == "servidor-1" }
        assertNotNull(remota)
        assertTrue(!remota!!.pendienteSync)
    }

    @Test
    fun refrescar_no_pisa_una_fila_pendiente_que_el_servidor_tambien_devuelve() = runBlocking {
        dao.upsert(
            MinutaEntity(
                id = "m-local",
                cliente = "Acme",
                vendedor = "Juan Perez",
                clienteId = "cli-1",
                clienteNombre = "Acme",
                vendedorId = "uid-1",
                vendedorNombre = "Juan Perez",
                fecha = "02/12/2026",
                fechaISO = "2026-12-02",
                hora = "20:15:00",
                detalles = "local",
                talachear = false,
                semaforear = false,
                recolectarDesecho = false,
                recolectarRenovado = false,
                estatus = "Pendiente",
                fotoUrl = null,
                latitud = null,
                longitud = null,
                ubicacionTexto = null,
                createdAt = "2026-12-02T20:15:00.000Z",
                updatedAt = "2026-12-02T20:15:00.000Z",
                pendienteSync = true,
            )
        )

        api.listarResultado = {
            Response.success(lista(minutaDto("m-local", estatus = "Autorizado")))
        }

        assertTrue(repo.refrescar(FiltroMinutas()) is ApiResult.Success)

        val fila = dao.obtenerPorId("m-local")
        assertNotNull(fila)
        assertTrue(fila!!.pendienteSync)
        assertEquals("Pendiente", fila.estatus)
    }

    private fun nuevaMinuta() = NuevaMinuta(
        cliente = "Acme",
        vendedor = "Juan Perez",
        clienteId = "cli-1",
        fecha = "02/12/2026",
        hora = "20:15:00",
        detalles = "demo offline",
        actividades = Actividades(talachear = true),
    )
}

private class FakeSessionManager : SessionManager {
    private val sesion = Session(
        token = "token-de-prueba",
        uid = "uid-1",
        rol = Rol.OPERADOR,
        nombre = "Juan Perez",
        email = "juan@test.local",
    )

    override val session: Flow<Session?> = flowOf(sesion)

    override suspend fun save(session: Session) = Unit

    override suspend fun updateToken(token: String) = Unit

    override suspend fun updateProfile(uid: String, rol: Rol, nombre: String, email: String) = Unit

    override suspend fun clear() = Unit
}

private class FakeSincronizador : Sincronizador {
    var encolados = 0

    override fun encolarSincronizacion() {
        encolados++
    }

    override fun reintentarPendientes() = Unit
}

private class FakeMinutaApi : MinutaApi {

    var crearLlamadas = 0

    var listarResultado: () -> Response<ListaMinutasDto> = { Response.success(lista()) }

    override suspend fun listar(
        page: Int,
        limit: Int,
        estatus: String?,
        cliente: String?,
        vendedor: String?,
        ordenarPor: String?,
        orden: String?,
    ): Response<ListaMinutasDto> = listarResultado()

    override suspend fun obtener(id: String): Response<MinutaEnvelope> =
        Response.success(MinutaEnvelope(minutaDto(id)))

    override suspend fun crear(body: NuevaMinutaDto): Response<MinutaEnvelope> {
        crearLlamadas++
        throw UnsupportedOperationException()
    }

    override suspend fun cambiarEstatus(
        id: String,
        body: CambioEstatusDto,
    ): Response<MinutaEnvelope> = throw UnsupportedOperationException()

    override suspend fun subirFoto(
        id: String,
        foto: MultipartBody.Part,
    ): Response<MinutaEnvelope> = throw UnsupportedOperationException()

    override suspend fun generarResumen(
        id: String,
        body: ResumenRequestDto,
    ): Response<MinutaEnvelope> = throw UnsupportedOperationException()
}

private fun lista(vararg items: MinutaDto): ListaMinutasDto = ListaMinutasDto(
    items = items.toList(),
    meta = MetaDto(page = 1, limit = 100, total = items.size, totalPages = 1),
)

private fun minutaDto(id: String, estatus: String = "Pendiente"): MinutaDto = MinutaDto(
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
    detalles = "servidor",
    actividades = ActividadesDto(),
    estatus = estatus,
    fotoUrl = null,
    ubicacion = null,
    createdAt = "2026-12-02T20:15:00.000Z",
    updatedAt = "2026-12-02T20:15:00.000Z",
)

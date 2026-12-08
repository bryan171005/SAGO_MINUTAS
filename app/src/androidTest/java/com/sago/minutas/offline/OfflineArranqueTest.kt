package com.sago.minutas.offline

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sago.minutas.auth.domain.AuthRepository
import com.sago.minutas.auth.domain.RestaurarSesionUseCase
import com.sago.minutas.auth.domain.Usuario
import com.sago.minutas.clientes.data.ClienteRepositoryImpl
import com.sago.minutas.clientes.data.local.DataStoreClienteCache
import com.sago.minutas.clientes.data.remote.ClienteApi
import com.sago.minutas.clientes.data.remote.ClienteEnvelope
import com.sago.minutas.clientes.data.remote.ListaClientesDto
import com.sago.minutas.clientes.data.remote.dto.ClienteDto
import com.sago.minutas.clientes.data.remote.dto.NuevoClienteDto
import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.core.session.DataStoreSessionManager
import com.sago.minutas.core.session.Rol
import com.sago.minutas.core.session.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Arranque sin internet sobre almacenamiento real del dispositivo (DataStore en archivo).
 *
 * Cubre los dos huecos que impedian trabajar offline:
 * - abrir la app con una sesion guardada (antes un error de red mandaba al login), y
 * - tener el catalogo de clientes disponible para crear la minuta sin red.
 */
@RunWith(AndroidJUnit4::class)
class OfflineArranqueTest {

    private lateinit var scope: CoroutineScope
    private lateinit var directory: File
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var sessionManager: DataStoreSessionManager
    private lateinit var cache: DataStoreClienteCache

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        directory = File(context.cacheDir, "offline-${UUID.randomUUID()}").apply { mkdirs() }
        scope = CoroutineScope(Dispatchers.IO + Job())
        dataStore = PreferenceDataStoreFactory.create(scope = scope) {
            File(directory, "offline.preferences_pb")
        }
        sessionManager = DataStoreSessionManager(dataStore)
        cache = DataStoreClienteCache(dataStore, Json { ignoreUnknownKeys = true })
    }

    @After
    fun tearDown() {
        scope.cancel()
        directory.deleteRecursively()
    }

    @Test
    fun sesionGuardadaAbreLaAppSinRedYConservaElRol() = runBlocking {
        sessionManager.save(SESION)

        val usuario = RestaurarSesionUseCase(
            sessionManager = sessionManager,
            authRepository = FakeAuthRepository(ApiResult.NetworkError),
        )()

        assertNotNull(usuario)
        assertEquals(Rol.GERENTE, usuario?.rol)
        assertEquals("Hugo", usuario?.nombre)
        assertEquals("hugo@sago.test", usuario?.email)
        // La sesion sigue en disco: al volver la red se puede refrescar el perfil.
        assertNotNull(sessionManager.session.first())
        assertTrue(File(directory, "offline.preferences_pb").isFile)
    }

    @Test
    fun un401SiLimpiaLaSesionGuardada() = runBlocking {
        sessionManager.save(SESION)

        val usuario = RestaurarSesionUseCase(
            sessionManager = sessionManager,
            authRepository = FakeAuthRepository(
                ApiResult.HttpError(401, "UNAUTHORIZED", "Token invalido"),
            ),
        )()

        assertNull(usuario)
        assertNull(sessionManager.session.first())
    }

    @Test
    fun elCatalogoDescargadoSeUsaSinRed() = runBlocking {
        val api = FakeClienteApi { Response.success(ListaClientesDto(listOf(CLIENTE))) }
        val repositorio = ClienteRepositoryImpl(clienteApi = api, cache = cache)

        // Primera carga con red: ademas de devolver los clientes, deja la copia local.
        val enLinea = repositorio.listar()
        assertTrue(enLinea is ApiResult.Success)
        assertEquals(1, cache.leer().size)

        // Se corta la red: el formulario puede seguir mostrando el desplegable.
        api.onListar = { throw IOException("sin red") }
        val sinRed = repositorio.listar()

        assertTrue(sinRed is ApiResult.Success)
        assertEquals("Acme", (sinRed as ApiResult.Success).data.items.first().nombre)
    }

    @Test
    fun sinRedYSinCatalogoGuardadoSeInformaElError() = runBlocking {
        val repositorio = ClienteRepositoryImpl(
            clienteApi = FakeClienteApi { throw IOException("sin red") },
            cache = cache,
        )

        assertTrue(repositorio.listar() is ApiResult.NetworkError)
    }

    private class FakeAuthRepository(
        private val meResult: ApiResult<Usuario>,
    ) : AuthRepository {
        override suspend fun login(firebaseIdToken: String): ApiResult<Usuario> = meResult

        override suspend fun me(): ApiResult<Usuario> = meResult

        override suspend fun logout() = Unit
    }

    private class FakeClienteApi(
        var onListar: () -> Response<ListaClientesDto>,
    ) : ClienteApi {
        override suspend fun listar(): Response<ListaClientesDto> = onListar()

        override suspend fun crear(body: NuevoClienteDto): Response<ClienteEnvelope> =
            throw UnsupportedOperationException()
    }

    private companion object {
        val SESION = Session(
            token = "token-de-prueba",
            uid = "uid-1",
            rol = Rol.GERENTE,
            nombre = "Hugo",
            email = "hugo@sago.test",
        )

        val CLIENTE = ClienteDto(
            id = "cli-1",
            nombre = "Acme",
            direccion = "Calle 1",
            contacto = "Juan",
            telefono = null,
            activo = true,
            nombreEmpresa = null,
            ciudad = null,
            contactoPrincipal = null,
            unidadesTotales = null,
            fechaRegistro = null,
            createdAt = null,
            updatedAt = null,
        )
    }
}

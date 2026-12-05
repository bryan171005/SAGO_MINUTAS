package com.sago.minutas.core.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

/**
 * Verifica [DataStoreSessionManager] contra un DataStore real respaldado por archivo.
 *
 * Corre en el emulador porque la implementacion Android de DataStore 1.3 no puede reemplazar un
 * archivo existente en JVM/Windows (`FileMoves.android.kt:33`).
 */
@RunWith(AndroidJUnit4::class)
class DataStoreSessionManagerInstrumentedTest {
    private lateinit var scope: CoroutineScope
    private lateinit var directory: File
    private lateinit var sessionManager: DataStoreSessionManager

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        directory = File(context.cacheDir, "datastore-${UUID.randomUUID()}").apply { mkdirs() }
        scope = CoroutineScope(Dispatchers.IO + Job())
        val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(scope = scope) {
            File(directory, "session.preferences_pb")
        }
        sessionManager = DataStoreSessionManager(dataStore)
    }

    @After
    fun tearDown() {
        scope.cancel()
        directory.deleteRecursively()
    }

    @Test
    fun sinDatosGuardadosLaSesionEsNula() = runBlocking {
        assertNull(sessionManager.session.first())
    }

    @Test
    fun savePersisteTodosLosCamposDeLaSesion() = runBlocking {
        sessionManager.save(SESION)

        val session = sessionManager.session.first()

        assertEquals("token-123", session?.token)
        assertEquals("uid-1", session?.uid)
        assertEquals(Rol.GERENTE, session?.rol)
        assertEquals("Hugo", session?.nombre)
        assertEquals("hugo@sago.test", session?.email)
    }

    @Test
    fun updateTokenCambiaSoloElToken() = runBlocking {
        sessionManager.save(SESION)

        sessionManager.updateToken("token-renovado")

        val session = sessionManager.session.first()
        assertEquals("token-renovado", session?.token)
        assertEquals("uid-1", session?.uid)
        assertEquals("Hugo", session?.nombre)
        assertEquals(Rol.GERENTE, session?.rol)
    }

    @Test
    fun updateProfileCambiaElPerfilYConservaElToken() = runBlocking {
        sessionManager.save(SESION)

        sessionManager.updateProfile(
            uid = "uid-2",
            rol = Rol.OPERADOR,
            nombre = "Operador",
            email = "operador@sago.test",
        )

        val session = sessionManager.session.first()
        assertEquals("token-123", session?.token)
        assertEquals("uid-2", session?.uid)
        assertEquals(Rol.OPERADOR, session?.rol)
        assertEquals("Operador", session?.nombre)
        assertEquals("operador@sago.test", session?.email)
    }

    @Test
    fun clearBorraLaSesion() = runBlocking {
        sessionManager.save(SESION)

        sessionManager.clear()

        assertNull(sessionManager.session.first())
    }

    private companion object {
        val SESION = Session(
            token = "token-123",
            uid = "uid-1",
            rol = Rol.GERENTE,
            nombre = "Hugo",
            email = "hugo@sago.test",
        )
    }
}

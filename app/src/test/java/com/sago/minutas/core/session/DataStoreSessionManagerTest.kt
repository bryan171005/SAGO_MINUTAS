package com.sago.minutas.core.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Verifica la logica de [DataStoreSessionManager] sobre el contrato [DataStore].
 *
 * No usa un archivo real porque la implementacion Android de DataStore 1.3 falla al reemplazar un
 * archivo existente en JVM/Windows (`FileMoves.android.kt:33`, `File.renameTo`); la persistencia
 * real con archivo se cubre en `DataStoreSessionManagerInstrumentedTest` sobre el emulador.
 */
class DataStoreSessionManagerTest {
    private val sessionManager = DataStoreSessionManager(InMemoryPreferencesDataStore())

    @Test
    fun `sin datos guardados la sesion es nula`() = runTest {
        assertNull(sessionManager.session.first())
    }

    @Test
    fun `save persiste todos los campos de la sesion`() = runTest {
        sessionManager.save(SESION)

        val session = sessionManager.session.first()

        assertEquals("token-123", session?.token)
        assertEquals("uid-1", session?.uid)
        assertEquals(Rol.GERENTE, session?.rol)
        assertEquals("Hugo", session?.nombre)
        assertEquals("hugo@sago.test", session?.email)
    }

    @Test
    fun `updateToken cambia solo el token`() = runTest {
        sessionManager.save(SESION)

        sessionManager.updateToken("token-renovado")

        val session = sessionManager.session.first()
        assertEquals("token-renovado", session?.token)
        assertEquals("uid-1", session?.uid)
        assertEquals("Hugo", session?.nombre)
        assertEquals(Rol.GERENTE, session?.rol)
    }

    @Test
    fun `updateProfile cambia el perfil y conserva el token`() = runTest {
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
    fun `clear borra la sesion`() = runTest {
        sessionManager.save(SESION)

        sessionManager.clear()

        assertNull(sessionManager.session.first())
    }

    private class InMemoryPreferencesDataStore : DataStore<Preferences> {
        private val state = MutableStateFlow<Preferences>(emptyPreferences())

        override val data: Flow<Preferences> = state.asStateFlow()

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences,
        ): Preferences {
            val updated = transform(state.value)
            state.value = updated
            return updated
        }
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

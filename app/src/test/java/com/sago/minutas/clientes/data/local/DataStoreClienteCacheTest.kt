package com.sago.minutas.clientes.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.sago.minutas.clientes.data.remote.dto.ClienteDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DataStoreClienteCacheTest {
    private val dataStore = InMemoryPreferencesDataStore()
    private val cache = DataStoreClienteCache(dataStore, Json { ignoreUnknownKeys = true })

    @Test
    fun `sin cache la lectura devuelve una lista vacia`() = runTest {
        assertTrue(cache.leer().isEmpty())
    }

    @Test
    fun `guarda y recupera el catalogo completo`() = runTest {
        val clientes = listOf(cliente("cli-1", "Acme"), cliente("cli-2", "Beta"))

        cache.guardar(clientes)

        assertEquals(clientes, cache.leer())
    }

    @Test
    fun `guardar una lista vacia no borra la copia anterior`() = runTest {
        cache.guardar(listOf(cliente("cli-1", "Acme")))

        cache.guardar(emptyList())

        assertEquals(1, cache.leer().size)
    }

    @Test
    fun `una cache corrupta se ignora en vez de romper la pantalla`() = runTest {
        dataStore.edit { preferences ->
            preferences[stringPreferencesKey("clientes_cache")] = "{esto no es json"
        }

        assertTrue(cache.leer().isEmpty())
    }

    private fun cliente(id: String, nombre: String) = ClienteDto(
        id = id,
        nombre = nombre,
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
}

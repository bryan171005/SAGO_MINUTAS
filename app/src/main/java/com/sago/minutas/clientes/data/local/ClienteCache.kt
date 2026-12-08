package com.sago.minutas.clientes.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.sago.minutas.clientes.data.remote.dto.ClienteDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Copia local del catalogo de clientes.
 *
 * El formulario necesita un cliente para crear la minuta; sin esta cache, abrir el formulario
 * sin red dejaba el desplegable vacio y bloqueaba el guardado offline (hueco de la Fase 4).
 */
interface ClienteCache {
    suspend fun leer(): List<ClienteDto>

    suspend fun guardar(clientes: List<ClienteDto>)
}

@Singleton
class DataStoreClienteCache @Inject constructor(
    @ClienteDataStore private val dataStore: DataStore<Preferences>,
    private val json: Json,
) : ClienteCache {

    override suspend fun leer(): List<ClienteDto> {
        val guardado = try {
            dataStore.data.first()[CLAVE_CLIENTES]
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return emptyList()

        return try {
            json.decodeFromString<List<ClienteDto>>(guardado)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Cache ilegible (formato viejo o archivo corrupto): se ignora y la API manda.
            emptyList()
        }
    }

    override suspend fun guardar(clientes: List<ClienteDto>) {
        if (clientes.isEmpty()) return
        try {
            dataStore.edit { preferences ->
                preferences[CLAVE_CLIENTES] = json.encodeToString(clientes)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Si no se puede escribir la cache, la peticion en linea sigue funcionando.
        }
    }

    private companion object {
        val CLAVE_CLIENTES = stringPreferencesKey("clientes_cache")
    }
}

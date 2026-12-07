package com.sago.minutas.core.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

private object SessionKeys {
    val TOKEN = stringPreferencesKey("token")
    val UID = stringPreferencesKey("uid")
    val ROL = stringPreferencesKey("rol")
    val NOMBRE = stringPreferencesKey("nombre")
    val EMAIL = stringPreferencesKey("email")
}

class DataStoreSessionManager @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SessionManager {
    override val session: Flow<Session?> = dataStore.data.map { preferences ->
        val token = preferences[SessionKeys.TOKEN]
        if (token.isNullOrBlank()) {
            null
        } else {
            Session(
                token = token,
                uid = preferences[SessionKeys.UID].orEmpty(),
                rol = Rol.from(preferences[SessionKeys.ROL]),
                nombre = preferences[SessionKeys.NOMBRE].orEmpty(),
                email = preferences[SessionKeys.EMAIL].orEmpty(),
            )
        }
    }

    override suspend fun save(session: Session) {
        dataStore.edit { preferences ->
            preferences[SessionKeys.TOKEN] = session.token
            preferences[SessionKeys.UID] = session.uid
            preferences[SessionKeys.ROL] = session.rol.name.lowercase()
            preferences[SessionKeys.NOMBRE] = session.nombre
            preferences[SessionKeys.EMAIL] = session.email
        }
    }

    override suspend fun updateToken(token: String) {
        dataStore.edit { preferences ->
            preferences[SessionKeys.TOKEN] = token
        }
    }

    override suspend fun updateProfile(uid: String, rol: Rol, nombre: String, email: String) {
        dataStore.edit { preferences ->
            preferences[SessionKeys.UID] = uid
            preferences[SessionKeys.ROL] = rol.name.lowercase()
            preferences[SessionKeys.NOMBRE] = nombre
            preferences[SessionKeys.EMAIL] = email
        }
    }

    override suspend fun clear() {
        dataStore.edit { preferences ->
            preferences.clear()
        }
    }
}

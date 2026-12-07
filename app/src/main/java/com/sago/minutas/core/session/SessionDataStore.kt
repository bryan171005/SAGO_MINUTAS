package com.sago.minutas.core.session

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

/**
 * Instancia unica del DataStore de sesion. Vive fuera del [DataStoreSessionManager] para que
 * Hilt la provea y el manager reciba el contrato [DataStore] ya construido (y sea testeable).
 */
internal val Context.sagoSessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sago_session",
)

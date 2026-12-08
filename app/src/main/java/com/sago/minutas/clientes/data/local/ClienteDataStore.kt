package com.sago.minutas.clientes.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import javax.inject.Qualifier

/**
 * DataStore propio del catalogo de clientes, separado del de sesion.
 *
 * Se mantiene aparte a proposito: cerrar sesion limpia `sago_session`, pero el catalogo
 * descargado debe sobrevivir para poder trabajar sin red despues de volver a entrar.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ClienteDataStore

internal val Context.sagoClienteDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sago_clientes",
)

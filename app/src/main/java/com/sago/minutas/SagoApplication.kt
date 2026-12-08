package com.sago.minutas

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.sago.minutas.clientes.domain.ListarClientesUseCase
import com.sago.minutas.core.session.SessionManager
import com.sago.minutas.minutas.domain.Sincronizador
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class SagoApplication : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var sincronizador: Sincronizador
    @Inject lateinit var sessionManager: SessionManager
    @Inject lateinit var listarClientes: ListarClientesUseCase

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        // Al arrancar se intenta subir lo que quedo pendiente; sin red el trabajo espera.
        sincronizador.encolarSincronizacion()
        descargarCatalogoDeClientes()
    }

    /**
     * Deja el catalogo de clientes en la cache local en cuanto hay sesion.
     *
     * El formulario exige un cliente, asi que sin esta precarga el desplegable solo se llenaba si
     * el operador abria el formulario con red. Con esto basta con haber arrancado la app una vez
     * conectado: despues el catalogo se sirve desde [com.sago.minutas.clientes.data.local.ClienteCache]
     * aunque no haya internet.
     */
    private fun descargarCatalogoDeClientes() {
        appScope.launch {
            sessionManager.session
                .distinctUntilChanged()
                .catch {
                    // DataStore ilegible: no es critico, se reintenta en el siguiente arranque.
                }
                .collect { session ->
                    if (session != null) {
                        // El resultado se ignora a proposito: el repositorio ya guarda la copia
                        // cuando la peticion responde bien y no hace nada si no hay red.
                        listarClientes()
                    }
                }
        }
    }
}

package com.sago.minutas.minutas.domain

/**
 * Punto de entrada para subir las minutas locales pendientes.
 *
 * La implementacion encola `SyncPendientesWorker` en WorkManager con restriccion de red.
 */
interface Sincronizador {

    /** Encola la sincronizacion de las minutas con `pendienteSync = true`. */
    fun encolarSincronizacion()

    /** Reintento manual disparado desde el boton "Reintentar" de la lista. */
    fun reintentarPendientes()
}

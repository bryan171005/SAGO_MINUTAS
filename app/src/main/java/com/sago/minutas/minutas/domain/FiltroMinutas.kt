package com.sago.minutas.minutas.domain

/**
 * Filtro de la lista de minutas. Se aplica en Room para que el historial
 * funcione sin red; los mismos valores se mandan a la API al refrescar.
 */
data class FiltroMinutas(
    val vendedor: String? = null,
    val estatus: String? = null,
)

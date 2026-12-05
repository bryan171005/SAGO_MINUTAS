package com.sago.minutas.minutas.data.remote.dto

import kotlinx.serialization.Serializable

/** Cuerpo de `POST /minutas/{id}/resumen` (WP23). */
@Serializable
data class ResumenRequestDto(
    val forzar: Boolean = false,
)

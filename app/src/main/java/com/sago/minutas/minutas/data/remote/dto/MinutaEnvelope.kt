package com.sago.minutas.minutas.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class MinutaEnvelope(
    val minuta: MinutaDto,
)

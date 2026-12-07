package com.sago.minutas.minutas.data.remote.dto

import com.sago.minutas.minutas.domain.Ubicacion
import kotlinx.serialization.Serializable

@Serializable
data class UbicacionDto(
    val latitud: Double? = null,
    val longitud: Double? = null,
    val texto: String? = null,
)

fun UbicacionDto.toDomain(): Ubicacion = Ubicacion(
    latitud = latitud,
    longitud = longitud,
    texto = texto,
)

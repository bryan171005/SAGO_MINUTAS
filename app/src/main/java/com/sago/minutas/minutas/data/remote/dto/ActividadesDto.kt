package com.sago.minutas.minutas.data.remote.dto

import com.sago.minutas.minutas.domain.Actividades
import kotlinx.serialization.Serializable

@Serializable
data class ActividadesDto(
    val talachear: Boolean = false,
    val semaforear: Boolean = false,
    val recolectarDesecho: Boolean = false,
    val recolectarRenovado: Boolean = false,
)

fun ActividadesDto.toDomain(): Actividades = Actividades(
    talachear = talachear,
    semaforear = semaforear,
    recolectarDesecho = recolectarDesecho,
    recolectarRenovado = recolectarRenovado,
)

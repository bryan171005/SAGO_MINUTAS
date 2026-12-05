package com.sago.minutas.minutas.data.remote.dto

import com.sago.minutas.minutas.domain.ListaMinutas
import kotlinx.serialization.Serializable

@Serializable
data class ListaMinutasDto(
    val items: List<MinutaDto> = emptyList(),
    val meta: MetaDto,
)

fun ListaMinutasDto.toDomain(): ListaMinutas = ListaMinutas(
    items = items.map { it.toDomain() },
    meta = meta.toDomain(),
)

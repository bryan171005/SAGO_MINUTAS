package com.sago.minutas.minutas.data.remote.dto

import com.sago.minutas.minutas.domain.Meta
import kotlinx.serialization.Serializable

@Serializable
data class MetaDto(
    val page: Int,
    val limit: Int,
    val total: Int,
    val totalPages: Int,
)

fun MetaDto.toDomain(): Meta = Meta(
    page = page,
    limit = limit,
    total = total,
    totalPages = totalPages,
)

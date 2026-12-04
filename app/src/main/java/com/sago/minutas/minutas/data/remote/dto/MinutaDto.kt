package com.sago.minutas.minutas.data.remote.dto

import com.sago.minutas.minutas.domain.Minuta
import kotlinx.serialization.Serializable

@Serializable
data class MinutaDto(
    val id: String,
    val cliente: String?,
    val vendedor: String?,
    val clienteId: String?,
    val clienteNombre: String?,
    val vendedorId: String?,
    val vendedorNombre: String?,
    val fecha: String,
    val fechaISO: String?,
    val hora: String,
    val detalles: String = "",
    val actividades: ActividadesDto = ActividadesDto(),
    val estatus: String,
    val fotoUrl: String?,
    val ubicacion: UbicacionDto?,
    val createdAt: String?,
    val updatedAt: String?,
    val resumenIA: String? = null,
    val resumenIAAt: String? = null,
)

fun MinutaDto.toDomain(): Minuta = Minuta(
    id = id,
    cliente = cliente,
    vendedor = vendedor,
    clienteId = clienteId,
    clienteNombre = clienteNombre,
    vendedorId = vendedorId,
    vendedorNombre = vendedorNombre,
    fecha = fecha,
    fechaISO = fechaISO,
    hora = hora,
    detalles = detalles,
    actividades = actividades.toDomain(),
    estatus = estatus,
    fotoUrl = fotoUrl,
    ubicacion = ubicacion?.toDomain(),
    createdAt = createdAt,
    updatedAt = updatedAt,
    resumenIA = resumenIA,
    resumenIAAt = resumenIAAt,
)

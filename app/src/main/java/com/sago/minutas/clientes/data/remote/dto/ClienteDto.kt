package com.sago.minutas.clientes.data.remote.dto

import com.sago.minutas.clientes.domain.Cliente
import kotlinx.serialization.Serializable

@Serializable
data class ClienteDto(
    val id: String,
    val nombre: String,
    val direccion: String,
    val contacto: String,
    val telefono: String?,
    val activo: Boolean,
    val nombreEmpresa: String?,
    val ciudad: String?,
    val contactoPrincipal: String?,
    val unidadesTotales: Int?,
    val fechaRegistro: String?,
    val createdAt: String?,
    val updatedAt: String?,
)

fun ClienteDto.toDomain(): Cliente = Cliente(
    id = id,
    nombre = nombre,
    direccion = direccion,
    contacto = contacto,
    telefono = telefono,
    activo = activo,
    nombreEmpresa = nombreEmpresa,
    ciudad = ciudad,
    contactoPrincipal = contactoPrincipal,
    unidadesTotales = unidadesTotales,
    fechaRegistro = fechaRegistro,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

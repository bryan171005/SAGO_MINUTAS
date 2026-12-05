package com.sago.minutas.clientes.data.remote.dto

import com.sago.minutas.clientes.domain.NuevoCliente
import kotlinx.serialization.Serializable

@Serializable
data class NuevoClienteDto(
    val nombre: String,
    val direccion: String,
    val contacto: String,
    val telefono: String? = null,
    val unidadesTotales: Int? = null,
)

fun NuevoCliente.toDto(): NuevoClienteDto = NuevoClienteDto(
    nombre = nombre,
    direccion = direccion,
    contacto = contacto,
    telefono = telefono,
    unidadesTotales = unidadesTotales,
)

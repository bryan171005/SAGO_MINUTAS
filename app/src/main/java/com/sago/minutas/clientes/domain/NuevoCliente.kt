package com.sago.minutas.clientes.domain

data class NuevoCliente(
    val nombre: String,
    val direccion: String,
    val contacto: String,
    val telefono: String? = null,
    val unidadesTotales: Int? = null,
)

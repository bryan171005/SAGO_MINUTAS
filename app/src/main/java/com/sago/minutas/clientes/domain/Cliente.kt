package com.sago.minutas.clientes.domain

data class Cliente(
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

package com.sago.minutas.auth.data.remote

import com.sago.minutas.auth.domain.Usuario
import com.sago.minutas.core.session.Rol
import kotlinx.serialization.Serializable

@Serializable
data class LoginRequestDto(
    val idToken: String,
)

@Serializable
data class AuthResponseDto(
    val usuario: UsuarioDto,
)

@Serializable
data class UsuarioDto(
    val uid: String,
    val nombre: String,
    val email: String,
    val rol: String,
    val activo: Boolean,
    val proveedor: String,
    val fechaAlta: String,
    val ultimoAcceso: String,
)

fun UsuarioDto.toDomain(): Usuario = Usuario(
    uid = uid,
    nombre = nombre,
    email = email,
    rol = Rol.from(rol),
    activo = activo,
    proveedor = proveedor,
    fechaAlta = fechaAlta,
    ultimoAcceso = ultimoAcceso,
)

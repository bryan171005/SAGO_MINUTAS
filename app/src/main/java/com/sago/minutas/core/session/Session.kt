package com.sago.minutas.core.session

data class Session(
    val token: String,
    val uid: String,
    val rol: Rol,
    val nombre: String,
    val email: String,
)

package com.sago.minutas.auth.domain

sealed interface LoginResult {
    data class Success(val usuario: Usuario) : LoginResult

    data object Cancelled : LoginResult

    data object NetworkError : LoginResult

    data class Error(val code: String, val message: String) : LoginResult
}

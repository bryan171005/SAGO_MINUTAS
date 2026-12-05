package com.sago.minutas.auth.data

data class GoogleCredential(
    val idToken: String,
)

class GoogleSignInCancelledException : Exception("Inicio de sesión cancelado por el usuario")

class GoogleSignInConfigException : Exception("Falta configurar el cliente web de Google")

interface GoogleSignInDataSource {
    suspend fun signIn(): GoogleCredential

    suspend fun clear()
}

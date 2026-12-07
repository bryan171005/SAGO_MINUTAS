package com.sago.minutas.auth.data

interface FirebaseAuthDataSource {
    /**
     * Canjea el Google ID token por un Firebase ID token, que es el que acepta la API.
     */
    suspend fun signInWithGoogle(idToken: String): String

    suspend fun signOut()
}

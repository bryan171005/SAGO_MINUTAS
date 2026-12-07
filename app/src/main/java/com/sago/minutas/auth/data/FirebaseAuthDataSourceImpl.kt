package com.sago.minutas.auth.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class FirebaseAuthDataSourceImpl @Inject constructor(
    private val auth: FirebaseAuth,
) : FirebaseAuthDataSource {
    override suspend fun signInWithGoogle(idToken: String): String {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val result = auth.signInWithCredential(credential).await()
        return result.user?.getIdToken(false)?.await()?.token
            ?: throw IllegalStateException("No se obtuvo el token de Firebase")
    }

    override suspend fun signOut() {
        auth.signOut()
    }
}

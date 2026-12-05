package com.sago.minutas.auth.data

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class FirebaseTokenRefresher @Inject constructor(
    private val auth: FirebaseAuth,
) : TokenRefresher {
    override suspend fun refresh(): String? = try {
        auth.currentUser?.getIdToken(true)?.await()?.token?.takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }
}

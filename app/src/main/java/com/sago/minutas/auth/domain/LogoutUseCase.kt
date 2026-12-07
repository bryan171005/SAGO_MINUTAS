package com.sago.minutas.auth.domain

import com.sago.minutas.auth.data.FirebaseAuthDataSource
import com.sago.minutas.auth.data.GoogleSignInDataSource
import javax.inject.Inject

class LogoutUseCase @Inject constructor(
    private val googleSignInDataSource: GoogleSignInDataSource,
    private val firebaseAuthDataSource: FirebaseAuthDataSource,
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke() {
        runCatching { firebaseAuthDataSource.signOut() }
        runCatching { googleSignInDataSource.clear() }
        authRepository.logout()
    }
}

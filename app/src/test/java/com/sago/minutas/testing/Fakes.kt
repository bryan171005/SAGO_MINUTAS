package com.sago.minutas.testing

import android.app.Activity
import com.sago.minutas.auth.data.FirebaseAuthDataSource
import io.mockk.mockk
import com.sago.minutas.auth.data.GoogleCredential
import com.sago.minutas.auth.data.GoogleSignInDataSource
import com.sago.minutas.auth.domain.AuthRepository
import com.sago.minutas.auth.domain.Usuario
import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.core.session.Rol

fun testUsuario(): Usuario = Usuario(
    uid = "uid-1",
    nombre = "Hugo Ponce",
    email = "qa@sagominutas.test",
    rol = Rol.OPERADOR,
    activo = true,
    proveedor = "google",
    fechaAlta = "2026-11-19T02:45:55.896Z",
    ultimoAcceso = "2026-11-19T02:45:55.896Z",
)

fun testActividad(): Activity = mockk(relaxed = true)

class FakeGoogleSignInDataSource(
    private val credential: GoogleCredential = GoogleCredential("google-token"),
    private val error: Exception? = null,
) : GoogleSignInDataSource {
    var signInCalls = 0
    var clearCalls = 0

    override suspend fun signIn(actividad: Activity): GoogleCredential {
        signInCalls++
        error?.let { throw it }
        return credential
    }

    override suspend fun clear() {
        clearCalls++
    }
}

class FakeFirebaseAuthDataSource(
    private val token: String = "firebase-token",
    private val error: Exception? = null,
) : FirebaseAuthDataSource {
    var signInCalls = 0
    var signOutCalls = 0
    var lastGoogleToken: String? = null

    override suspend fun signInWithGoogle(idToken: String): String {
        signInCalls++
        lastGoogleToken = idToken
        error?.let { throw it }
        return token
    }

    override suspend fun signOut() {
        signOutCalls++
    }
}

class FakeAuthRepository(
    var loginResult: ApiResult<Usuario> = ApiResult.Success(testUsuario()),
    var meResult: ApiResult<Usuario> = ApiResult.Success(testUsuario()),
) : AuthRepository {
    var lastToken: String? = null
    var logoutCalls = 0

    override suspend fun login(firebaseIdToken: String): ApiResult<Usuario> {
        lastToken = firebaseIdToken
        return loginResult
    }

    override suspend fun me(): ApiResult<Usuario> = meResult

    override suspend fun logout() {
        logoutCalls++
    }
}

package com.sago.minutas.auth.domain

import com.sago.minutas.auth.data.GoogleSignInCancelledException
import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.testing.FakeAuthRepository
import com.sago.minutas.testing.testActividad
import com.sago.minutas.testing.FakeFirebaseAuthDataSource
import com.sago.minutas.testing.FakeGoogleSignInDataSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginUseCaseTest {
    @Test
    fun `login exitoso guarda el token de Firebase`() = runTest {
        val google = FakeGoogleSignInDataSource()
        val firebase = FakeFirebaseAuthDataSource(token = "firebase-token")
        val repository = FakeAuthRepository()
        val useCase = LoginUseCase(google, firebase, repository)

        val result = useCase(testActividad())

        assertTrue(result is LoginResult.Success)
        assertEquals("google-token", firebase.lastGoogleToken)
        assertEquals("firebase-token", repository.lastToken)
    }

    @Test
    fun `cancelacion de Google no llama a Firebase ni a la API`() = runTest {
        val google = FakeGoogleSignInDataSource(error = GoogleSignInCancelledException())
        val firebase = FakeFirebaseAuthDataSource()
        val repository = FakeAuthRepository()
        val useCase = LoginUseCase(google, firebase, repository)

        val result = useCase(testActividad())

        assertEquals(LoginResult.Cancelled, result)
        assertEquals(0, firebase.signInCalls)
        assertEquals(null, repository.lastToken)
    }

    @Test
    fun `error HTTP de la API se propaga con codigo y mensaje`() = runTest {
        val repository = FakeAuthRepository(
            loginResult = ApiResult.HttpError(403, "FORBIDDEN", "Usuario inactivo"),
        )
        val useCase = LoginUseCase(
            FakeGoogleSignInDataSource(),
            FakeFirebaseAuthDataSource(),
            repository,
        )

        val result = useCase(testActividad())

        assertTrue(result is LoginResult.Error)
        val error = result as LoginResult.Error
        assertEquals("FORBIDDEN", error.code)
        assertEquals("Usuario inactivo", error.message)
    }

    @Test
    fun `error de red se propaga como NetworkError`() = runTest {
        val repository = FakeAuthRepository(loginResult = ApiResult.NetworkError)
        val useCase = LoginUseCase(
            FakeGoogleSignInDataSource(),
            FakeFirebaseAuthDataSource(),
            repository,
        )

        val result = useCase(testActividad())

        assertEquals(LoginResult.NetworkError, result)
    }
}

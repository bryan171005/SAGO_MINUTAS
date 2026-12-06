package com.sago.minutas.auth.ui

import com.sago.minutas.auth.data.GoogleSignInCancelledException
import com.sago.minutas.auth.domain.LoginUseCase
import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.testing.FakeAuthRepository
import com.sago.minutas.testing.FakeFirebaseAuthDataSource
import com.sago.minutas.testing.FakeGoogleSignInDataSource
import com.sago.minutas.testing.testActividad
import com.sago.minutas.testing.MainDispatcherRule
import com.sago.minutas.testing.testUsuario
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LoginViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `login exitoso expone el usuario`() = runTest {
        val viewModel = LoginViewModel(
            LoginUseCase(
                FakeGoogleSignInDataSource(),
                FakeFirebaseAuthDataSource(),
                FakeAuthRepository(loginResult = ApiResult.Success(testUsuario())),
            )
        )

        viewModel.onGoogleClick(testActividad())

        assertNotNull(viewModel.uiState.value.usuario)
        assertNull(viewModel.uiState.value.error)
        assertEquals(false, viewModel.uiState.value.isLoading)
    }

    @Test
    fun `error HTTP expone mensaje`() = runTest {
        val viewModel = LoginViewModel(
            LoginUseCase(
                FakeGoogleSignInDataSource(),
                FakeFirebaseAuthDataSource(),
                FakeAuthRepository(
                    loginResult = ApiResult.HttpError(403, "FORBIDDEN", "Usuario inactivo"),
                ),
            )
        )

        viewModel.onGoogleClick(testActividad())

        assertTrue(viewModel.uiState.value.error != null)
        assertNull(viewModel.uiState.value.usuario)
    }

    @Test
    fun `cancelacion muestra error de cancelado`() = runTest {
        val viewModel = LoginViewModel(
            LoginUseCase(
                FakeGoogleSignInDataSource(error = GoogleSignInCancelledException()),
                FakeFirebaseAuthDataSource(),
                FakeAuthRepository(),
            )
        )

        viewModel.onGoogleClick(testActividad())

        assertTrue(viewModel.uiState.value.error != null)
    }
}

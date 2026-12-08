package com.sago.minutas.auth.ui

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sago.minutas.R
import com.sago.minutas.auth.domain.LoginResult
import com.sago.minutas.auth.domain.LoginUseCase
import com.sago.minutas.core.ui.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onGoogleClick(actividad: Activity) {
        if (_uiState.value.isLoading) return
        _uiState.value = LoginUiState(isLoading = true)

        viewModelScope.launch {
            _uiState.value = when (val result = loginUseCase(actividad)) {
                is LoginResult.Success -> LoginUiState(usuario = result.usuario)
                LoginResult.Cancelled -> LoginUiState(
                    error = UiText.StringResource(R.string.login_error_cancelled),
                )
                LoginResult.NetworkError -> LoginUiState(
                    error = UiText.StringResource(R.string.error_network),
                )
                is LoginResult.Error -> LoginUiState(error = result.toUiText())
            }
        }
    }

    private fun LoginResult.Error.toUiText(): UiText = when (code) {
        "CONFIG_GOOGLE" -> UiText.StringResource(R.string.login_error_config)
        "GOOGLE_ERROR", "FIREBASE_ERROR" -> UiText.StringResource(R.string.login_error_google)
        "UNAUTHORIZED" -> UiText.StringResource(R.string.error_unauthorized)
        "FORBIDDEN" -> UiText.StringResource(R.string.error_forbidden)
        "USUARIO_NO_REGISTRADO" -> UiText.StringResource(R.string.login_error_no_registrado)
        else -> if (message.isBlank()) {
            UiText.StringResource(R.string.login_error_generic)
        } else {
            UiText.Plain(message)
        }
    }
}

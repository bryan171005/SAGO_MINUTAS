package com.sago.minutas.auth.ui

import com.sago.minutas.auth.domain.Usuario
import com.sago.minutas.core.ui.UiText

data class LoginUiState(
    val isLoading: Boolean = false,
    val usuario: Usuario? = null,
    val error: UiText? = null,
)

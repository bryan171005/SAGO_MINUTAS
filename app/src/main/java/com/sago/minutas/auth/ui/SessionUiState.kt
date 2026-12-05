package com.sago.minutas.auth.ui

import com.sago.minutas.core.session.Rol

sealed interface SessionUiState {
    data object Loading : SessionUiState

    data class Authenticated(val rol: Rol, val nombre: String) : SessionUiState

    data object Unauthenticated : SessionUiState
}

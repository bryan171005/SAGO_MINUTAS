package com.sago.minutas.auth.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sago.minutas.auth.domain.LogoutUseCase
import com.sago.minutas.auth.domain.ObservarSesionUseCase
import com.sago.minutas.auth.domain.RestaurarSesionUseCase
import com.sago.minutas.core.session.Rol
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SessionViewModel @Inject constructor(
    private val restaurarSesionUseCase: RestaurarSesionUseCase,
    private val observarSesionUseCase: ObservarSesionUseCase,
    private val logoutUseCase: LogoutUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow<SessionUiState>(SessionUiState.Loading)
    val state: StateFlow<SessionUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val sesion = restaurarSesionUseCase()
            _state.value = if (sesion != null) {
                SessionUiState.Authenticated(rol = sesion.rol, nombre = sesion.nombre)
            } else {
                SessionUiState.Unauthenticated
            }

            observarSesionUseCase()
                .onEach { session ->
                    _state.value = if (session == null) {
                        SessionUiState.Unauthenticated
                    } else {
                        SessionUiState.Authenticated(rol = session.rol, nombre = session.nombre)
                    }
                }
                .launchIn(this)
        }
    }

    fun onLogout() {
        viewModelScope.launch {
            logoutUseCase()
            _state.value = SessionUiState.Unauthenticated
        }
    }
}

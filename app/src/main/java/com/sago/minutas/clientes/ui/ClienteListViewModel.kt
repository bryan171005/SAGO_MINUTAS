package com.sago.minutas.clientes.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sago.minutas.clientes.domain.ClienteRepository
import com.sago.minutas.clientes.domain.ListarClientesUseCase
import com.sago.minutas.core.network.ApiResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ClienteListViewModel @Inject constructor(
    private val listarClientesUseCase: ListarClientesUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ClienteListUiState())
    val uiState: StateFlow<ClienteListUiState> = _uiState.asStateFlow()

    fun cargarClientes() {
        if (_uiState.value.isLoading) return
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)

        viewModelScope.launch {
            val result = listarClientesUseCase()
            _uiState.value = when (result) {
                is ApiResult.Success -> _uiState.value.copy(
                    isLoading = false,
                    items = result.data.items,
                )
                ApiResult.NetworkError -> _uiState.value.copy(
                    isLoading = false,
                    error = "error_network",
                )
                is ApiResult.HttpError -> _uiState.value.copy(
                    isLoading = false,
                    error = result.code,
                )
                is ApiResult.UnknownError -> _uiState.value.copy(
                    isLoading = false,
                    error = "error_unknown",
                )
            }
        }
    }
}

data class ClienteListUiState(
    val isLoading: Boolean = false,
    val items: List<com.sago.minutas.clientes.domain.Cliente> = emptyList(),
    val error: String? = null,
)

/**
 * Función de fábrica para crear un [ClienteListViewModel] con un repositorio dado.
 * Útil para tests donde no se quiere depender directamente de [ListarClientesUseCase].
 */
fun createClienteListViewModel(repository: ClienteRepository): ClienteListViewModel =
    ClienteListViewModel(ListarClientesUseCase(repository))

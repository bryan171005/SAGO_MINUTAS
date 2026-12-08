package com.sago.minutas.minutas.ui.gerente

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.minutas.domain.CambiarEstatusMinutaUseCase
import com.sago.minutas.minutas.domain.FiltroMinutas
import com.sago.minutas.minutas.domain.ListarMinutasUseCase
import com.sago.minutas.minutas.domain.Minuta
import com.sago.minutas.minutas.domain.ObservarMinutasUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MinutaBandejaGerenteViewModel @Inject constructor(
    private val listarMinutasUseCase: ListarMinutasUseCase,
    private val cambiarEstatusMinutaUseCase: CambiarEstatusMinutaUseCase,
    private val observarMinutasUseCase: ObservarMinutasUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MinutaBandejaGerenteUiState())
    val uiState: StateFlow<MinutaBandejaGerenteUiState> = _uiState.asStateFlow()

    fun cargarMinutasPendientes() {
        if (_uiState.value.isLoading) return
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)

        viewModelScope.launch {
            val result = listarMinutasUseCase(
                page = 1,
                limit = 20,
                estatus = ESTATUS_PENDIENTE,
            )
            _uiState.value = when (result) {
                is ApiResult.Success -> _uiState.value.copy(
                    isLoading = false,
                    items = result.data.items,
                    error = null,
                )
                ApiResult.NetworkError -> pendientesLocales("error_network")
                is ApiResult.HttpError -> _uiState.value.copy(
                    isLoading = false,
                    error = result.code,
                )
                is ApiResult.UnknownError -> pendientesLocales("error_unknown")
            }
        }
    }

    fun cambiarEstatusMinuta(id: String, estatus: String) {
        if (_uiState.value.cambiandoEstatusId != null) return
        _uiState.value = _uiState.value.copy(cambiandoEstatusId = id, errorEstatus = null)

        viewModelScope.launch {
            val result = cambiarEstatusMinutaUseCase(id, estatus)
            _uiState.value = when (result) {
                is ApiResult.Success -> _uiState.value.copy(
                    cambiandoEstatusId = null,
                    errorEstatus = null,
                )
                ApiResult.NetworkError -> _uiState.value.copy(
                    cambiandoEstatusId = null,
                    errorEstatus = "error_network",
                )
                is ApiResult.HttpError -> _uiState.value.copy(
                    cambiandoEstatusId = null,
                    errorEstatus = result.code,
                )
                is ApiResult.UnknownError -> _uiState.value.copy(
                    cambiandoEstatusId = null,
                    errorEstatus = "error_unknown",
                )
            }
            if (result is ApiResult.Success) {
                cargarMinutasPendientes()
            }
        }
    }

    /**
     * Sin red la bandeja pinta las pendientes que ya estan en Room (lo ultimo que se refresco en
     * este dispositivo) y muestra el aviso de error; al volver la conexion se vuelve a pedir la
     * pagina. Asi el gerente no se queda con una pantalla vacia al abrir la app offline.
     */
    private suspend fun pendientesLocales(clave: String): MinutaBandejaGerenteUiState {
        val locales = observarMinutasUseCase(FiltroMinutas(estatus = ESTATUS_PENDIENTE)).first()
        return _uiState.value.copy(isLoading = false, items = locales, error = clave)
    }

    private companion object {
        const val ESTATUS_PENDIENTE = "Pendiente"
    }
}

data class MinutaBandejaGerenteUiState(
    val isLoading: Boolean = false,
    val items: List<Minuta> = emptyList(),
    val error: String? = null,
    val cambiandoEstatusId: String? = null,
    val errorEstatus: String? = null,
)

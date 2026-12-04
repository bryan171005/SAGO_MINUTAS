package com.sago.minutas.minutas.ui.form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sago.minutas.minutas.domain.Actividades
import com.sago.minutas.minutas.domain.AdjuntarFotoUseCase
import com.sago.minutas.minutas.domain.CrearMinutaUseCase
import com.sago.minutas.minutas.domain.Minuta
import com.sago.minutas.minutas.domain.NuevaMinuta
import com.sago.minutas.minutas.domain.OrigenFoto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Guarda la minuta en Room y avisa de inmediato: ya no espera el `201` del servidor.
 * La subida real la hara el sincronizador de WP17.
 */
@HiltViewModel
class MinutaFormViewModel @Inject constructor(
    private val crearMinutaUseCase: CrearMinutaUseCase,
    private val adjuntarFotoUseCase: AdjuntarFotoUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MinutaFormUiState())
    val uiState: StateFlow<MinutaFormUiState> = _uiState.asStateFlow()

    fun crearMinuta(
        cliente: String,
        clienteId: String? = null,
        vendedor: String,
        fecha: String,
        hora: String,
        detalles: String = "",
        talachear: Boolean = false,
        semaforear: Boolean = false,
        recolectarDesecho: Boolean = false,
        recolectarRenovado: Boolean = false,
        foto: OrigenFoto? = null,
    ) {
        if (_uiState.value.isLoading) return
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)

        viewModelScope.launch {
            try {
                val minuta = crearMinutaUseCase(
                    NuevaMinuta(
                        cliente = cliente,
                        vendedor = vendedor,
                        clienteId = clienteId,
                        fecha = fecha,
                        hora = hora,
                        detalles = detalles,
                        actividades = Actividades(
                            talachear = talachear,
                            semaforear = semaforear,
                            recolectarDesecho = recolectarDesecho,
                            recolectarRenovado = recolectarRenovado,
                        ),
                    )
                )
                if (foto != null) {
                    // La minuta ya esta en Room: la foto se guarda local y el worker la sube
                    // junto con la minuta (offline, WP18).
                    try {
                        adjuntarFotoUseCase(minuta.id, foto)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // La minuta ya se creo; si la foto falla, se puede reintentar en el detalle.
                    }
                }
                _uiState.update { estado ->
                    estado.copy(isLoading = false, minutaCreada = minuta)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Si Room falla no se debe quedar el boton bloqueado ni tumbar la app.
                _uiState.update { estado ->
                    estado.copy(isLoading = false, error = "error_unknown")
                }
            }
        }
    }
}

data class MinutaFormUiState(
    val isLoading: Boolean = false,
    val minutaCreada: Minuta? = null,
    val error: String? = null,
)

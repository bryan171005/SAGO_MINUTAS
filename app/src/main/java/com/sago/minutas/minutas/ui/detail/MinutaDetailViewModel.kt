package com.sago.minutas.minutas.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sago.minutas.core.network.claveError
import com.sago.minutas.minutas.domain.AdjuntarFotoUseCase
import com.sago.minutas.minutas.domain.GenerarResumenUseCase
import com.sago.minutas.minutas.domain.Minuta
import com.sago.minutas.minutas.domain.ObservarMinutaUseCase
import com.sago.minutas.minutas.domain.OrigenFoto
import com.sago.minutas.minutas.domain.RefrescarMinutaUseCase
import com.sago.minutas.minutas.domain.ReintentarFotoUseCase
import com.sago.minutas.minutas.domain.ResultadoFoto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Detalle offline-first: pinta la fila de Room y refresca desde la API en segundo plano.
 *
 * La foto (WP18) se comprime y se guarda en el dispositivo antes de tocar la red, asi que se ve
 * al instante y sobrevive a un cierre de la app; si la minuta aun no existe en el servidor, el
 * sincronizador la sube despues.
 */
@HiltViewModel
class MinutaDetailViewModel @Inject constructor(
    private val observarMinutaUseCase: ObservarMinutaUseCase,
    private val refrescarMinutaUseCase: RefrescarMinutaUseCase,
    private val adjuntarFotoUseCase: AdjuntarFotoUseCase,
    private val reintentarFotoUseCase: ReintentarFotoUseCase,
    private val generarResumenUseCase: GenerarResumenUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MinutaDetailUiState())
    val uiState: StateFlow<MinutaDetailUiState> = _uiState.asStateFlow()

    private var idActual: String? = null
    private var observacion: Job? = null

    fun cargarMinuta(id: String) {
        if (idActual == id) return
        idActual = id
        observacion?.cancel()
        _uiState.value = MinutaDetailUiState(isLoading = true)

        observacion = viewModelScope.launch {
            observarMinutaUseCase(id).collect { minuta ->
                _uiState.update { estado ->
                    // Si el worker termino de subir la foto mientras el detalle estaba abierto,
                    // el aviso de error de subida ya no aplica (WP18).
                    val fotoYaSubida = minuta != null && !minuta.fotoPendiente && minuta.fotoUrl != null
                    estado.copy(
                        minuta = minuta,
                        isLoading = false,
                        fotoError = if (fotoYaSubida) null else estado.fotoError,
                    )
                }
            }
        }
        refrescar(id)
    }

    /** Refresco desde la API; si falla, la minuta local se conserva. */
    fun refrescar(id: String? = idActual) {
        if (id == null) return
        if (_uiState.value.isRefreshing) return
        _uiState.update { it.copy(isRefreshing = true, error = null) }

        viewModelScope.launch {
            val resultado = refrescarMinutaUseCase(id)
            _uiState.update {
                it.copy(isRefreshing = false, error = resultado.claveError())
            }
        }
    }

    /** Adjunta una foto de galeria o camara; la guarda en local y, si se puede, la sube ya. */
    fun adjuntarFoto(id: String, origen: OrigenFoto) {
        if (_uiState.value.subiendoFoto) return
        _uiState.update { it.copy(subiendoFoto = true, fotoError = null) }

        viewModelScope.launch {
            val resultado = try {
                adjuntarFotoUseCase(id, origen)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ResultadoFoto.ErrorLectura
            }
            _uiState.update { estado ->
                when (resultado) {
                    is ResultadoFoto.Guardada,
                    is ResultadoFoto.Subida,
                    -> estado.copy(subiendoFoto = false, fotoError = null)

                    ResultadoFoto.ErrorLectura ->
                        estado.copy(subiendoFoto = false, fotoError = "error_foto")

                    is ResultadoFoto.ErrorSubida ->
                        estado.copy(subiendoFoto = false, fotoError = resultado.clave ?: "error_unknown")
                }
            }
        }
    }

    /** "Reintentar subida": vuelve a encolar la foto local sin pedirla otra vez. */
    fun reintentarFoto(id: String) {
        if (_uiState.value.subiendoFoto) return
        _uiState.update { it.copy(subiendoFoto = true, fotoError = null) }

        viewModelScope.launch {
            try {
                reintentarFotoUseCase(id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // El reintento solo encola; si falla, la foto local sigue intacta.
            }
            _uiState.update { it.copy(subiendoFoto = false) }
        }
    }

    /**
     * WP23: pide el resumen IA. La tarjeta se repinta sola cuando Room recibe el texto guardado.
     *
     * Una minuta que aun no existe en el servidor no puede resumirse, asi que se avisa sin
     * lanzar la peticion (el backend devolveria 404).
     */
    fun generarResumen(id: String, forzar: Boolean = false) {
        if (_uiState.value.generandoResumen) return
        if (_uiState.value.minuta?.pendienteSync == true) {
            _uiState.update { it.copy(errorResumen = "error_resumen_local") }
            return
        }
        _uiState.update { it.copy(generandoResumen = true, errorResumen = null) }

        viewModelScope.launch {
            val resultado = try {
                generarResumenUseCase(id = id, forzar = forzar)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            _uiState.update { estado ->
                estado.copy(
                    generandoResumen = false,
                    errorResumen = if (resultado == null) "error_unknown" else resultado.claveError(),
                )
            }
        }
    }
}

data class MinutaDetailUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val subiendoFoto: Boolean = false,
    val generandoResumen: Boolean = false,
    val minuta: Minuta? = null,
    val error: String? = null,
    val fotoError: String? = null,
    val errorResumen: String? = null,
)

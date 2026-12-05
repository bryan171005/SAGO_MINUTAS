package com.sago.minutas.minutas.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sago.minutas.core.network.claveError
import com.sago.minutas.minutas.domain.FiltroMinutas
import com.sago.minutas.minutas.domain.Minuta
import com.sago.minutas.minutas.domain.ObservarMinutasUseCase
import com.sago.minutas.minutas.domain.RefrescarMinutasUseCase
import com.sago.minutas.minutas.domain.ReintentarPendientesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Lista offline-first: pinta lo que hay en Room y, en paralelo, pide la pagina a la API.
 * Un fallo de red deja la lista local intacta (solo aparece [MinutaListUiState.errorRefresco]).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MinutaListViewModel @Inject constructor(
    private val observarMinutasUseCase: ObservarMinutasUseCase,
    private val refrescarMinutasUseCase: RefrescarMinutasUseCase,
    private val reintentarPendientesUseCase: ReintentarPendientesUseCase,
) : ViewModel() {

    private val filtro = MutableStateFlow<FiltroMinutas?>(null)
    private val refresco = MutableStateFlow(RefrescoUiState())

    val uiState: StateFlow<MinutaListUiState> = combine(
        filtro
            .filterNotNull()
            .flatMapLatest { actual ->
                observarMinutasUseCase(actual).map { minutas -> VistaLocal(minutas, cargada = true) }
            },
        refresco,
    ) { local, estadoRefresco ->
        MinutaListUiState(
            items = local.minutas,
            cargada = local.cargada,
            hayPendientes = local.minutas.any { it.pendienteSync },
            isRefreshing = estadoRefresco.isRefreshing,
            errorRefresco = estadoRefresco.error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = MinutaListUiState(),
    )

    /** Fija el filtro (una sola vez por valor) y lanza el refresco contra la API. */
    fun observar(vendedor: String?, estatus: String? = null) {
        val nuevo = FiltroMinutas(vendedor = vendedor, estatus = estatus)
        if (filtro.value == nuevo) return
        filtro.value = nuevo
        refrescar(nuevo)
    }

    /** Refresco manual (pull-to-refresh o boton). No vacia la lista si falla. */
    fun refrescar(filtroExplicito: FiltroMinutas? = filtro.value) {
        val actual = filtroExplicito ?: return
        if (refresco.value.isRefreshing) return
        refresco.value = refresco.value.copy(isRefreshing = true, error = null)

        viewModelScope.launch {
            val resultado = refrescarMinutasUseCase(actual)
            refresco.value = RefrescoUiState(
                isRefreshing = false,
                error = resultado.claveError(),
            )
        }
    }

    /** Boton "Reintentar": en WP16 delega en el sincronizador (no-op hasta WP17). */
    fun reintentarPendientes() {
        viewModelScope.launch { reintentarPendientesUseCase() }
    }
}

data class MinutaListUiState(
    val items: List<Minuta> = emptyList(),
    /** `true` cuando Room ya emitio al menos una vez (distingue "vacio" de "cargando"). */
    val cargada: Boolean = false,
    val hayPendientes: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorRefresco: String? = null,
)

private data class VistaLocal(
    val minutas: List<Minuta>,
    val cargada: Boolean,
)

private data class RefrescoUiState(
    val isRefreshing: Boolean = false,
    val error: String? = null,
)

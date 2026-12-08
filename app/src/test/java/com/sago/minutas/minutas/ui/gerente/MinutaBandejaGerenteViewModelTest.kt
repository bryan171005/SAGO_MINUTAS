package com.sago.minutas.minutas.ui.gerente

import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.minutas.domain.CambiarEstatusMinutaUseCase
import com.sago.minutas.minutas.domain.ListaMinutas
import com.sago.minutas.minutas.domain.ListarMinutasUseCase
import com.sago.minutas.minutas.domain.ObservarMinutasUseCase
import com.sago.minutas.testing.FakeMinutaRepository
import com.sago.minutas.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class MinutaBandejaGerenteViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun viewModel(repo: FakeMinutaRepository) = MinutaBandejaGerenteViewModel(
        listarMinutasUseCase = ListarMinutasUseCase(repo),
        cambiarEstatusMinutaUseCase = CambiarEstatusMinutaUseCase(repo),
        observarMinutasUseCase = ObservarMinutasUseCase(repo),
    )

    @Test
    fun sin_red_pinta_las_pendientes_que_ya_estan_en_room() = runTest {
        val repo = FakeMinutaRepository().apply {
            listarResult = ApiResult.NetworkError
            minutasFlow.value = listOf(
                FakeMinutaRepository.minuta(id = "m-1", pendienteSync = true),
            )
        }

        val vm = viewModel(repo)
        vm.cargarMinutasPendientes()

        assertEquals(1, vm.uiState.value.items.size)
        assertEquals("error_network", vm.uiState.value.error)
        assertEquals(false, vm.uiState.value.isLoading)
    }

    @Test
    fun cargar_pendientes_muestra_items_y_limpia_error() = runTest {
        val repo = FakeMinutaRepository().apply {
            listarResult = ApiResult.Success(
                ListaMinutas(
                    items = listOf(
                        FakeMinutaRepository.minuta(id = "m-1"),
                        FakeMinutaRepository.minuta(id = "m-2"),
                    ),
                    meta = FakeMinutaRepository.metaVacia(),
                )
            )
        }

        val vm = viewModel(repo)
        vm.cargarMinutasPendientes()

        assertEquals(2, vm.uiState.value.items.size)
        assertNull(vm.uiState.value.error)
        assertEquals(false, vm.uiState.value.isLoading)
    }

    @Test
    fun doble_toque_solo_cambia_el_estatus_una_vez() = runTest {
        val repo = FakeMinutaRepository().apply {
            cambiarEstatusResult = ApiResult.Success(FakeMinutaRepository.minuta(estatus = "Autorizado"))
        }
        val bloqueo = CompletableDeferred<Unit>()
        repo.bloqueo = bloqueo

        val vm = viewModel(repo)
        vm.cambiarEstatusMinuta("m-1", "Autorizado")

        // La primera petición sigue en curso: el segundo toque no debe disparar otra llamada.
        assertEquals("m-1", vm.uiState.value.cambiandoEstatusId)
        vm.cambiarEstatusMinuta("m-1", "Autorizado")
        vm.cambiarEstatusMinuta("m-1", "Rechazado")
        assertEquals(1, repo.cambiarEstatusLlamadas)

        bloqueo.complete(Unit)

        assertEquals(1, repo.cambiarEstatusLlamadas)
        assertEquals("Autorizado", repo.ultimoEstatus)
        assertNull(vm.uiState.value.cambiandoEstatusId)
    }

    @Test
    fun conflicto_se_reporta_como_error_de_estatus_y_no_como_error_de_lista() = runTest {
        val repo = FakeMinutaRepository().apply {
            cambiarEstatusResult = ApiResult.HttpError(409, "CONFLICT", "Transicion invalida")
        }

        val vm = viewModel(repo)
        vm.cambiarEstatusMinuta("m-1", "Autorizado")

        assertEquals("CONFLICT", vm.uiState.value.errorEstatus)
        assertNull(vm.uiState.value.error)
        assertNull(vm.uiState.value.cambiandoEstatusId)
    }
}

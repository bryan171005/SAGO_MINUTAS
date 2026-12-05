package com.sago.minutas.minutas.ui.list

import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.minutas.domain.ObservarMinutasUseCase
import com.sago.minutas.minutas.domain.RefrescarMinutasUseCase
import com.sago.minutas.minutas.domain.ReintentarPendientesUseCase
import com.sago.minutas.testing.FakeMinutaRepository
import com.sago.minutas.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MinutaListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun viewModel(repo: FakeMinutaRepository) = MinutaListViewModel(
        observarMinutasUseCase = ObservarMinutasUseCase(repo),
        refrescarMinutasUseCase = RefrescarMinutasUseCase(repo),
        reintentarPendientesUseCase = ReintentarPendientesUseCase(repo),
    )

    @Test
    fun observar_pinta_room_y_pasa_el_filtro_de_vendedor() = runTest {
        val repo = FakeMinutaRepository().apply {
            minutasFlow.value = listOf(
                FakeMinutaRepository.minuta(id = "m-1"),
                FakeMinutaRepository.minuta(id = "m-2"),
            )
        }

        val vm = viewModel(repo)
        vm.observar(vendedor = "Juan Perez")

        val state = vm.uiState.value
        assertEquals(2, state.items.size)
        assertTrue(state.cargada)
        assertEquals("Juan Perez", repo.ultimoFiltro?.vendedor)
        assertEquals(1, repo.refrescarLlamadas)
        assertFalse(state.isRefreshing)
        assertNull(state.errorRefresco)
    }

    @Test
    fun error_de_red_conserva_la_lista_local() = runTest {
        val repo = FakeMinutaRepository().apply {
            minutasFlow.value = listOf(FakeMinutaRepository.minuta(id = "m-1"))
            refrescarResult = ApiResult.NetworkError
        }

        val vm = viewModel(repo)
        vm.observar(vendedor = "Juan Perez")

        val state = vm.uiState.value
        assertEquals(1, state.items.size)
        assertEquals("error_network", state.errorRefresco)
        assertFalse(state.isRefreshing)
    }

    @Test
    fun http_error_expone_el_codigo_del_servidor() = runTest {
        val repo = FakeMinutaRepository().apply {
            refrescarResult = ApiResult.HttpError(403, "FORBIDDEN", "Rol insuficiente")
        }

        val vm = viewModel(repo)
        vm.observar(vendedor = null)

        assertEquals("FORBIDDEN", vm.uiState.value.errorRefresco)
    }

    @Test
    fun hay_pendientes_se_deriva_de_la_fila_local() = runTest {
        val repo = FakeMinutaRepository().apply {
            minutasFlow.value = listOf(
                FakeMinutaRepository.minuta(id = "m-1"),
                FakeMinutaRepository.minuta(id = "m-2", pendienteSync = true),
            )
        }

        val vm = viewModel(repo)
        vm.observar(vendedor = "Juan Perez")

        assertTrue(vm.uiState.value.hayPendientes)
    }

    @Test
    fun room_actualiza_la_lista_sin_volver_a_pedir_la_api() = runTest {
        val repo = FakeMinutaRepository().apply {
            minutasFlow.value = listOf(FakeMinutaRepository.minuta(id = "m-1"))
        }

        val vm = viewModel(repo)
        vm.observar(vendedor = "Juan Perez")
        assertEquals(1, vm.uiState.value.items.size)

        repo.minutasFlow.value = repo.minutasFlow.value + FakeMinutaRepository.minuta(id = "m-2")

        assertEquals(2, vm.uiState.value.items.size)
        assertEquals(1, repo.refrescarLlamadas)
    }

    @Test
    fun reintentar_delega_en_el_sincronizador() = runTest {
        val repo = FakeMinutaRepository()
        val vm = viewModel(repo)

        vm.reintentarPendientes()

        assertEquals(1, repo.reintentosLlamadas)
    }
}

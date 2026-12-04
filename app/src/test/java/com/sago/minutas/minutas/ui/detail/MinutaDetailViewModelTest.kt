package com.sago.minutas.minutas.ui.detail

import android.net.Uri
import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.minutas.data.local.AlmacenFotos
import com.sago.minutas.minutas.domain.AdjuntarFotoUseCase
import com.sago.minutas.minutas.domain.GenerarResumenUseCase
import com.sago.minutas.minutas.domain.ObservarMinutaUseCase
import com.sago.minutas.minutas.domain.OrigenFoto
import com.sago.minutas.minutas.domain.RefrescarMinutaUseCase
import com.sago.minutas.minutas.domain.ReintentarFotoUseCase
import com.sago.minutas.minutas.domain.Sincronizador
import com.sago.minutas.testing.FakeMinutaRepository
import com.sago.minutas.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.File

/** WP18: el detalle pinta Room y adjunta la foto con el mismo use case que usa el worker. */
class MinutaDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val archivo = File("fotos/m-1.jpg")

    private fun viewModel(
        repo: FakeMinutaRepository,
        almacen: AlmacenFotos = AlmacenFotosFalso(archivo.path),
    ) = MinutaDetailViewModel(
        observarMinutaUseCase = ObservarMinutaUseCase(repo),
        refrescarMinutaUseCase = RefrescarMinutaUseCase(repo),
        adjuntarFotoUseCase = AdjuntarFotoUseCase(almacen, repo, SincronizadorFalso()),
        reintentarFotoUseCase = ReintentarFotoUseCase(repo),
        generarResumenUseCase = GenerarResumenUseCase(repo),
    )

    @Test
    fun cargar_pinta_la_minuta_que_ya_esta_en_room() {
        val repo = FakeMinutaRepository().apply {
            minutasFlow.value = listOf(FakeMinutaRepository.minuta(id = "m-1"))
        }
        val vm = viewModel(repo)

        vm.cargarMinuta("m-1")

        assertEquals("m-1", vm.uiState.value.minuta?.id)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun adjuntar_foto_ok_la_sube_y_limpia_el_error() {
        val repo = FakeMinutaRepository().apply {
            minutasFlow.value = listOf(FakeMinutaRepository.minuta(id = "m-1"))
            subirFotoResult = ApiResult.Success(
                FakeMinutaRepository.minuta(id = "m-1").copy(fotoUrl = "https://fotos.test/m-1.jpg")
            )
        }
        val vm = viewModel(repo)

        vm.adjuntarFoto("m-1", OrigenFoto.Archivo(archivo))

        assertNull(vm.uiState.value.fotoError)
        assertFalse(vm.uiState.value.subiendoFoto)
        assertEquals(1, repo.registrarFotoLlamadas)
    }

    @Test
    fun una_foto_ilegible_muestra_error_foto() {
        val repo = FakeMinutaRepository().apply {
            minutasFlow.value = listOf(FakeMinutaRepository.minuta(id = "m-1"))
        }
        val vm = viewModel(repo, almacen = AlmacenFotosFalso(null))

        vm.adjuntarFoto("m-1", OrigenFoto.Archivo(archivo))

        assertEquals("error_foto", vm.uiState.value.fotoError)
        assertFalse(vm.uiState.value.subiendoFoto)
        assertEquals(0, repo.registrarFotoLlamadas)
    }

    @Test
    fun el_aviso_de_error_se_limpia_cuando_el_worker_sube_la_foto() {
        val repo = FakeMinutaRepository().apply {
            minutasFlow.value = listOf(FakeMinutaRepository.minuta(id = "m-1"))
            subirFotoResult = ApiResult.NetworkError
        }
        val vm = viewModel(repo)
        vm.cargarMinuta("m-1")

        vm.adjuntarFoto("m-1", OrigenFoto.Archivo(archivo))
        assertEquals("error_network", vm.uiState.value.fotoError)

        // Mientras siga pendiente, el aviso se conserva.
        repo.minutasFlow.value = listOf(
            FakeMinutaRepository.minuta(id = "m-1").copy(fotoPendiente = true),
        )
        assertEquals("error_network", vm.uiState.value.fotoError)

        // El worker la sube en segundo plano: Room emite la fila con fotoUrl y sin pendiente.
        repo.minutasFlow.value = listOf(
            FakeMinutaRepository.minuta(id = "m-1").copy(
                fotoUrl = "https://fotos.test/m-1.jpg",
                fotoPendiente = false,
            ),
        )
        assertNull(vm.uiState.value.fotoError)
    }

    @Test
    fun reintentar_subida_encola_la_foto_sin_pedirla_de_nuevo() {
        val repo = FakeMinutaRepository().apply {
            minutasFlow.value = listOf(FakeMinutaRepository.minuta(id = "m-1"))
        }
        val vm = viewModel(repo)

        vm.reintentarFoto("m-1")

        assertEquals(1, repo.reintentarFotoLlamadas)
        assertFalse(vm.uiState.value.subiendoFoto)
    }

    // --- WP23: resumen IA ---

    @Test
    fun generar_resumen_ok_limpia_el_error() {
        val repo = FakeMinutaRepository().apply {
            minutasFlow.value = listOf(FakeMinutaRepository.minuta(id = "m-1"))
            generarResumenResult = ApiResult.Success(
                FakeMinutaRepository.minuta(id = "m-1").copy(resumenIA = "Resumen de prueba")
            )
        }
        val vm = viewModel(repo)
        vm.cargarMinuta("m-1")

        vm.generarResumen("m-1")

        assertEquals(1, repo.generarResumenLlamadas)
        assertEquals("m-1", repo.ultimoId)
        assertNull(vm.uiState.value.errorResumen)
        assertFalse(vm.uiState.value.generandoResumen)
    }

    @Test
    fun regenerar_pasa_forzar_al_repositorio() {
        val repo = FakeMinutaRepository().apply {
            minutasFlow.value = listOf(FakeMinutaRepository.minuta(id = "m-1"))
            generarResumenResult = ApiResult.Success(
                FakeMinutaRepository.minuta(id = "m-1").copy(resumenIA = "Otro resumen")
            )
        }
        val vm = viewModel(repo)
        vm.cargarMinuta("m-1")

        vm.generarResumen("m-1", forzar = true)

        assertEquals(true, repo.ultimoForzar)
    }

    @Test
    fun un_502_expone_el_codigo_AI_UNAVAILABLE() {
        val repo = FakeMinutaRepository().apply {
            minutasFlow.value = listOf(FakeMinutaRepository.minuta(id = "m-1"))
            generarResumenResult = ApiResult.HttpError(
                status = 502,
                code = "AI_UNAVAILABLE",
                message = "No se pudo generar el resumen con IA",
            )
        }
        val vm = viewModel(repo)
        vm.cargarMinuta("m-1")

        vm.generarResumen("m-1")

        assertEquals("AI_UNAVAILABLE", vm.uiState.value.errorResumen)
        assertFalse(vm.uiState.value.generandoResumen)
    }

    @Test
    fun una_minuta_sin_sincronizar_no_pide_el_resumen() {
        val repo = FakeMinutaRepository().apply {
            minutasFlow.value = listOf(
                FakeMinutaRepository.minuta(id = "m-1", pendienteSync = true),
            )
        }
        val vm = viewModel(repo)
        vm.cargarMinuta("m-1")

        vm.generarResumen("m-1")

        assertEquals(0, repo.generarResumenLlamadas)
        assertEquals("error_resumen_local", vm.uiState.value.errorResumen)
        assertFalse(vm.uiState.value.generandoResumen)
    }
}

private class AlmacenFotosFalso(private val ruta: String?) : AlmacenFotos {
    override suspend fun guardar(id: String, uri: Uri): String? = ruta
    override suspend fun guardar(id: String, origen: File): String? = ruta
    override fun archivo(id: String): File = File("fotos/$id.jpg")
}

private class SincronizadorFalso : Sincronizador {
    override fun encolarSincronizacion() = Unit
    override fun reintentarPendientes() = Unit
}

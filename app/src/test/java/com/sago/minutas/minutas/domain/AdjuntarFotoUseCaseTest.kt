package com.sago.minutas.minutas.domain

import android.net.Uri
import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.minutas.data.local.AlmacenFotos
import com.sago.minutas.testing.FakeMinutaRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * WP18: la foto se guarda en local primero y se sube cuando la minuta ya existe en la API.
 * `OrigenFoto.Galeria` no se puede usar en tests JVM porque `Uri` es una clase de Android;
 * el camino de archivo (camara) usa exactamente la misma logica despues de leer la imagen.
 */
class AdjuntarFotoUseCaseTest {

    private val archivo = File("fotos/m-1.jpg")

    @Test
    fun minuta_pendiente_guarda_local_y_encola_sin_llamar_a_la_api() = runTest {
        val repo = FakeMinutaRepository().apply {
            minutasFlow.value = listOf(FakeMinutaRepository.minuta(id = "m-1", pendienteSync = true))
        }
        val sincronizador = SincronizadorFalso()
        val caso = AdjuntarFotoUseCase(AlmacenFalso(archivo.path), repo, sincronizador)

        val resultado = caso("m-1", OrigenFoto.Archivo(archivo))

        assertTrue(resultado is ResultadoFoto.Guardada)
        assertEquals(1, repo.registrarFotoLlamadas)
        assertEquals(1, sincronizador.encolados)
    }

    @Test
    fun minuta_sincronizada_sube_la_foto_en_el_acto_y_no_encola() = runTest {
        val repo = FakeMinutaRepository().apply {
            minutasFlow.value = listOf(FakeMinutaRepository.minuta(id = "m-1"))
            subirFotoResult = ApiResult.Success(
                FakeMinutaRepository.minuta(id = "m-1").copy(fotoUrl = "https://fotos.test/m-1.jpg")
            )
        }
        val sincronizador = SincronizadorFalso()
        val caso = AdjuntarFotoUseCase(AlmacenFalso(archivo.path), repo, sincronizador)

        val resultado = caso("m-1", OrigenFoto.Archivo(archivo))

        assertTrue(resultado is ResultadoFoto.Subida)
        assertEquals(1, repo.registrarFotoLlamadas)
        assertEquals("m-1", repo.ultimoId)
        assertEquals(0, sincronizador.encolados)
    }

    @Test
    fun si_la_subida_falla_deja_la_foto_local_y_encola_el_reintento() = runTest {
        val repo = FakeMinutaRepository().apply {
            minutasFlow.value = listOf(FakeMinutaRepository.minuta(id = "m-1"))
            subirFotoResult = ApiResult.NetworkError
        }
        val sincronizador = SincronizadorFalso()
        val caso = AdjuntarFotoUseCase(AlmacenFalso(archivo.path), repo, sincronizador)

        val resultado = caso("m-1", OrigenFoto.Archivo(archivo))

        assertEquals(ResultadoFoto.ErrorSubida("error_network"), resultado)
        assertEquals(1, repo.registrarFotoLlamadas)
        assertEquals(1, sincronizador.encolados)
    }

    @Test
    fun una_imagen_ilegible_no_toca_room_ni_la_cola() = runTest {
        val repo = FakeMinutaRepository()
        val sincronizador = SincronizadorFalso()
        val caso = AdjuntarFotoUseCase(AlmacenFalso(null), repo, sincronizador)

        val resultado = caso("m-1", OrigenFoto.Archivo(archivo))

        assertEquals(ResultadoFoto.ErrorLectura, resultado)
        assertEquals(0, repo.registrarFotoLlamadas)
        assertEquals(0, sincronizador.encolados)
    }

    @Test
    fun si_la_minuta_no_esta_en_room_se_trata_como_pendiente() = runTest {
        val repo = FakeMinutaRepository()
        val sincronizador = SincronizadorFalso()
        val caso = AdjuntarFotoUseCase(AlmacenFalso(archivo.path), repo, sincronizador)

        val resultado = caso("m-1", OrigenFoto.Archivo(archivo))

        assertTrue(resultado is ResultadoFoto.Guardada)
        assertEquals(1, sincronizador.encolados)
    }
}

private class AlmacenFalso(private val ruta: String?) : AlmacenFotos {
    override suspend fun guardar(id: String, uri: Uri): String? = ruta
    override suspend fun guardar(id: String, origen: File): String? = ruta
    override fun archivo(id: String): File = File("fotos/$id.jpg")
}

private class SincronizadorFalso : Sincronizador {
    var encolados = 0
    override fun encolarSincronizacion() {
        encolados++
    }

    override fun reintentarPendientes() = Unit
}

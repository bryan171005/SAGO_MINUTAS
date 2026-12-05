package com.sago.minutas.minutas.ui.form

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import com.sago.minutas.R
import com.sago.minutas.clientes.domain.Cliente
import com.sago.minutas.clientes.domain.ClienteRepository
import com.sago.minutas.clientes.domain.ListaClientes
import com.sago.minutas.clientes.ui.ClienteListViewModel
import com.sago.minutas.clientes.ui.createClienteListViewModel
import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.minutas.data.local.AlmacenFotos
import com.sago.minutas.minutas.domain.Actividades
import com.sago.minutas.minutas.domain.AdjuntarFotoUseCase
import com.sago.minutas.minutas.domain.CrearMinutaUseCase
import com.sago.minutas.minutas.domain.Minuta
import com.sago.minutas.minutas.domain.MinutaRepository
import com.sago.minutas.minutas.domain.NuevaMinuta
import com.sago.minutas.minutas.domain.Sincronizador
import android.net.Uri
import java.io.File

@RunWith(AndroidJUnit4::class)
class MinutaFormScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun crear_minuta_exitoso_envia_datos_al_use_case() {
        val fakeRepo = FakeMinutaRepository()

        val clienteViewModel = createClienteListViewModel(FakeClienteRepository())
        val formViewModel = MinutaFormViewModel(CrearMinutaUseCase(fakeRepo), fakeAdjuntar(fakeRepo))

        composeRule.setContent {
            MinutaFormScreen(
                onMinutaCreada = { /* navegar a lista */ },
                onVolver = { /* volver a lista */ },
                viewModel = formViewModel,
                clienteViewModel = clienteViewModel,
            )
        }

        // Seleccionar cliente desde el dropdown
        composeRule.onNodeWithText("Seleccionar cliente").performClick()
        composeRule.onNodeWithText("Acme").performClick()

        // Llenar campos
        composeRule.onNodeWithText("Vendedor").performTextInput("Juan Perez")
        composeRule.onNodeWithText("Fecha (yyyy-mm-dd o dd/mm/yyyy)").performTextInput("2026-12-01")
        composeRule.onNodeWithText("Hora (HH:mm)").performTextInput("09:30")

        // Marcar actividad Talachear
        composeRule.onNodeWithText("Talachear").performClick()

        // Crear minuta
        composeRule.onNodeWithText("Crear minuta").performClick()

        // Verificar que el use case recibio los datos correctos
        assertTrue(fakeRepo.wasCalled)
        val ultima = fakeRepo.ultimaNuevaMinuta
        if (ultima == null) throw AssertionError("Expected non-null nuevaMinuta")
        assertEquals("Acme", ultima.cliente)
        assertEquals("cli-1", ultima.clienteId)
        assertEquals("Juan Perez", ultima.vendedor)
        assertEquals("2026-12-01", ultima.fecha)
        assertEquals("09:30", ultima.hora)
        assertTrue(ultima.actividades.talachear)
    }

    @Test
    fun crear_minuta_local_navega_sin_esperar_al_servidor() {
        val fakeRepo = FakeMinutaRepository()
        var creada: Minuta? = null

        val clienteViewModel = createClienteListViewModel(FakeClienteRepository())
        val formViewModel = MinutaFormViewModel(CrearMinutaUseCase(fakeRepo), fakeAdjuntar(fakeRepo))

        composeRule.setContent {
            MinutaFormScreen(
                onMinutaCreada = { creada = it },
                onVolver = { },
                viewModel = formViewModel,
                clienteViewModel = clienteViewModel,
            )
        }

        composeRule.onNodeWithText("Seleccionar cliente").performClick()
        composeRule.onNodeWithText("Acme").performClick()
        composeRule.onNodeWithText("Vendedor").performTextInput("Juan")
        composeRule.onNodeWithText("Fecha (yyyy-mm-dd o dd/mm/yyyy)").performTextInput("2026-12-01")
        composeRule.onNodeWithText("Hora (HH:mm)").performTextInput("09:30")
        composeRule.onNodeWithText("Crear minuta").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) { creada != null }
        assertEquals("m-1", creada?.id)
        assertTrue(creada?.pendienteSync == true)
    }

    @Test
    fun boton_crear_esta_deshabilitado_sin_campos() {
        val fakeRepo = FakeMinutaRepository()
        val useCase = CrearMinutaUseCase(fakeRepo)

        val clienteViewModel = createClienteListViewModel(FakeClienteRepository())
        val formViewModel = MinutaFormViewModel(useCase, fakeAdjuntar(fakeRepo))

        composeRule.setContent {
            MinutaFormScreen(
                onMinutaCreada = { },
                onVolver = { },
                viewModel = formViewModel,
                clienteViewModel = clienteViewModel,
            )
        }

        // El boton deberia estar deshabilitado inicialmente (no hay cliente seleccionado)
        composeRule.onNodeWithText("Crear minuta").assertIsDisplayed()
        composeRule.onNodeWithText("Crear minuta").assertIsNotEnabled()
    }
}

private class FakeClienteRepository : ClienteRepository {
    override suspend fun listar(): ApiResult<ListaClientes> = ApiResult.Success(
        ListaClientes(items = listOf(
            Cliente(
                id = "cli-1",
                nombre = "Acme",
                direccion = "Calle 1",
                contacto = "Juan",
                telefono = "555",
                activo = true,
                nombreEmpresa = null,
                ciudad = null,
                contactoPrincipal = null,
                unidadesTotales = null,
                fechaRegistro = null,
                createdAt = null,
                updatedAt = null,
            )
        ))
    )
}

private class FakeMinutaRepository : MinutaRepository {
    var wasCalled = false
    var ultimaNuevaMinuta: NuevaMinuta? = null
    var localToReturn: Minuta = Minuta(
        id = "m-1",
        cliente = "Acme",
        vendedor = "Juan Perez",
        clienteId = "cli-1",
        clienteNombre = null,
        vendedorId = null,
        vendedorNombre = null,
        fecha = "2026-12-01",
        fechaISO = null,
        hora = "09:30",
        detalles = "",
        actividades = Actividades(),
        estatus = "Pendiente",
        fotoUrl = null,
        ubicacion = null,
        createdAt = null,
        updatedAt = null,
        pendienteSync = true,
    )

    override suspend fun listar(
        page: Int,
        limit: Int,
        estatus: String?,
        cliente: String?,
        vendedor: String?,
    ): ApiResult<com.sago.minutas.minutas.domain.ListaMinutas> = throw UnsupportedOperationException()

    override suspend fun obtener(id: String): ApiResult<Minuta> = throw UnsupportedOperationException()

    override suspend fun crear(nuevaMinuta: NuevaMinuta): ApiResult<Minuta> =
        throw UnsupportedOperationException()

    override suspend fun cambiarEstatus(id: String, estatus: String): ApiResult<Minuta> =
        throw UnsupportedOperationException()

    override suspend fun subirFoto(id: String, foto: okhttp3.MultipartBody.Part): ApiResult<Minuta> =
        throw UnsupportedOperationException()

    override suspend fun generarResumen(id: String, forzar: Boolean): ApiResult<Minuta> =
        throw UnsupportedOperationException()

    override fun observarMinutas(
        filtro: com.sago.minutas.minutas.domain.FiltroMinutas,
    ): kotlinx.coroutines.flow.Flow<List<Minuta>> = throw UnsupportedOperationException()

    override fun observarMinuta(id: String): kotlinx.coroutines.flow.Flow<Minuta?> =
        throw UnsupportedOperationException()

    override suspend fun refrescar(
        filtro: com.sago.minutas.minutas.domain.FiltroMinutas,
    ): ApiResult<Unit> = throw UnsupportedOperationException()

    override suspend fun refrescarMinuta(id: String): ApiResult<Unit> =
        throw UnsupportedOperationException()

    override suspend fun crearLocal(nuevaMinuta: NuevaMinuta): Minuta {
        wasCalled = true
        ultimaNuevaMinuta = nuevaMinuta
        return localToReturn
    }

    override suspend fun reintentarPendientes() = Unit

    override suspend fun registrarFotoLocal(id: String, ruta: String) = Unit

    override suspend fun reintentarFoto(id: String) = Unit
}

/** Use case real con dependencias falsas: los tests de UI no adjuntan foto. */
private fun fakeAdjuntar(repo: MinutaRepository): AdjuntarFotoUseCase =
    AdjuntarFotoUseCase(FakeAlmacenFotos(), repo, FakeSincronizador())

private class FakeAlmacenFotos : AlmacenFotos {
    override suspend fun guardar(id: String, uri: Uri): String? = null
    override suspend fun guardar(id: String, origen: File): String? = null
    override fun archivo(id: String): File = File(id)
}

private class FakeSincronizador : Sincronizador {
    override fun encolarSincronizacion() = Unit
    override fun reintentarPendientes() = Unit
}

package com.sago.minutas.minutas.ui.list

import android.graphics.Bitmap
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sago.minutas.R
import com.sago.minutas.auth.ui.SessionUiState
import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.core.session.Rol
import com.sago.minutas.minutas.domain.Actividades
import com.sago.minutas.minutas.domain.FiltroMinutas
import com.sago.minutas.minutas.domain.ListaMinutas
import com.sago.minutas.minutas.domain.Minuta
import com.sago.minutas.minutas.domain.MinutaRepository
import com.sago.minutas.minutas.domain.NuevaMinuta
import com.sago.minutas.minutas.domain.ObservarMinutasUseCase
import com.sago.minutas.minutas.domain.RefrescarMinutasUseCase
import com.sago.minutas.minutas.domain.ReintentarPendientesUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import okhttp3.MultipartBody
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MinutaListScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun muestra_badge_y_reintentar_cuando_hay_minutas_locales() {
        val repo = FakeMinutaRepository().apply {
            minutas.value = listOf(
                minuta(id = "m-1", pendienteSync = true),
                minuta(id = "m-2", pendienteSync = false),
            )
        }
        val viewModel = viewModel(repo)

        composeRule.setContent {
            MinutaListScreen(
                onNuevaMinuta = { },
                onMinutaClick = { },
                onLogout = { },
                sessionUiState = SessionUiState.Authenticated(
                    rol = Rol.OPERADOR,
                    nombre = "Juan Perez",
                ),
                viewModel = viewModel,
            )
        }

        composeRule.onNodeWithText(composeRule.activity.getString(R.string.minuta_reintentar)).assertIsDisplayed()
        composeRule.onAllNodesWithText(composeRule.activity.getString(R.string.minuta_sin_sincronizar)).assertCountEquals(1)

        guardarCaptura("wp16-01-lista-sin-sincronizar.png")
    }

    @Test
    fun sin_pendientes_no_muestra_reintentar() {
        val repo = FakeMinutaRepository().apply {
            minutas.value = listOf(minuta(id = "m-1", pendienteSync = false))
        }
        val viewModel = viewModel(repo)

        composeRule.setContent {
            MinutaListScreen(
                onNuevaMinuta = { },
                onMinutaClick = { },
                onLogout = { },
                sessionUiState = SessionUiState.Authenticated(
                    rol = Rol.OPERADOR,
                    nombre = "Juan Perez",
                ),
                viewModel = viewModel,
            )
        }

        composeRule.onAllNodesWithText(composeRule.activity.getString(R.string.minuta_reintentar)).assertCountEquals(0)
        composeRule.onAllNodesWithText(composeRule.activity.getString(R.string.minuta_sin_sincronizar)).assertCountEquals(0)
    }

    private fun viewModel(repo: MinutaRepository) = MinutaListViewModel(
        observarMinutasUseCase = ObservarMinutasUseCase(repo),
        refrescarMinutasUseCase = RefrescarMinutasUseCase(repo),
        reintentarPendientesUseCase = ReintentarPendientesUseCase(repo),
    )

    /** Evidencia WP16: PNG real del composable renderizado en el emulador. */
    private fun guardarCaptura(nombre: String) {
        val dir = InstrumentationRegistry.getInstrumentation()
            .targetContext
            .getExternalFilesDir(null) ?: return
        val archivo = File(dir, nombre)
        archivo.outputStream().use { salida ->
            composeRule.onRoot()
                .captureToImage()
                .asAndroidBitmap()
                .compress(Bitmap.CompressFormat.PNG, 100, salida)
        }
        Log.i("WP16", "captura guardada en ${archivo.absolutePath}")
    }
}

private class FakeMinutaRepository : MinutaRepository {

    val minutas = MutableStateFlow<List<Minuta>>(emptyList())

    override fun observarMinutas(filtro: FiltroMinutas): Flow<List<Minuta>> = minutas

    override fun observarMinuta(id: String): Flow<Minuta?> =
        minutas.map { lista -> lista.firstOrNull { it.id == id } }

    override suspend fun refrescar(filtro: FiltroMinutas): ApiResult<Unit> = ApiResult.Success(Unit)

    override suspend fun refrescarMinuta(id: String): ApiResult<Unit> = ApiResult.Success(Unit)

    override suspend fun crearLocal(nuevaMinuta: NuevaMinuta): Minuta =
        throw UnsupportedOperationException()

    override suspend fun reintentarPendientes() = Unit

    override suspend fun registrarFotoLocal(id: String, ruta: String) = Unit

    override suspend fun reintentarFoto(id: String) = Unit

    override suspend fun listar(
        page: Int,
        limit: Int,
        estatus: String?,
        cliente: String?,
        vendedor: String?,
    ): ApiResult<ListaMinutas> = throw UnsupportedOperationException()

    override suspend fun obtener(id: String): ApiResult<Minuta> = throw UnsupportedOperationException()

    override suspend fun crear(nuevaMinuta: NuevaMinuta): ApiResult<Minuta> =
        throw UnsupportedOperationException()

    override suspend fun cambiarEstatus(id: String, estatus: String): ApiResult<Minuta> =
        throw UnsupportedOperationException()

    override suspend fun subirFoto(id: String, foto: MultipartBody.Part): ApiResult<Minuta> =
        throw UnsupportedOperationException()

    override suspend fun generarResumen(id: String, forzar: Boolean): ApiResult<Minuta> =
        throw UnsupportedOperationException()
}

private fun minuta(id: String, pendienteSync: Boolean): Minuta = Minuta(
    id = id,
    cliente = "Acme",
    vendedor = "Juan Perez",
    clienteId = "cli-1",
    clienteNombre = "Acme",
    vendedorId = "uid-1",
    vendedorNombre = "Juan Perez",
    fecha = "02/12/2026",
    fechaISO = "2026-12-02",
    hora = "20:15:00",
    detalles = "demo",
    actividades = Actividades(),
    estatus = "Pendiente",
    fotoUrl = null,
    ubicacion = null,
    createdAt = "2026-12-02T20:15:00.000Z",
    updatedAt = "2026-12-02T20:15:00.000Z",
    pendienteSync = pendienteSync,
)

package com.sago.minutas.minutas.ui.form

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.content.ContextCompat
import coil3.compose.AsyncImage
import com.sago.minutas.R
import com.sago.minutas.core.ui.mensajeError
import com.sago.minutas.core.ui.rememberCamaraLauncher
import com.sago.minutas.core.ui.rememberGaleriaLauncher
import com.sago.minutas.clientes.ui.ClienteDropdown
import com.sago.minutas.clientes.ui.ClienteListViewModel
import com.sago.minutas.core.ui.theme.SagoInk
import com.sago.minutas.minutas.domain.OrigenFoto
import java.io.File
import java.util.Locale

@Composable
fun MinutaFormScreen(
    onMinutaCreada: (com.sago.minutas.minutas.domain.Minuta) -> Unit,
    onVolver: () -> Unit,
    vendedorSugerido: String? = null,
    viewModel: MinutaFormViewModel = hiltViewModel(),
    clienteViewModel: ClienteListViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var clienteId by remember { mutableStateOf("") }
    var clienteNombre by remember { mutableStateOf("") }
    var vendedor by remember(vendedorSugerido) { mutableStateOf(vendedorSugerido.orEmpty()) }
    var fecha by remember { mutableStateOf("") }
    var hora by remember { mutableStateOf("") }
    var detalles by remember { mutableStateOf("") }
    var talachear by remember { mutableStateOf(false) }
    var semaforear by remember { mutableStateOf(false) }
    var recolectarDesecho by remember { mutableStateOf(false) }
    var recolectarRenovado by remember { mutableStateOf(false) }
    var fotoGaleria by remember { mutableStateOf<Uri?>(null) }
    var fotoCamara by remember { mutableStateOf<File?>(null) }

    val lanzarCamara = rememberCamaraLauncher { archivo ->
        fotoCamara = archivo
        fotoGaleria = null
    }
    val lanzarGaleria = rememberGaleriaLauncher { uri ->
        fotoGaleria = uri
        fotoCamara = null
    }
    val modeloFoto: Any? = fotoGaleria ?: fotoCamara

    val contexto = LocalContext.current
    var permisoUbicacionDenegado by remember { mutableStateOf(false) }
    val lanzarPermisoUbicacion = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permisos ->
        val concedido = permisos[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permisos[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        permisoUbicacionDenegado = !concedido
        if (concedido) viewModel.capturarUbicacion()
    }
    val solicitarUbicacion: () -> Unit = {
        val fino = ContextCompat.checkSelfPermission(contexto, Manifest.permission.ACCESS_FINE_LOCATION)
        val grueso = ContextCompat.checkSelfPermission(contexto, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (fino == PackageManager.PERMISSION_GRANTED || grueso == PackageManager.PERMISSION_GRANTED) {
            permisoUbicacionDenegado = false
            viewModel.capturarUbicacion()
        } else {
            lanzarPermisoUbicacion.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    LaunchedEffect(state.minutaCreada) {
        state.minutaCreada?.let(onMinutaCreada)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.minuta_formulario_titulo),
            style = MaterialTheme.typography.headlineMedium,
            color = SagoInk,
        )

        ClienteDropdown(
            onClienteSeleccionado = { id, nombre ->
                clienteId = id
                clienteNombre = nombre
            },
            clienteSeleccionado = if (clienteId.isNotEmpty()) clienteId else null,
            viewModel = clienteViewModel,
        )

        TextField(
            value = vendedor,
            onValueChange = { vendedor = it },
            label = { Text(text = stringResource(R.string.minuta_campo_vendedor)) },
            modifier = Modifier.fillMaxWidth(),
        )

        TextField(
            value = fecha,
            onValueChange = { fecha = it },
            label = { Text(text = stringResource(R.string.minuta_campo_fecha)) },
            modifier = Modifier.fillMaxWidth(),
        )

        TextField(
            value = hora,
            onValueChange = { hora = it },
            label = { Text(text = stringResource(R.string.minuta_campo_hora)) },
            modifier = Modifier.fillMaxWidth(),
        )

        TextField(
            value = detalles,
            onValueChange = { detalles = it },
            label = { Text(text = stringResource(R.string.minuta_campo_detalles)) },
            modifier = Modifier.fillMaxWidth(),
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.minuta_campo_actividades),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilaActividad(
                texto = stringResource(R.string.minuta_actividad_talachear),
                marcada = talachear,
                onMarcar = { talachear = it },
            )
            FilaActividad(
                texto = stringResource(R.string.minuta_actividad_semaforear),
                marcada = semaforear,
                onMarcar = { semaforear = it },
            )
            FilaActividad(
                texto = stringResource(R.string.minuta_actividad_recolectar_desecho),
                marcada = recolectarDesecho,
                onMarcar = { recolectarDesecho = it },
            )
            FilaActividad(
                texto = stringResource(R.string.minuta_actividad_recolectar_renovado),
                marcada = recolectarRenovado,
                onMarcar = { recolectarRenovado = it },
            )
        }

        state.error?.let { errorKey ->
            Text(
                text = stringResource(R.string.error_al_crear_minuta, mensajeError(errorKey)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        // Foto opcional: se guarda comprimida en el dispositivo al crear la minuta (WP18).
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.minuta_foto),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.minuta_foto_opcional),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (modeloFoto != null) {
                AsyncImage(
                    model = modeloFoto,
                    contentDescription = stringResource(R.string.minuta_foto),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = lanzarCamara,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = stringResource(R.string.minuta_capturar_foto))
                }
                OutlinedButton(
                    onClick = lanzarGaleria,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = stringResource(R.string.minuta_elegir_galeria))
                }
            }
        }

        // GPS opcional: un solo punto por minuta. Sin permiso se puede crear igual.
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.minuta_ubicacion),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            val ubicacion = state.ubicacion
            if (ubicacion == null) {
                Text(
                    text = stringResource(R.string.minuta_ubicacion_sin),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                ubicacion.texto?.takeIf { it.isNotBlank() }?.let { texto ->
                    Text(
                        text = texto,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(
                    text = String.format(Locale.US, "%.5f, %.5f", ubicacion.latitud, ubicacion.longitud),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = solicitarUbicacion,
                    enabled = !state.capturandoUbicacion,
                ) {
                    Text(
                        text = stringResource(
                            if (ubicacion == null) {
                                R.string.minuta_ubicacion_capturar
                            } else {
                                R.string.minuta_ubicacion_actualizar
                            },
                        ),
                    )
                }
                if (state.capturandoUbicacion) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.minuta_ubicacion_capturando),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                if (ubicacion != null && !state.capturandoUbicacion) {
                    TextButton(onClick = { viewModel.limpiarUbicacion() }) {
                        Text(text = stringResource(R.string.minuta_ubicacion_quitar))
                    }
                }
            }

            if (permisoUbicacionDenegado || state.errorUbicacion != null) {
                Text(
                    text = stringResource(R.string.minuta_ubicacion_error),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        if (state.isLoading) {
            androidx.compose.material3.CircularProgressIndicator(
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }

        Button(
            onClick = {
                viewModel.crearMinuta(
                    cliente = clienteNombre,
                    clienteId = clienteId.takeIf { it.isNotBlank() },
                    vendedor = vendedor,
                    fecha = fecha,
                    hora = hora,
                    detalles = detalles,
                    talachear = talachear,
                    semaforear = semaforear,
                    recolectarDesecho = recolectarDesecho,
                    recolectarRenovado = recolectarRenovado,
                    foto = fotoGaleria?.let(OrigenFoto::Galeria)
                        ?: fotoCamara?.let(OrigenFoto::Archivo),
                    ubicacion = state.ubicacion,
                )
            },
            enabled = !state.isLoading && clienteId.isNotBlank() && vendedor.isNotBlank() && fecha.isNotBlank() && hora.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.minuta_boton_crear))
        }

        TextButton(
            onClick = onVolver,
            modifier = Modifier.align(Alignment.End),
        ) {
            Text(text = stringResource(R.string.minuta_boton_volver))
        }
    }
}

@Composable
private fun FilaActividad(
    texto: String,
    marcada: Boolean,
    onMarcar: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = marcada,
                onValueChange = onMarcar,
                role = Role.Checkbox,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = marcada,
            onCheckedChange = null,
        )
        Text(text = texto)
    }
}

package com.sago.minutas.minutas.ui.detail

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.sago.minutas.R
import com.sago.minutas.core.ui.BadgeSinSincronizar
import com.sago.minutas.core.ui.mensajeError
import com.sago.minutas.core.ui.rememberCamaraLauncher
import com.sago.minutas.core.ui.rememberGaleriaLauncher
import com.sago.minutas.core.ui.theme.SagoInk
import com.sago.minutas.minutas.domain.OrigenFoto
import java.io.File

@Composable
fun MinutaDetailScreen(
    minutaId: String,
    onVolver: () -> Unit,
    viewModel: MinutaDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val contexto = LocalContext.current

    LaunchedEffect(minutaId) {
        if (minutaId.isNotBlank()) {
            viewModel.cargarMinuta(minutaId)
        }
    }

    // WP18: la foto se guarda comprimida en el dispositivo antes de intentar la subida.
    val lanzarCamara = rememberCamaraLauncher { archivo ->
        viewModel.adjuntarFoto(minutaId, OrigenFoto.Archivo(archivo))
    }
    val lanzarGaleria = rememberGaleriaLauncher { uri ->
        viewModel.adjuntarFoto(minutaId, OrigenFoto.Galeria(uri))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.minuta_detalle_titulo, minutaId),
            style = MaterialTheme.typography.headlineMedium,
            color = SagoInk,
        )

        state.error?.let { errorKey ->
            Text(
                text = stringResource(R.string.error_al_cargar_minutas, mensajeError(errorKey)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        if (state.isLoading || (state.minuta == null && state.isRefreshing)) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }

        state.minuta?.let { minuta ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.minuta_campo_cliente),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = minuta.cliente ?: stringResource(R.string.minuta_sin_cliente),
                    style = MaterialTheme.typography.titleMedium,
                    color = SagoInk,
                )

                Text(
                    text = stringResource(R.string.minuta_campo_vendedor),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = minuta.vendedor ?: stringResource(R.string.minuta_sin_cliente),
                    style = MaterialTheme.typography.bodyMedium,
                )

                Text(
                    text = stringResource(R.string.minuta_estatus),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = minuta.estatus,
                    style = MaterialTheme.typography.titleMedium,
                    color = SagoInk,
                )

                if (minuta.pendienteSync) {
                    BadgeSinSincronizar()
                }

                Text(
                    text = "${stringResource(R.string.minuta_fecha)}: ${minuta.fecha} ${minuta.hora}",
                    style = MaterialTheme.typography.bodyMedium,
                )

                // GPS capturado en el formulario (WP: ubicacion de la visita).
                minuta.ubicacion?.let { ubicacion ->
                    if (ubicacion.latitud != null && ubicacion.longitud != null) {
                        Text(
                            text = stringResource(R.string.minuta_ubicacion),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = ubicacion.texto?.takeIf { it.isNotBlank() }
                                ?: String.format(
                                    java.util.Locale.US,
                                    "%.5f, %.5f",
                                    ubicacion.latitud,
                                    ubicacion.longitud,
                                ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedButton(
                            onClick = {
                                val url = "geo:${ubicacion.latitud},${ubicacion.longitud}" +
                                    "?q=${ubicacion.latitud},${ubicacion.longitud}"
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                runCatching { contexto.startActivity(intent) }
                            },
                        ) {
                            Text(text = stringResource(R.string.minuta_ubicacion_abrir_mapa))
                        }
                    }
                }

                minuta.detalles.takeIf { it.isNotEmpty() }?.let { detalles ->
                    Text(
                        text = stringResource(R.string.minuta_campo_detalles),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = detalles,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                // Foto de la minuta: primero el archivo local (se ve sin red), luego la URL.
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.minuta_foto),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    val modeloFoto: Any? = minuta.fotoLocal?.let(::File) ?: minuta.fotoUrl
                    if (modeloFoto != null) {
                        AsyncImage(
                            model = modeloFoto,
                            contentDescription = stringResource(R.string.minuta_foto),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.minuta_foto_vacia),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = lanzarCamara,
                            enabled = !state.subiendoFoto,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(text = stringResource(R.string.minuta_capturar_foto))
                        }
                        OutlinedButton(
                            onClick = lanzarGaleria,
                            enabled = !state.subiendoFoto,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(text = stringResource(R.string.minuta_elegir_galeria))
                        }
                    }

                    if (state.subiendoFoto) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp))
                            Text(
                                text = stringResource(R.string.minuta_foto_subiendo),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    if (minuta.fotoPendiente) {
                        if (minuta.pendienteSync) {
                            Text(
                                text = stringResource(R.string.minuta_foto_espera_sync),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.minuta_foto_pendiente),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(
                                onClick = { viewModel.reintentarFoto(minutaId) },
                                enabled = !state.subiendoFoto,
                            ) {
                                Text(text = stringResource(R.string.minuta_reintentar_foto))
                            }
                        }
                    }

                    val errorFoto = state.fotoError
                        ?: minuta.errorSync?.takeIf { minuta.fotoPendiente }
                    errorFoto?.let { errorKey ->
                        Text(
                            text = stringResource(R.string.error_al_subir_foto, mensajeError(errorKey)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                // WP23: resumen generado por Gemini en el backend y persistido en Room.
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.minuta_resumen_ia),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    val resumen = minuta.resumenIA?.takeIf { it.isNotBlank() }
                    if (resumen != null) {
                        Text(
                            text = resumen,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        minuta.resumenIAAt?.takeIf { it.isNotBlank() }?.let { generadoEn ->
                            Text(
                                text = stringResource(R.string.minuta_resumen_generado, generadoEn),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.minuta_resumen_vacio),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (state.generandoResumen) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp))
                            Text(
                                text = stringResource(R.string.minuta_resumen_generando),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    val resumenDeshabilitado = state.generandoResumen || minuta.pendienteSync
                    if (resumen == null) {
                        Button(
                            onClick = { viewModel.generarResumen(minutaId) },
                            enabled = !resumenDeshabilitado,
                        ) {
                            Text(text = stringResource(R.string.minuta_resumen_generar))
                        }
                    } else {
                        OutlinedButton(
                            onClick = { viewModel.generarResumen(minutaId, forzar = true) },
                            enabled = !resumenDeshabilitado,
                        ) {
                            Text(text = stringResource(R.string.minuta_resumen_regenerar))
                        }
                    }

                    state.errorResumen?.let { errorKey ->
                        Text(
                            text = stringResource(
                                R.string.error_al_generar_resumen,
                                mensajeError(errorKey),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }

        if (!state.isLoading && !state.isRefreshing && state.minuta == null && state.error == null) {
            Text(
                text = stringResource(R.string.minuta_no_encontrada),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        TextButton(
            onClick = onVolver,
            modifier = Modifier.align(Alignment.End),
        ) {
            Text(text = stringResource(R.string.minuta_boton_volver))
        }
    }
}

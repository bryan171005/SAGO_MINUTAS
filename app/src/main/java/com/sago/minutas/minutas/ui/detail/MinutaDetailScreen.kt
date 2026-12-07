package com.sago.minutas.minutas.ui.detail

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.sago.minutas.R
import com.sago.minutas.core.ui.BadgeSinSincronizar
import com.sago.minutas.core.ui.SagoBadgeEstatus
import com.sago.minutas.core.ui.SagoCard
import com.sago.minutas.core.ui.SagoHeader
import com.sago.minutas.core.ui.SagoPrimaryButton
import com.sago.minutas.core.ui.SagoSecondaryButton
import com.sago.minutas.core.ui.SagoSectionTitle
import com.sago.minutas.core.ui.mensajeError
import com.sago.minutas.core.ui.rememberCamaraLauncher
import com.sago.minutas.core.ui.rememberGaleriaLauncher
import com.sago.minutas.core.ui.theme.SagoBackground
import com.sago.minutas.core.ui.theme.SagoDarkRed
import com.sago.minutas.core.ui.theme.SagoGray
import com.sago.minutas.core.ui.theme.SagoInk
import com.sago.minutas.core.ui.theme.SagoLightGray
import com.sago.minutas.core.ui.theme.SagoRed
import com.sago.minutas.minutas.domain.OrigenFoto
import java.io.File
import java.util.Locale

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SagoBackground),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SagoHeader(
                subtitulo = stringResource(R.string.minuta_detalle_titulo, minutaId),
                onVolver = onVolver,
                volverDescripcion = stringResource(R.string.minuta_boton_volver),
            )

            state.error?.let { errorKey ->
                Text(
                    text = stringResource(R.string.error_al_cargar_minutas, mensajeError(errorKey)),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (state.isLoading || (state.minuta == null && state.isRefreshing)) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    color = SagoRed,
                )
            }

            state.minuta?.let { minuta ->
                // ---- Datos generales -------------------------------------------------
                SagoCard {
                    SagoSectionTitle(texto = stringResource(R.string.minuta_campo_cliente))
                    Text(
                        text = minuta.cliente ?: stringResource(R.string.minuta_sin_cliente),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = SagoInk,
                    )

                    HorizontalDivider(color = SagoLightGray.copy(alpha = 0.35f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            SagoSectionTitle(texto = stringResource(R.string.minuta_campo_vendedor))
                            Text(
                                text = minuta.vendedor ?: stringResource(R.string.minuta_sin_cliente),
                                fontSize = 14.sp,
                                color = SagoInk,
                            )
                        }
                        SagoBadgeEstatus(estatus = minuta.estatus)
                    }

                    Text(
                        text = "${stringResource(R.string.minuta_fecha)}: " +
                            "${minuta.fecha} ${minuta.hora}",
                        fontSize = 13.sp,
                        color = SagoGray,
                    )

                    if (minuta.pendienteSync) {
                        BadgeSinSincronizar()
                    }

                    minuta.detalles.takeIf { it.isNotEmpty() }?.let { detalles ->
                        HorizontalDivider(color = SagoLightGray.copy(alpha = 0.35f))
                        SagoSectionTitle(texto = stringResource(R.string.minuta_campo_detalles))
                        Text(
                            text = detalles,
                            fontSize = 14.sp,
                            color = SagoInk,
                        )
                    }
                }

                // ---- GPS de la visita ------------------------------------------------
                minuta.ubicacion?.let { ubicacion ->
                    if (ubicacion.latitud != null && ubicacion.longitud != null) {
                        SagoCard {
                            SagoSectionTitle(texto = stringResource(R.string.minuta_ubicacion))
                            Text(
                                text = ubicacion.texto?.takeIf { it.isNotBlank() }
                                    ?: String.format(
                                        Locale.US,
                                        "%.5f, %.5f",
                                        ubicacion.latitud,
                                        ubicacion.longitud,
                                    ),
                                fontSize = 14.sp,
                                color = SagoInk,
                            )
                            SagoSecondaryButton(
                                texto = stringResource(R.string.minuta_ubicacion_abrir_mapa),
                                onClick = {
                                    val url = "geo:${ubicacion.latitud},${ubicacion.longitud}" +
                                        "?q=${ubicacion.latitud},${ubicacion.longitud}"
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                    runCatching { contexto.startActivity(intent) }
                                },
                            )
                        }
                    }
                }

                // ---- Evidencia fotográfica -------------------------------------------
                SagoCard {
                    SagoSectionTitle(texto = stringResource(R.string.minuta_foto))

                    val modeloFoto: Any? = minuta.fotoLocal?.let(::File) ?: minuta.fotoUrl
                    if (modeloFoto != null) {
                        AsyncImage(
                            model = modeloFoto,
                            contentDescription = stringResource(R.string.minuta_foto),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.minuta_foto_vacia),
                            fontSize = 14.sp,
                            color = SagoGray,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SagoPrimaryButton(
                            texto = stringResource(R.string.minuta_capturar_foto),
                            onClick = lanzarCamara,
                            enabled = !state.subiendoFoto,
                            modifier = Modifier.weight(1f),
                        )
                        SagoSecondaryButton(
                            texto = stringResource(R.string.minuta_elegir_galeria),
                            onClick = lanzarGaleria,
                            enabled = !state.subiendoFoto,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (state.subiendoFoto) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = SagoRed,
                                strokeWidth = 2.dp,
                            )
                            Text(
                                text = stringResource(R.string.minuta_foto_subiendo),
                                fontSize = 12.sp,
                                color = SagoGray,
                            )
                        }
                    }

                    if (minuta.fotoPendiente) {
                        if (minuta.pendienteSync) {
                            Text(
                                text = stringResource(R.string.minuta_foto_espera_sync),
                                fontSize = 12.sp,
                                color = SagoGray,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.minuta_foto_pendiente),
                                fontSize = 12.sp,
                                color = SagoGray,
                            )
                            TextButton(
                                onClick = { viewModel.reintentarFoto(minutaId) },
                                enabled = !state.subiendoFoto,
                            ) {
                                Text(
                                    text = stringResource(R.string.minuta_reintentar_foto),
                                    color = SagoDarkRed,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    val errorFoto = state.fotoError
                        ?: minuta.errorSync?.takeIf { minuta.fotoPendiente }
                    errorFoto?.let { errorKey ->
                        Text(
                            text = stringResource(R.string.error_al_subir_foto, mensajeError(errorKey)),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                // ---- Resumen IA (WP23) -----------------------------------------------
                SagoCard {
                    SagoSectionTitle(texto = stringResource(R.string.minuta_resumen_ia))

                    val resumen = minuta.resumenIA?.takeIf { it.isNotBlank() }
                    if (resumen != null) {
                        Text(
                            text = resumen,
                            fontSize = 14.sp,
                            color = SagoInk,
                        )
                        minuta.resumenIAAt?.takeIf { it.isNotBlank() }?.let { generadoEn ->
                            Text(
                                text = stringResource(R.string.minuta_resumen_generado, generadoEn),
                                fontSize = 11.sp,
                                color = SagoGray,
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.minuta_resumen_vacio),
                            fontSize = 14.sp,
                            color = SagoGray,
                        )
                    }

                    if (state.generandoResumen) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = SagoRed,
                                strokeWidth = 2.dp,
                            )
                            Text(
                                text = stringResource(R.string.minuta_resumen_generando),
                                fontSize = 12.sp,
                                color = SagoGray,
                            )
                        }
                    }

                    val resumenDeshabilitado = state.generandoResumen || minuta.pendienteSync
                    if (resumen == null) {
                        SagoPrimaryButton(
                            texto = stringResource(R.string.minuta_resumen_generar),
                            onClick = { viewModel.generarResumen(minutaId) },
                            enabled = !resumenDeshabilitado,
                        )
                    } else {
                        SagoSecondaryButton(
                            texto = stringResource(R.string.minuta_resumen_regenerar),
                            onClick = { viewModel.generarResumen(minutaId, forzar = true) },
                            enabled = !resumenDeshabilitado,
                        )
                    }

                    state.errorResumen?.let { errorKey ->
                        Text(
                            text = stringResource(
                                R.string.error_al_generar_resumen,
                                mensajeError(errorKey),
                            ),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            if (!state.isLoading && !state.isRefreshing && state.minuta == null && state.error == null) {
                Text(
                    text = stringResource(R.string.minuta_no_encontrada),
                    fontSize = 14.sp,
                    color = SagoGray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            TextButton(
                onClick = onVolver,
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(
                    text = stringResource(R.string.minuta_boton_volver),
                    color = SagoGray,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

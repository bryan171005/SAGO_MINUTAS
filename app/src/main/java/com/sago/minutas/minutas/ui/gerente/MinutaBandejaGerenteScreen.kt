package com.sago.minutas.minutas.ui.gerente

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sago.minutas.R
import com.sago.minutas.core.ui.SagoBadgeEstatus
import com.sago.minutas.core.ui.SagoCard
import com.sago.minutas.core.ui.SagoHeader
import com.sago.minutas.core.ui.SagoPrimaryButton
import com.sago.minutas.core.ui.mensajeError
import com.sago.minutas.core.ui.theme.SagoBackground
import com.sago.minutas.core.ui.theme.SagoGray
import com.sago.minutas.core.ui.theme.SagoInk
import com.sago.minutas.core.ui.theme.SagoLightGray
import com.sago.minutas.core.ui.theme.SagoRed

@Composable
fun MinutaBandejaGerenteScreen(
    onMinutaClick: (String) -> Unit,
    onNuevaMinuta: () -> Unit,
    onLogout: () -> Unit,
    viewModel: MinutaBandejaGerenteViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.cargarMinutasPendientes()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SagoBackground),
    ) {
        SagoHeader(
            subtitulo = stringResource(R.string.minuta_bandeja_gerente_titulo),
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp),
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            state.error?.let { errorKey ->
                Text(
                    text = stringResource(R.string.error_al_cargar_minutas, mensajeError(errorKey)),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            state.errorEstatus?.let { errorKey ->
                Text(
                    text = stringResource(R.string.error_al_cambiar_estatus, mensajeError(errorKey)),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (state.isLoading && state.items.isEmpty()) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    color = SagoRed,
                )
            }

            if (state.items.isEmpty() && !state.isLoading) {
                Text(
                    text = stringResource(R.string.minuta_bandeja_vacia),
                    fontSize = 14.sp,
                    color = SagoGray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.items, key = { it.id }) { minuta ->
                    SagoCard(
                        modifier = Modifier.clickable { onMinutaClick(minuta.id) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = minuta.cliente
                                    ?: stringResource(R.string.minuta_sin_cliente),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = SagoInk,
                                modifier = Modifier.weight(1f),
                            )
                            SagoBadgeEstatus(estatus = minuta.estatus)
                        }

                        Text(
                            text = "${stringResource(R.string.minuta_campo_vendedor)}: " +
                                (minuta.vendedor ?: "—"),
                            fontSize = 12.sp,
                            color = SagoGray,
                        )

                        Text(
                            text = "${stringResource(R.string.minuta_fecha)}: " +
                                "${minuta.fecha} ${minuta.hora}",
                            fontSize = 12.sp,
                            color = SagoGray,
                        )

                        if (minuta.estatus == "Pendiente") {
                            RowBotonesEstatus(
                                minutaId = minuta.id,
                                habilitado = state.cambiandoEstatusId == null && !state.isLoading,
                                onEstatusCambiado = { id, estatus ->
                                    viewModel.cambiarEstatusMinuta(id, estatus)
                                },
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = SagoLightGray.copy(alpha = 0.35f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onLogout) {
                Text(
                    text = stringResource(R.string.logout),
                    color = SagoGray,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            SagoPrimaryButton(
                texto = stringResource(R.string.minuta_nueva),
                onClick = onNuevaMinuta,
            )
        }
    }
}

@Composable
private fun RowBotonesEstatus(
    minutaId: String,
    habilitado: Boolean,
    onEstatusCambiado: (id: String, estatus: String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SagoPrimaryButton(
            texto = stringResource(R.string.minuta_autorizar),
            onClick = { onEstatusCambiado(minutaId, "Autorizado") },
            enabled = habilitado,
            modifier = Modifier.weight(1f),
        )

        Button(
            onClick = { onEstatusCambiado(minutaId, "Rechazado") },
            enabled = habilitado,
            modifier = Modifier
                .weight(1f)
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = SagoRed),
        ) {
            Text(
                text = stringResource(R.string.minuta_rechazar),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
    }
}

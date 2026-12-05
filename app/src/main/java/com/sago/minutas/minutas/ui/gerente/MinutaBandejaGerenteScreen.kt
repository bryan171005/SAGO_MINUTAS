package com.sago.minutas.minutas.ui.gerente

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sago.minutas.R
import com.sago.minutas.core.ui.mensajeError
import com.sago.minutas.core.ui.theme.SagoInk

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
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.minuta_bandeja_gerente_titulo),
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

        state.errorEstatus?.let { errorKey ->
            Text(
                text = stringResource(R.string.error_al_cambiar_estatus, mensajeError(errorKey)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        if (state.isLoading && state.items.isEmpty()) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }

        if (state.items.isEmpty() && !state.isLoading) {
            Text(
                text = stringResource(R.string.minuta_bandeja_vacia),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(state.items, key = { it.id }) { minuta ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onMinutaClick(minuta.id) },
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = minuta.cliente ?: stringResource(R.string.minuta_sin_cliente),
                            style = MaterialTheme.typography.titleMedium,
                            color = SagoInk,
                        )
                        Text(
                            text = "${stringResource(R.string.minuta_campo_vendedor)}: " +
                                (minuta.vendedor ?: "—"),
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(
                            text = "${stringResource(R.string.minuta_estatus)}: ${minuta.estatus}",
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(
                            text = "${stringResource(R.string.minuta_fecha)}: ${minuta.fecha} ${minuta.hora}",
                            style = MaterialTheme.typography.labelMedium,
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onLogout) {
                Text(text = stringResource(R.string.logout))
            }

            Button(onClick = onNuevaMinuta) {
                Text(text = stringResource(R.string.minuta_nueva))
            }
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
        Button(
            onClick = {
                onEstatusCambiado(minutaId, "Autorizado")
            },
            enabled = habilitado,
        ) {
            Text(text = stringResource(R.string.minuta_autorizar))
        }

        Button(
            onClick = {
                onEstatusCambiado(minutaId, "Rechazado")
            },
            enabled = habilitado,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFE21C24),
            ),
        ) {
            Text(text = stringResource(R.string.minuta_rechazar))
        }
    }
}

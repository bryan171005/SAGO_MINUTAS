package com.sago.minutas.minutas.ui.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.sago.minutas.R
import com.sago.minutas.core.ui.mensajeError
import com.sago.minutas.core.ui.BadgeSinSincronizar
import com.sago.minutas.auth.ui.SessionUiState
import com.sago.minutas.core.session.Rol
import com.sago.minutas.core.ui.theme.SagoInk
import java.io.File

@Composable
fun MinutaListScreen(
    onNuevaMinuta: () -> Unit,
    onMinutaClick: (String) -> Unit,
    onLogout: () -> Unit,
    sessionUiState: SessionUiState,
    viewModel: MinutaListViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val sesion = sessionUiState as? SessionUiState.Authenticated
    val nombreSesion = sesion?.nombre

    val rolTexto = when (sesion?.rol) {
        Rol.GERENTE -> stringResource(R.string.rol_gerente)
        Rol.OPERADOR -> stringResource(R.string.rol_operador)
        null -> stringResource(R.string.rol_desconocido)
    }

    // El operador solo ve su propio historial (FASE_3_PLAN §6.5); el gerente ve todo.
    val vendedorFiltro = if (sesion?.rol == Rol.OPERADOR) nombreSesion else null

    LaunchedEffect(vendedorFiltro) {
        viewModel.observar(vendedor = vendedorFiltro)
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.minuta_lista_titulo),
                style = MaterialTheme.typography.headlineMedium,
                color = SagoInk,
            )
            TextButton(
                onClick = { viewModel.refrescar() },
                enabled = !state.isRefreshing,
            ) {
                Text(text = stringResource(R.string.minuta_refrescar))
            }
        }

        Text(
            text = "${stringResource(R.string.minuta_lista_rol)}: $rolTexto",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        nombreSesion?.takeIf { it.isNotBlank() }?.let { nombre ->
            Text(
                text = nombre,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        state.errorRefresco?.let { errorKey ->
            Text(
                text = stringResource(R.string.error_al_cargar_minutas, mensajeError(errorKey)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        if (state.hayPendientes) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.minuta_hay_pendientes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { viewModel.reintentarPendientes() }) {
                    Text(text = stringResource(R.string.minuta_reintentar))
                }
            }
        }

        if (state.isRefreshing) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }

        if (state.cargada && state.items.isEmpty() && !state.isRefreshing) {
            Text(
                text = stringResource(
                    if (state.errorRefresco == "error_network") {
                        R.string.minuta_lista_vacia_sin_red
                    } else {
                        R.string.minuta_lista_vacia
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(state.items, key = { it.id }) { minuta ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onMinutaClick(minuta.id) },
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        // Miniatura: primero la foto local (se ve sin red), luego la URL (WP18).
                        val modeloFoto: Any? = minuta.fotoLocal?.let(::File) ?: minuta.fotoUrl
                        if (modeloFoto != null) {
                            AsyncImage(
                                model = modeloFoto,
                                contentDescription = stringResource(R.string.minuta_foto),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                        }
                        Column {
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
                            if (minuta.pendienteSync) {
                                BadgeSinSincronizar()
                            }
                            minuta.errorSync?.let { motivo ->
                                Text(
                                    text = stringResource(R.string.minuta_error_sync, motivo),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                            Text(
                                text = "${stringResource(R.string.minuta_fecha)}: ${minuta.fecha} ${minuta.hora}",
                                style = MaterialTheme.typography.labelMedium,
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

package com.sago.minutas.minutas.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.sago.minutas.R
import com.sago.minutas.auth.ui.SessionUiState
import com.sago.minutas.core.session.Rol
import com.sago.minutas.core.ui.BadgeSinSincronizar
import com.sago.minutas.core.ui.SagoBadgeEstatus
import com.sago.minutas.core.ui.SagoCard
import com.sago.minutas.core.ui.SagoHeader
import com.sago.minutas.core.ui.SagoPrimaryButton
import com.sago.minutas.core.ui.mensajeError
import com.sago.minutas.core.ui.theme.SagoBackground
import com.sago.minutas.core.ui.theme.SagoDarkRed
import com.sago.minutas.core.ui.theme.SagoGray
import com.sago.minutas.core.ui.theme.SagoInk
import com.sago.minutas.core.ui.theme.SagoLightGray
import com.sago.minutas.core.ui.theme.SagoOperatorCard
import com.sago.minutas.core.ui.theme.SagoRed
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
        modifier = Modifier
            .fillMaxSize()
            .background(SagoBackground),
    ) {
        SagoHeader(
            subtitulo = stringResource(R.string.minuta_lista_titulo),
            modifier = Modifier.padding(start = 20.dp, end = 10.dp, top = 10.dp),
            acciones = {
                TextButton(
                    onClick = { viewModel.refrescar() },
                    enabled = !state.isRefreshing,
                ) {
                    Text(
                        text = stringResource(R.string.minuta_refrescar),
                        color = SagoDarkRed,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Tarjeta de sesión, con el mismo estilo que la de operador del formulario.
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = SagoOperatorCard),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.minuta_lista_rol),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SagoGray,
                        )
                        Text(
                            text = rolTexto,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SagoInk,
                        )
                    }

                    nombreSesion?.takeIf { it.isNotBlank() }?.let { nombre ->
                        Text(
                            text = nombre,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SagoInk,
                        )
                    }
                }
            }

            state.errorRefresco?.let { errorKey ->
                Text(
                    text = stringResource(R.string.error_al_cargar_minutas, mensajeError(errorKey)),
                    fontSize = 13.sp,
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
                        fontSize = 13.sp,
                        color = SagoGray,
                    )
                    TextButton(onClick = { viewModel.reintentarPendientes() }) {
                        Text(
                            text = stringResource(R.string.minuta_reintentar),
                            color = SagoDarkRed,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (state.isRefreshing) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    color = SagoRed,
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
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.items, key = { it.id }) { minuta ->
                    SagoCard(
                        modifier = Modifier.clickable { onMinutaClick(minuta.id) },
                    ) {
                        Row(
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
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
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

                                if (minuta.pendienteSync) {
                                    BadgeSinSincronizar()
                                }

                                minuta.errorSync?.let { motivo ->
                                    Text(
                                        text = stringResource(R.string.minuta_error_sync, motivo),
                                        fontSize = 12.sp,
                                        color = SagoRed,
                                    )
                                }
                            }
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

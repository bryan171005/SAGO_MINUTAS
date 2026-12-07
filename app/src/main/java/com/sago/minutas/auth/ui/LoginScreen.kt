package com.sago.minutas.auth.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sago.minutas.R
import com.sago.minutas.auth.domain.Usuario
import com.sago.minutas.core.ui.SagoCard
import com.sago.minutas.core.ui.asString
import com.sago.minutas.core.ui.idioma.IDIOMA_ESPANOL
import com.sago.minutas.core.ui.idioma.IDIOMA_INGLES
import com.sago.minutas.core.ui.idioma.cambiarIdioma
import com.sago.minutas.core.ui.idioma.idiomaActual
import com.sago.minutas.core.ui.theme.SagoBackground
import com.sago.minutas.core.ui.theme.SagoDarkRed
import com.sago.minutas.core.ui.theme.SagoGray
import com.sago.minutas.core.ui.theme.SagoInk
import com.sago.minutas.core.ui.theme.SagoRed

@Composable
fun LoginScreen(
    onLoginSuccess: (Usuario) -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.usuario) {
        state.usuario?.let(onLoginSuccess)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SagoBackground),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(id = R.drawable.sagologo),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.size(96.dp),
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "SAGO",
                fontSize = 34.sp,
                fontWeight = FontWeight.Black,
                color = SagoInk,
                letterSpacing = 1.sp,
            )

            // Acento rojo bajo la marca, como en el encabezado del formulario.
            Box(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .width(44.dp)
                    .height(3.dp)
                    .background(SagoRed, RoundedCornerShape(2.dp)),
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = SagoGray,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(24.dp))

            SagoCard {
                Text(
                    text = stringResource(R.string.login_title),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = SagoInk,
                )

                Text(
                    text = stringResource(R.string.login_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SagoGray,
                )

                state.error?.let { error ->
                    Text(
                        text = error.asString(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                val actividad = LocalActivity.current

                Button(
                    onClick = { actividad?.let(viewModel::onGoogleClick) },
                    enabled = !state.isLoading && actividad != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SagoDarkRed,
                    ),
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.login_button),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.login_hint),
                    fontSize = 13.sp,
                    color = SagoGray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            SelectorIdioma(modifier = Modifier.padding(top = 20.dp))
        }
    }
}

@Composable
private fun SelectorIdioma(modifier: Modifier = Modifier) {
    val activo = idiomaActual()
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.idioma_selector),
            style = MaterialTheme.typography.bodyMedium,
            color = SagoGray,
        )
        FilterChip(
            selected = activo == IDIOMA_ESPANOL,
            onClick = { cambiarIdioma(IDIOMA_ESPANOL) },
            label = { Text("Español") },
        )
        FilterChip(
            selected = activo == IDIOMA_INGLES,
            onClick = { cambiarIdioma(IDIOMA_INGLES) },
            label = { Text("English") },
        )
    }
}

package com.sago.minutas.auth.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sago.minutas.R
import com.sago.minutas.auth.domain.Usuario
import com.sago.minutas.core.ui.asString
import com.sago.minutas.core.ui.idioma.IDIOMA_ESPANOL
import com.sago.minutas.core.ui.idioma.IDIOMA_INGLES
import com.sago.minutas.core.ui.idioma.cambiarIdioma
import com.sago.minutas.core.ui.idioma.idiomaActual
import com.sago.minutas.core.ui.theme.SagoDarkRed
import com.sago.minutas.core.ui.theme.SagoGray
import com.sago.minutas.core.ui.theme.SagoInk

@Composable
fun LoginScreen(
    onLoginSuccess: (Usuario) -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.usuario) {
        state.usuario?.let(onLoginSuccess)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(id = R.drawable.sagologo),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier.size(100.dp),
        )

        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.displayLarge,
            color = SagoInk,
        )

        Text(
            text = stringResource(R.string.app_tagline),
            style = MaterialTheme.typography.bodyMedium,
            color = SagoGray,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(40.dp))

        Text(
            text = stringResource(R.string.login_title),
            style = MaterialTheme.typography.headlineMedium,
            color = SagoInk,
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            text = stringResource(R.string.login_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = SagoGray,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
        )

        state.error?.let { error ->
            Text(
                text = error.asString(),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            )
        }

        val actividad = LocalActivity.current

        Button(
            onClick = { actividad?.let(viewModel::onGoogleClick) },
            enabled = !state.isLoading && actividad != null,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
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
                )
            }
        }

        Text(
            text = stringResource(R.string.login_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = SagoGray,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 24.dp),
        )

        SelectorIdioma(modifier = Modifier.padding(top = 24.dp))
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

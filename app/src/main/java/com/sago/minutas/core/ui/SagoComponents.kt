package com.sago.minutas.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sago.minutas.core.ui.theme.SagoAmber
import com.sago.minutas.core.ui.theme.SagoDarkRed
import com.sago.minutas.core.ui.theme.SagoGray
import com.sago.minutas.core.ui.theme.SagoGreen
import com.sago.minutas.core.ui.theme.SagoInk
import com.sago.minutas.core.ui.theme.SagoLightGray
import com.sago.minutas.core.ui.theme.SagoRed
import java.util.Locale

/**
 * Encabezado corporativo SAGO, idéntico al del formulario de minutas (rediseño 914ca):
 * "SAGO" en negro, un subtítulo que describe la pantalla y una línea divisoria suave.
 *
 * @param subtitulo texto bajo la marca (por ejemplo el título de la pantalla).
 * @param onVolver si se pasa, muestra la flecha de regreso a la izquierda.
 * @param acciones contenido opcional a la derecha (recargar, cerrar sesión, etc.).
 */
@Composable
fun SagoHeader(
    subtitulo: String,
    modifier: Modifier = Modifier,
    onVolver: (() -> Unit)? = null,
    volverDescripcion: String = "",
    acciones: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onVolver != null) {
                IconButton(onClick = onVolver) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = volverDescripcion,
                        tint = SagoInk,
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SAGO",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    color = SagoInk,
                )
                Text(
                    text = subtitulo,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = SagoGray,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                content = acciones,
            )
        }

        HorizontalDivider(
            modifier = Modifier.padding(top = 10.dp),
            color = SagoLightGray.copy(alpha = 0.35f),
            thickness = 1.dp,
        )
    }
}

/** Tarjeta blanca con borde suave sobre el fondo claro SAGO. */
@Composable
fun SagoCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, SagoLightGray.copy(alpha = 0.30f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

/** Título de sección en mayúsculas pequeñas, como en el formulario. */
@Composable
fun SagoSectionTitle(texto: String, modifier: Modifier = Modifier) {
    Text(
        text = texto,
        modifier = modifier,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = SagoGray,
        letterSpacing = 0.4.sp,
    )
}

/** Chip de estatus: ámbar para Pendiente, verde para Autorizado y rojo para Rechazado. */
@Composable
fun SagoBadgeEstatus(estatus: String, modifier: Modifier = Modifier) {
    val color = when (estatus.trim().lowercase(Locale.US)) {
        "autorizado" -> SagoGreen
        "rechazado" -> SagoRed
        else -> SagoAmber
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    ) {
        Text(
            text = estatus,
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Botón principal guinda SAGO (#8B141A), como el de «Guardar y Enviar Minuta». */
@Composable
fun SagoPrimaryButton(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cargando: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !cargando,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = SagoDarkRed),
    ) {
        if (cargando) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp),
            )
        } else {
            Text(
                text = texto,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
    }
}

/** Botón secundario con contorno guinda, para acciones no destructivas. */
@Composable
fun SagoSecondaryButton(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SagoDarkRed),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = SagoDarkRed),
    ) {
        Text(
            text = texto,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

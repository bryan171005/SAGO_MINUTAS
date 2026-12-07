package com.sago.minutas.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SagoLightColorScheme = lightColorScheme(
    primary = SagoRed,
    onPrimary = Color.White,
    secondary = SagoDarkRed,
    onSecondary = Color.White,
    background = SagoBackground,
    onBackground = SagoInk,
    surface = Color.White,
    onSurface = SagoInk,
    error = SagoDarkRed,
    onError = Color.White,
)

private val SagoDarkColorScheme = darkColorScheme(
    primary = SagoRed,
    onPrimary = Color.White,
    secondary = SagoDarkRed,
    onSecondary = Color.White,
    error = SagoDarkRed,
    onError = Color.White,
)

@Composable
fun SagoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) SagoDarkColorScheme else SagoLightColorScheme,
        typography = SagoTypography,
        content = content,
    )
}

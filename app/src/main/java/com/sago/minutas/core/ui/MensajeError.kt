package com.sago.minutas.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.sago.minutas.R

/**
 * Traduce la clave que exponen los ViewModels (`error_network`, el código HTTP, ...) a un texto
 * localizado. Las claves que no conocemos (por ejemplo `VALIDATION_ERROR`) se muestran tal cual para
 * no ocultar el motivo real que devuelve la API.
 */
@Composable
fun mensajeError(errorKey: String): String = when (errorKey) {
    "error_network" -> stringResource(R.string.error_network)
    "error_unknown" -> stringResource(R.string.error_unknown)
    "error_foto" -> stringResource(R.string.error_al_leer_foto)
    "error_minuta_local" -> stringResource(R.string.error_minuta_local)
    "error_resumen_local" -> stringResource(R.string.error_resumen_local)
    "AI_UNAVAILABLE" -> stringResource(R.string.error_ai_unavailable)
    "401", "UNAUTHORIZED" -> stringResource(R.string.error_unauthorized)
    "403", "FORBIDDEN" -> stringResource(R.string.error_forbidden)
    "409", "CONFLICT" -> stringResource(R.string.error_conflict)
    "404", "NOT_FOUND" -> stringResource(R.string.error_not_found)
    "500", "INTERNAL_ERROR" -> stringResource(R.string.error_internal)
    "413", "PAYLOAD_TOO_LARGE" -> stringResource(R.string.error_payload_too_large)
    else -> errorKey
}

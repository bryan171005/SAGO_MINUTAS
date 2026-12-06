package com.sago.minutas.core.ui.idioma

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

const val IDIOMA_ESPANOL = "es"
const val IDIOMA_INGLES = "en"

/** Normaliza una etiqueta de idioma a uno de los idiomas soportados; por defecto español. */
fun idiomaSoportado(etiqueta: String?): String =
    if (etiqueta?.lowercase()?.startsWith(IDIOMA_INGLES) == true) IDIOMA_INGLES else IDIOMA_ESPANOL

/**
 * Idioma que se está mostrando: el elegido en la app (AppCompat lo guarda y lo
 * restaura tras reiniciar) o, si no hay ninguno, el del sistema.
 */
fun idiomaActual(): String {
    val elegido = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    return idiomaSoportado(elegido.ifBlank { Locale.getDefault().toLanguageTag() })
}

/** Cambia el idioma y recrea las actividades abiertas, sin reiniciar la app. */
fun cambiarIdioma(etiqueta: String) {
    AppCompatDelegate.setApplicationLocales(
        LocaleListCompat.forLanguageTags(idiomaSoportado(etiqueta)),
    )
}

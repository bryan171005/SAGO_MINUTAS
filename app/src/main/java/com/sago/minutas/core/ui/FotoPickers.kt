package com.sago.minutas.core.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File

private const val CARPETA_TEMPORAL = "fotos"

/**
 * Lanza la camara del sistema (`ActivityResultContracts.TakePicture`) y entrega un archivo
 * temporal con la foto a resolucion completa. El URI se comparte con la app de camara a traves
 * del `FileProvider` declarado en el manifest; el archivo temporal se borra al guardarlo.
 */
@Composable
fun rememberCamaraLauncher(onFoto: (File) -> Unit): () -> Unit {
    val context = LocalContext.current
    val callback by rememberUpdatedState(onFoto)
    val temporal = remember { mutableStateOf<File?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val archivo = temporal.value
        temporal.value = null
        if (ok && archivo != null) {
            callback(archivo)
        } else {
            archivo?.delete()
        }
    }

    return remember(context, launcher) {
        {
            try {
                val carpeta = File(context.cacheDir, CARPETA_TEMPORAL).apply { mkdirs() }
                val archivo = File.createTempFile("foto_", ".jpg", carpeta)
                temporal.value = archivo
                launcher.launch(
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        archivo,
                    )
                )
            } catch (_: Exception) {
                // Sin app de camara o sin espacio: no hay nada que capturar.
            }
        }
    }
}

/** Selector de documentos del sistema filtrado a imagenes. */
@Composable
fun rememberGaleriaLauncher(onFoto: (Uri) -> Unit): () -> Unit {
    val callback by rememberUpdatedState(onFoto)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) callback(uri)
    }
    return remember(launcher) {
        { launcher.launch(arrayOf("image/*")) }
    }
}

package com.sago.minutas.minutas.domain

import android.net.Uri
import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.core.network.claveError
import com.sago.minutas.minutas.data.local.AlmacenFotos
import com.sago.minutas.minutas.data.local.parteFoto
import kotlinx.coroutines.flow.firstOrNull
import java.io.File
import javax.inject.Inject

/** De donde sale la foto que el usuario adjunta a una minuta. */
sealed interface OrigenFoto {
    data class Galeria(val uri: Uri) : OrigenFoto
    data class Archivo(val archivo: File) : OrigenFoto
}

/** Resultado de adjuntar una foto; distingue "guardada y pendiente" de "ya subida". */
sealed interface ResultadoFoto {
    /** La foto quedo en disco y en Room (`fotoPendiente = true`); el worker la subira. */
    data class Guardada(val ruta: String) : ResultadoFoto

    /** La minuta ya existia en el servidor y la foto se subio en el acto. */
    data class Subida(val ruta: String) : ResultadoFoto

    /** El archivo no se pudo leer o no es una imagen utilizable. */
    data object ErrorLectura : ResultadoFoto

    /** Se guardo en local, pero el servidor la rechazo o no habia red; se puede reintentar. */
    data class ErrorSubida(val clave: String?) : ResultadoFoto
}

/**
 * Adjunta la foto de evidencia (WP18):
 *
 * 1. Comprime y guarda la imagen en `filesDir/fotos/<id>.jpg`.
 * 2. La registra en Room (`fotoLocal` + `fotoPendiente`), asi que se ve aunque no haya red.
 * 3. Si la minuta ya esta en el servidor intenta subirla en el acto; si no, deja que el
 *    [Sincronizador] la suba cuando la creacion termine.
 */
class AdjuntarFotoUseCase @Inject constructor(
    private val almacen: AlmacenFotos,
    private val minutaRepository: MinutaRepository,
    private val sincronizador: Sincronizador,
) {

    suspend operator fun invoke(id: String, origen: OrigenFoto): ResultadoFoto {
        val ruta = when (origen) {
            is OrigenFoto.Galeria -> almacen.guardar(id, origen.uri)
            is OrigenFoto.Archivo -> almacen.guardar(id, origen.archivo)
        } ?: return ResultadoFoto.ErrorLectura

        minutaRepository.registrarFotoLocal(id, ruta)

        val minuta = minutaRepository.observarMinuta(id).firstOrNull()
        if (minuta == null || minuta.pendienteSync) {
            // Todavia no existe en la API: el worker sube primero la minuta y luego la foto.
            sincronizador.encolarSincronizacion()
            return ResultadoFoto.Guardada(ruta)
        }

        return when (val resultado = minutaRepository.subirFoto(id, parteFoto(File(ruta)))) {
            is ApiResult.Success -> ResultadoFoto.Subida(ruta)
            else -> {
                sincronizador.encolarSincronizacion()
                ResultadoFoto.ErrorSubida(resultado.claveError())
            }
        }
    }
}

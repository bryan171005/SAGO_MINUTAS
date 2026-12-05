package com.sago.minutas.minutas.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import javax.inject.Inject

/**
 * Guarda la foto de evidencia en el almacenamiento privado de la app (WP18).
 *
 * La imagen se reduce a [MAX_LADO] px de lado mayor y se reescribe como JPEG calidad
 * [CALIDAD_JPEG]; si aun asi pasa de 5 MB (el tope del backend) se baja la calidad. El nombre
 * del archivo es el id de la minuta, que es el mismo id que usa el servidor.
 */
interface AlmacenFotos {

    /** Lee [uri] (galeria) y deja la foto en `filesDir/fotos/<id>.jpg`. `null` si no se pudo. */
    suspend fun guardar(id: String, uri: Uri): String?

    /** Igual que [guardar] pero desde un archivo temporal (camara). */
    suspend fun guardar(id: String, origen: File): String?

    /** Archivo local de la foto de [id]. */
    fun archivo(id: String): File
}

class AlmacenFotosLocal @Inject constructor(
    @ApplicationContext private val context: Context,
) : AlmacenFotos {

    override suspend fun guardar(id: String, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val bytes = context.contentResolver.openInputStream(uri)
                ?.use { entrada -> leerConTope(entrada) }
                ?: return@withContext null
            val grados = gradosDeOrientacion { context.contentResolver.openInputStream(uri) }
            guardarBytes(id, bytes, grados)
        } catch (_: Exception) {
            // URI inaccesible, permiso revocado, formato no soportado o memoria insuficiente.
            null
        }
    }

    override suspend fun guardar(id: String, origen: File): String? = withContext(Dispatchers.IO) {
        try {
            if (!origen.isFile) return@withContext null
            val bytes = leerConTope(origen.inputStream()) ?: return@withContext null
            val grados = gradosDeOrientacion { origen.inputStream() }
            guardarBytes(id, bytes, grados)
        } catch (_: Exception) {
            null
        } finally {
            origen.delete()
        }
    }

    override fun archivo(id: String): File = File(File(context.filesDir, CARPETA_FOTOS), "$id.jpg")

    private fun guardarBytes(id: String, bytes: ByteArray, grados: Int): String? {
        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, limites)
        if (limites.outWidth <= 0 || limites.outHeight <= 0) return null

        val opciones = BitmapFactory.Options().apply {
            inSampleSize = factorDeMuestreo(limites.outWidth, limites.outHeight, MAX_LADO)
        }
        var bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opciones) ?: return null
        bitmap = escalar(bitmap, MAX_LADO)
        if (grados != 0) bitmap = rotar(bitmap, grados)

        val destino = archivo(id)
        destino.parentFile?.mkdirs()

        var calidad = CALIDAD_JPEG
        while (true) {
            val salida = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, calidad, salida)
            val datos = salida.toByteArray()
            if (datos.size <= MAX_BYTES || calidad <= CALIDAD_MINIMA) {
                destino.writeBytes(datos)
                return destino.absolutePath
            }
            calidad -= 10
        }
    }

    private fun escalar(bitmap: Bitmap, maxLado: Int): Bitmap {
        val (ancho, alto) = dimensionesEscaladas(bitmap.width, bitmap.height, maxLado)
        if (ancho == bitmap.width && alto == bitmap.height) return bitmap
        return bitmap.scale(ancho, alto)
    }

    private fun rotar(bitmap: Bitmap, grados: Int): Bitmap {
        val matriz = Matrix().apply { postRotate(grados.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matriz, true)
    }

    private fun gradosDeOrientacion(abrir: () -> InputStream?): Int = try {
        abrir()?.use { entrada ->
            when (
                ExifInterface(entrada).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            ) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0
    } catch (_: Exception) {
        0
    }

    /** Lee como maximo [MAX_BYTES_ORIGEN]; una imagen mayor se descarta en vez de agotar memoria. */
    private fun leerConTope(entrada: InputStream): ByteArray? {
        val salida = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val leidos = entrada.read(buffer)
            if (leidos < 0) break
            total += leidos
            if (total > MAX_BYTES_ORIGEN) return null
            salida.write(buffer, 0, leidos)
        }
        return salida.toByteArray()
    }

    companion object {
        const val CARPETA_FOTOS = "fotos"
        const val MAX_LADO = 1280
        const val CALIDAD_JPEG = 80
        private const val CALIDAD_MINIMA = 40
        const val MAX_BYTES = 5 * 1024 * 1024
        private const val MAX_BYTES_ORIGEN = 25 * 1024 * 1024
    }
}

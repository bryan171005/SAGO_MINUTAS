package com.sago.minutas.minutas.data.local

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File

/**
 * Parte multipart que espera `POST /minutas/{id}/foto`. El almacen local siempre deja la foto
 * como JPEG, asi que el MIME es concreto (el backend responde 415 con comodines).
 */
fun parteFoto(archivo: File): MultipartBody.Part = MultipartBody.Part.createFormData(
    name = "foto",
    filename = archivo.name,
    body = archivo.asRequestBody("image/jpeg".toMediaType()),
)

package com.sago.minutas.core.network

import retrofit2.Response
import java.io.IOException

suspend fun <T> safeApiCall(call: suspend () -> Response<T>): ApiResult<T> = try {
    val response = call()
    if (response.isSuccessful) {
        val body = response.body()
        if (body != null) {
            ApiResult.Success(body)
        } else {
            ApiResult.HttpError(
                status = response.code(),
                code = "EMPTY_RESPONSE",
                message = "Respuesta vacía del servidor",
            )
        }
    } else {
        val envelope = response.errorBody()?.string()?.let { ApiErrorDecoder.decode(it) }
        ApiResult.HttpError(
            status = response.code(),
            code = envelope?.error?.code ?: "HTTP_${response.code()}",
            message = envelope?.error?.message
                ?: response.message().ifBlank { "Error del servidor" },
        )
    }
} catch (_: IOException) {
    ApiResult.NetworkError
} catch (error: Exception) {
    ApiResult.UnknownError(error)
}

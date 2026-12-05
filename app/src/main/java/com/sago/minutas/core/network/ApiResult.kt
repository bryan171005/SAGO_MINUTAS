package com.sago.minutas.core.network

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>

    data class HttpError(
        val status: Int,
        val code: String,
        val message: String,
    ) : ApiResult<Nothing>

    data object NetworkError : ApiResult<Nothing>

    data class UnknownError(val throwable: Throwable) : ApiResult<Nothing>
}

/**
 * Clave que consume `mensajeError` en la UI (`error_network`, el codigo HTTP, ...).
 * Devuelve `null` cuando la operacion fue exitosa.
 */
fun ApiResult<*>.claveError(): String? = when (this) {
    is ApiResult.Success -> null
    ApiResult.NetworkError -> "error_network"
    is ApiResult.HttpError -> code
    is ApiResult.UnknownError -> "error_unknown"
}

suspend fun <T, R> ApiResult<T>.map(transform: suspend (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(data))
    is ApiResult.HttpError -> this
    ApiResult.NetworkError -> ApiResult.NetworkError
    is ApiResult.UnknownError -> this
}

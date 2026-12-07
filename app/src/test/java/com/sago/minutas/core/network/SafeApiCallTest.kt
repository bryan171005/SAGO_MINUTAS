package com.sago.minutas.core.network

import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class SafeApiCallTest {
    @Test
    fun `respuesta exitosa se mapea a Success`() = runTest {
        val result = safeApiCall { Response.success("ok") }

        assertTrue(result is ApiResult.Success)
        assertEquals("ok", (result as ApiResult.Success).data)
    }

    @Test
    fun `error de la API se mapea con codigo y mensaje reales`() = runTest {
        val body = """{"error":{"code":"UNAUTHORIZED","message":"Token invalido o expirado"}}"""
            .toResponseBody("application/json".toMediaType())

        val result = safeApiCall { Response.error<String>(401, body) }

        assertTrue(result is ApiResult.HttpError)
        val error = result as ApiResult.HttpError
        assertEquals(401, error.status)
        assertEquals("UNAUTHORIZED", error.code)
        assertEquals("Token invalido o expirado", error.message)
    }

    @Test
    fun `fallo de red se mapea a NetworkError`() = runTest {
        val result = safeApiCall<String> { throw IOException("sin red") }

        assertTrue(result is ApiResult.NetworkError)
    }

    @Test
    fun `error inesperado se mapea a UnknownError`() = runTest {
        val failure = IllegalStateException("boom")

        val result = safeApiCall<String> { throw failure }

        assertTrue(result is ApiResult.UnknownError)
        assertEquals(failure, (result as ApiResult.UnknownError).throwable)
    }
}

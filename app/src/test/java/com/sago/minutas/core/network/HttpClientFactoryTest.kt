package com.sago.minutas.core.network

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class HttpClientFactoryTest {
    private val authInterceptor = Interceptor { chain -> chain.proceed(chain.request()) }

    @Test
    fun `configura timeouts de 30 segundos`() {
        val client = HttpClientFactory.create(authInterceptor, isDebug = true)

        assertEquals(30_000, client.connectTimeoutMillis)
        assertEquals(30_000, client.readTimeoutMillis)
        assertEquals(30_000, client.writeTimeoutMillis)
    }

    @Test
    fun `en debug registra el cuerpo y deja el auth antes del logging`() {
        val client = HttpClientFactory.create(authInterceptor, isDebug = true)

        assertSame(authInterceptor, client.interceptors.first())
        assertEquals(HttpLoggingInterceptor.Level.BODY, client.loggingLevel())
    }

    @Test
    fun `en release no registra nada`() {
        val client = HttpClientFactory.create(authInterceptor, isDebug = false)

        assertEquals(HttpLoggingInterceptor.Level.NONE, client.loggingLevel())
    }

    private fun OkHttpClient.loggingLevel(): HttpLoggingInterceptor.Level =
        interceptors.filterIsInstance<HttpLoggingInterceptor>().single().level
}

package com.sago.minutas.core.network

import com.sago.minutas.core.session.Rol
import com.sago.minutas.core.session.Session
import com.sago.minutas.testing.FakeSessionManager
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class AuthInterceptorTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `agrega el token Bearer cuando hay sesion`() {
        val sessionManager = FakeSessionManager(
            Session(
                token = "token-123",
                uid = "uid-1",
                rol = Rol.OPERADOR,
                nombre = "Hugo",
                email = "qa@sagominutas.test",
            )
        )
        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(sessionManager))
            .build()

        server.enqueue(MockResponse().setResponseCode(200))
        client.newCall(Request.Builder().url(server.url("/auth/me")).build())
            .execute()
            .use { }

        assertEquals("Bearer token-123", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `no agrega Authorization cuando no hay sesion`() {
        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(FakeSessionManager()))
            .build()

        server.enqueue(MockResponse().setResponseCode(200))
        client.newCall(Request.Builder().url(server.url("/auth/google")).build())
            .execute()
            .use { }

        assertNull(server.takeRequest().getHeader("Authorization"))
    }
}

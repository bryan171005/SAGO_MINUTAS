package com.sago.minutas.auth.data

import com.sago.minutas.auth.data.remote.AuthApi
import com.sago.minutas.auth.data.remote.AuthResponseDto
import com.sago.minutas.auth.data.remote.LoginRequestDto
import com.sago.minutas.auth.data.remote.UsuarioDto
import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.core.session.Rol
import com.sago.minutas.core.session.Session
import com.sago.minutas.testing.FakeSessionManager
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class AuthRepositoryImplTest {
    @Test
    fun `login exitoso guarda la sesion con el token de Firebase`() = runTest {
        val sessionManager = FakeSessionManager()
        val repository = AuthRepositoryImpl(
            authApi = FakeAuthApi(loginResponse = successResponse()),
            sessionManager = sessionManager,
            tokenRefresher = FakeTokenRefresher("fresh"),
        )

        val result = repository.login("firebase-token")

        assertTrue(result is ApiResult.Success)
        val session = sessionManager.session.firstOrNull()
        assertEquals("firebase-token", session?.token)
        assertEquals(Rol.OPERADOR, session?.rol)
    }

    @Test
    fun `me reintenta una vez despues de renovar el token`() = runTest {
        val sessionManager = FakeSessionManager(
            Session(
                token = "expired",
                uid = "uid-1",
                rol = Rol.OPERADOR,
                nombre = "Hugo",
                email = "qa@sagominutas.test",
            )
        )
        val api = FakeAuthApi(
            meResponses = listOf(
                errorResponse(401, "UNAUTHORIZED", "Token invalido o expirado"),
                successResponse(),
            )
        )
        val refresher = FakeTokenRefresher("fresh-token")
        val repository = AuthRepositoryImpl(api, sessionManager, refresher)

        val result = repository.me()

        assertTrue(result is ApiResult.Success)
        assertEquals(2, api.meCalls)
        assertEquals(1, refresher.calls)
        assertEquals("fresh-token", sessionManager.session.firstOrNull()?.token)
    }

    @Test
    fun `me limpia la sesion si no puede renovar el token`() = runTest {
        val sessionManager = FakeSessionManager(
            Session(
                token = "expired",
                uid = "uid-1",
                rol = Rol.OPERADOR,
                nombre = "Hugo",
                email = "qa@sagominutas.test",
            )
        )
        val api = FakeAuthApi(
            meResponses = listOf(errorResponse(401, "UNAUTHORIZED", "Token invalido")),
        )
        val repository = AuthRepositoryImpl(api, sessionManager, FakeTokenRefresher(null))

        val result = repository.me()

        assertTrue(result is ApiResult.HttpError)
        assertEquals(null, sessionManager.session.firstOrNull())
    }

    private fun successResponse(): Response<AuthResponseDto> = Response.success(
        AuthResponseDto(
            usuario = UsuarioDto(
                uid = "uid-1",
                nombre = "Hugo Ponce",
                email = "qa@sagominutas.test",
                rol = "operador",
                activo = true,
                proveedor = "google",
                fechaAlta = "2026-11-19T02:45:55.896Z",
                ultimoAcceso = "2026-11-19T02:45:55.896Z",
            )
        )
    )

    private fun errorResponse(
        status: Int,
        code: String,
        message: String,
    ): Response<AuthResponseDto> {
        val body = """{"error":{"code":"$code","message":"$message"}}"""
            .toResponseBody("application/json".toMediaType())
        return Response.error(status, body)
    }
}

private class FakeAuthApi(
    private val loginResponse: Response<AuthResponseDto> = successStub(),
    private val meResponses: List<Response<AuthResponseDto>> = emptyList(),
) : AuthApi {
    var loginCalls = 0
    var meCalls = 0
    private val pendingMeResponses = meResponses.toMutableList()

    override suspend fun login(body: LoginRequestDto): Response<AuthResponseDto> {
        loginCalls++
        return loginResponse
    }

    override suspend fun me(): Response<AuthResponseDto> {
        meCalls++
        return pendingMeResponses.removeAt(0)
    }
}

private fun successStub(): Response<AuthResponseDto> = Response.success(
    AuthResponseDto(
        usuario = UsuarioDto(
            uid = "uid-1",
            nombre = "Hugo Ponce",
            email = "qa@sagominutas.test",
            rol = "operador",
            activo = true,
            proveedor = "google",
            fechaAlta = "2026-11-19T02:45:55.896Z",
            ultimoAcceso = "2026-11-19T02:45:55.896Z",
        )
    )
)

private class FakeTokenRefresher(
    private val token: String?,
) : TokenRefresher {
    var calls = 0

    override suspend fun refresh(): String? {
        calls++
        return token
    }
}

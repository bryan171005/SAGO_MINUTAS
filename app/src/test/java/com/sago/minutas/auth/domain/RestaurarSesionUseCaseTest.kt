package com.sago.minutas.auth.domain

import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.core.session.Rol
import com.sago.minutas.core.session.Session
import com.sago.minutas.testing.FakeAuthRepository
import com.sago.minutas.testing.FakeSessionManager
import com.sago.minutas.testing.testUsuario
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RestaurarSesionUseCaseTest {
    private val session = Session(
        token = "firebase-token",
        uid = "uid-1",
        rol = Rol.OPERADOR,
        nombre = "Hugo Ponce",
        email = "qa@sagominutas.test",
    )

    @Test
    fun `sesion valida se restaura y devuelve el usuario con su rol`() = runTest {
        val sessionManager = FakeSessionManager(session)
        val repository = FakeAuthRepository(meResult = ApiResult.Success(testUsuario()))

        val result = RestaurarSesionUseCase(sessionManager, repository)()

        assertNotNull(result)
        assertEquals(Rol.OPERADOR, result?.rol)
        assertNotNull(sessionManager.session.firstOrNull())
    }

    @Test
    fun `sin red conserva la sesion y deja trabajar offline con el rol cacheado`() = runTest {
        val sessionManager = FakeSessionManager(session)
        val repository = FakeAuthRepository(meResult = ApiResult.NetworkError)

        val result = RestaurarSesionUseCase(sessionManager, repository)()

        assertNotNull(result)
        assertEquals(Rol.OPERADOR, result?.rol)
        assertEquals("Hugo Ponce", result?.nombre)
        assertEquals("qa@sagominutas.test", result?.email)
        // La sesion NO se borra: la app sigue abierta y sincronizara al volver la red.
        assertNotNull(sessionManager.session.firstOrNull())
    }

    @Test
    fun `un 500 del backend tampoco expulsa al usuario`() = runTest {
        val sessionManager = FakeSessionManager(session)
        val repository = FakeAuthRepository(
            meResult = ApiResult.HttpError(503, "SERVICE_UNAVAILABLE", "Render reiniciando"),
        )

        val result = RestaurarSesionUseCase(sessionManager, repository)()

        assertNotNull(result)
        assertEquals(Rol.OPERADOR, result?.rol)
        assertNotNull(sessionManager.session.firstOrNull())
    }

    @Test
    fun `unauthorized elimina la sesion y devuelve null`() = runTest {
        val sessionManager = FakeSessionManager(session)
        val repository = FakeAuthRepository(
            meResult = ApiResult.HttpError(401, "UNAUTHORIZED", "Token invalido"),
        )

        val result = RestaurarSesionUseCase(sessionManager, repository)()

        assertNull(result)
        assertNull(sessionManager.session.firstOrNull())
    }

    @Test
    fun `un 403 de usuario inactivo no borra la sesion ni entra`() = runTest {
        val sessionManager = FakeSessionManager(session)
        val repository = FakeAuthRepository(
            meResult = ApiResult.HttpError(403, "FORBIDDEN", "Usuario inactivo"),
        )

        val result = RestaurarSesionUseCase(sessionManager, repository)()

        assertNull(result)
        assertNotNull(sessionManager.session.firstOrNull())
    }
}

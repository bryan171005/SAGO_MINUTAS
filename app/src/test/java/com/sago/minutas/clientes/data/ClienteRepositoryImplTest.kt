package com.sago.minutas.clientes.data

import com.sago.minutas.clientes.data.local.ClienteCache
import com.sago.minutas.clientes.data.remote.ClienteApi
import com.sago.minutas.clientes.data.remote.ClienteEnvelope
import com.sago.minutas.clientes.data.remote.ListaClientesDto
import com.sago.minutas.clientes.data.remote.dto.ClienteDto
import com.sago.minutas.clientes.data.remote.dto.NuevoClienteDto
import com.sago.minutas.core.network.ApiResult
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

/**
 * El catalogo debe poder leerse sin red: el formulario exige un cliente y, sin esta cache,
 * crear una minuta offline era imposible (hueco documentado de la Fase 4).
 */
class ClienteRepositoryImplTest {

    private val cliente = ClienteDto(
        id = "cli-1",
        nombre = "Acme",
        direccion = "Calle 1",
        contacto = "Juan",
        telefono = "555",
        activo = true,
        nombreEmpresa = "Acme SA",
        ciudad = "Torreon",
        contactoPrincipal = "Juan",
        unidadesTotales = 10,
        fechaRegistro = "2026-11-01",
        createdAt = "2026-11-01T00:00:00.000Z",
        updatedAt = "2026-11-01T00:00:00.000Z",
    )

    @Test
    fun `una respuesta correcta se devuelve y se guarda en cache`() = runTest {
        val cache = FakeClienteCache()
        val repo = ClienteRepositoryImpl(
            clienteApi = FakeClienteApi { Response.success(ListaClientesDto(listOf(cliente))) },
            cache = cache,
        )

        val result = repo.listar()

        assertTrue(result is ApiResult.Success)
        assertEquals(1, (result as ApiResult.Success).data.items.size)
        assertEquals("Acme", result.data.items.first().nombre)
        assertEquals(listOf(cliente), cache.guardados)
    }

    @Test
    fun `sin red devuelve la copia guardada en vez de fallar`() = runTest {
        val cache = FakeClienteCache(guardados = listOf(cliente))
        val repo = ClienteRepositoryImpl(
            clienteApi = FakeClienteApi { throw IOException("sin red") },
            cache = cache,
        )

        val result = repo.listar()

        assertTrue(result is ApiResult.Success)
        assertEquals("cli-1", (result as ApiResult.Success).data.items.first().id)
    }

    @Test
    fun `sin red y sin cache se conserva el error de red`() = runTest {
        val repo = ClienteRepositoryImpl(
            clienteApi = FakeClienteApi { throw IOException("sin red") },
            cache = FakeClienteCache(),
        )

        val result = repo.listar()

        assertTrue(result is ApiResult.NetworkError)
    }

    @Test
    fun `un error del servidor no se tapa con la cache`() = runTest {
        val cache = FakeClienteCache(guardados = listOf(cliente))
        val repo = ClienteRepositoryImpl(
            clienteApi = FakeClienteApi {
                Response.error(
                    403,
                    """{"error":{"code":"FORBIDDEN","message":"Rol insuficiente"}}"""
                        .toResponseBody("application/json".toMediaType()),
                )
            },
            cache = cache,
        )

        val result = repo.listar()

        assertTrue(result is ApiResult.HttpError)
        assertEquals(403, (result as ApiResult.HttpError).status)
    }

    private class FakeClienteApi(
        private val respuesta: () -> Response<ListaClientesDto>,
    ) : ClienteApi {
        override suspend fun listar(): Response<ListaClientesDto> = respuesta()

        override suspend fun crear(body: NuevoClienteDto): Response<ClienteEnvelope> =
            error("crear no se usa en este test")
    }

    private class FakeClienteCache(
        var guardados: List<ClienteDto> = emptyList(),
    ) : ClienteCache {
        override suspend fun leer(): List<ClienteDto> = guardados

        override suspend fun guardar(clientes: List<ClienteDto>) {
            guardados = clientes
        }
    }
}

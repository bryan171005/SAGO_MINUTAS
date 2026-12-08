package com.sago.minutas.clientes.data

import com.sago.minutas.clientes.data.local.ClienteCache
import com.sago.minutas.clientes.data.remote.ClienteApi
import com.sago.minutas.clientes.data.remote.dto.ClienteDto
import com.sago.minutas.clientes.domain.Cliente
import com.sago.minutas.clientes.domain.ClienteRepository
import com.sago.minutas.clientes.domain.ListaClientes
import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.core.network.safeApiCall
import javax.inject.Inject

/**
 * Catalogo de clientes con cache local: cada respuesta correcta se guarda y, si no hay red, se
 * devuelve la ultima copia para que el formulario siga funcionando offline.
 */
class ClienteRepositoryImpl @Inject constructor(
    private val clienteApi: ClienteApi,
    private val cache: ClienteCache,
) : ClienteRepository {

    override suspend fun listar(): ApiResult<ListaClientes> {
        return when (val result = safeApiCall { clienteApi.listar() }) {
            is ApiResult.Success -> {
                cache.guardar(result.data.clientes)
                ApiResult.Success(ListaClientes(items = result.data.clientes.map { it.toDomain() }))
            }
            is ApiResult.HttpError -> result
            ApiResult.NetworkError -> desdeCache(error = null)
            is ApiResult.UnknownError -> desdeCache(error = result.throwable)
        }
    }

    /** Sin red: la copia guardada permite abrir el formulario y crear la minuta offline. */
    private suspend fun desdeCache(error: Throwable?): ApiResult<ListaClientes> {
        val guardados = cache.leer()
        if (guardados.isNotEmpty()) {
            return ApiResult.Success(ListaClientes(items = guardados.map { it.toDomain() }))
        }
        return if (error == null) ApiResult.NetworkError else ApiResult.UnknownError(error)
    }
}

private fun ClienteDto.toDomain(): Cliente = Cliente(
    id = id,
    nombre = nombre,
    direccion = direccion,
    contacto = contacto,
    telefono = telefono,
    activo = activo,
    nombreEmpresa = nombreEmpresa,
    ciudad = ciudad,
    contactoPrincipal = contactoPrincipal,
    unidadesTotales = unidadesTotales,
    fechaRegistro = fechaRegistro,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

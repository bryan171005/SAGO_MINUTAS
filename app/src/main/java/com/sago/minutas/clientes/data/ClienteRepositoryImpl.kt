package com.sago.minutas.clientes.data

import com.sago.minutas.clientes.data.remote.ClienteApi
import com.sago.minutas.clientes.data.remote.ListaClientesDto
import com.sago.minutas.clientes.data.remote.dto.ClienteDto
import com.sago.minutas.clientes.domain.Cliente
import com.sago.minutas.clientes.domain.ClienteRepository
import com.sago.minutas.clientes.domain.ListaClientes
import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.core.network.map
import com.sago.minutas.core.network.safeApiCall
import javax.inject.Inject

class ClienteRepositoryImpl @Inject constructor(
    private val clienteApi: ClienteApi,
) : ClienteRepository {

    override suspend fun listar(): ApiResult<ListaClientes> = safeApiCall {
        clienteApi.listar()
    }.map { response ->
        ListaClientes(
            items = response.clientes.map { it.toDomain() },
        )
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

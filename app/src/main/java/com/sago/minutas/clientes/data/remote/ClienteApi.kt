package com.sago.minutas.clientes.data.remote

import com.sago.minutas.clientes.data.remote.dto.ClienteDto
import com.sago.minutas.clientes.data.remote.dto.NuevoClienteDto
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface ClienteApi {

    @GET("clientes")
    suspend fun listar(): Response<ListaClientesDto>

    @POST("clientes")
    suspend fun crear(@Body body: NuevoClienteDto): Response<ClienteEnvelope>
}

@Serializable
data class ListaClientesDto(
    val clientes: List<ClienteDto> = emptyList(),
)

@Serializable
data class ClienteEnvelope(
    val cliente: ClienteDto,
)

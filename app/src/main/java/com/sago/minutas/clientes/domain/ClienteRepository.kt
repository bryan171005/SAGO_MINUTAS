package com.sago.minutas.clientes.domain

import com.sago.minutas.core.network.ApiResult

interface ClienteRepository {

    suspend fun listar(): ApiResult<ListaClientes>
}

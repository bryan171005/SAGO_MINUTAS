package com.sago.minutas.clientes.domain

import com.sago.minutas.core.network.ApiResult
import javax.inject.Inject

class ListarClientesUseCase @Inject constructor(
    private val clienteRepository: ClienteRepository,
) {

    suspend operator fun invoke(): ApiResult<ListaClientes> = clienteRepository.listar()
}

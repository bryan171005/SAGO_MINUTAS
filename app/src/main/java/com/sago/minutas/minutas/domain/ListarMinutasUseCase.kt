package com.sago.minutas.minutas.domain

import com.sago.minutas.core.network.ApiResult
import javax.inject.Inject

class ListarMinutasUseCase @Inject constructor(
    private val minutaRepository: MinutaRepository,
) {

    suspend operator fun invoke(
        page: Int = 1,
        limit: Int = 20,
        estatus: String? = null,
        cliente: String? = null,
        vendedor: String? = null,
    ): ApiResult<ListaMinutas> = minutaRepository.listar(
        page = page,
        limit = limit,
        estatus = estatus,
        cliente = cliente,
        vendedor = vendedor,
    )
}

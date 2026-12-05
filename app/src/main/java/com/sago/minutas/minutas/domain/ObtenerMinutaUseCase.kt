package com.sago.minutas.minutas.domain

import com.sago.minutas.core.network.ApiResult
import javax.inject.Inject

class ObtenerMinutaUseCase @Inject constructor(
    private val minutaRepository: MinutaRepository,
) {

    suspend operator fun invoke(id: String): ApiResult<Minuta> = minutaRepository.obtener(id)
}

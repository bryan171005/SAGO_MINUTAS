package com.sago.minutas.minutas.domain

import com.sago.minutas.core.network.ApiResult
import javax.inject.Inject

class CambiarEstatusMinutaUseCase @Inject constructor(
    private val minutaRepository: MinutaRepository,
) {

    suspend operator fun invoke(id: String, estatus: String): ApiResult<Minuta> =
        minutaRepository.cambiarEstatus(id, estatus)
}

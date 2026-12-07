package com.sago.minutas.minutas.domain

import com.sago.minutas.core.network.ApiResult
import javax.inject.Inject

/** Refresca una sola minuta desde la API y actualiza su fila local. */
class RefrescarMinutaUseCase @Inject constructor(
    private val minutaRepository: MinutaRepository,
) {

    suspend operator fun invoke(id: String): ApiResult<Unit> =
        minutaRepository.refrescarMinuta(id)
}

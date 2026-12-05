package com.sago.minutas.minutas.domain

import com.sago.minutas.core.network.ApiResult
import javax.inject.Inject

/** Pide a la API la pagina vigente y la mezcla con Room sin pisar las filas pendientes. */
class RefrescarMinutasUseCase @Inject constructor(
    private val minutaRepository: MinutaRepository,
) {

    suspend operator fun invoke(filtro: FiltroMinutas): ApiResult<Unit> =
        minutaRepository.refrescar(filtro)
}

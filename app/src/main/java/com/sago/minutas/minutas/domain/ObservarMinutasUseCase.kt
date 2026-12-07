package com.sago.minutas.minutas.domain

import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Observa la lista local de minutas; Room avisa a la UI cuando algo cambia. */
class ObservarMinutasUseCase @Inject constructor(
    private val minutaRepository: MinutaRepository,
) {

    operator fun invoke(filtro: FiltroMinutas): Flow<List<Minuta>> =
        minutaRepository.observarMinutas(filtro)
}

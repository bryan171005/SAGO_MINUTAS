package com.sago.minutas.minutas.domain

import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Observa una minuta concreta desde Room (incluye los cambios que llegan del refresco). */
class ObservarMinutaUseCase @Inject constructor(
    private val minutaRepository: MinutaRepository,
) {

    operator fun invoke(id: String): Flow<Minuta?> = minutaRepository.observarMinuta(id)
}

package com.sago.minutas.minutas.domain

import javax.inject.Inject

/** Crea la minuta en Room (`pendienteSync = true`) sin esperar al servidor. */
class CrearMinutaUseCase @Inject constructor(
    private val minutaRepository: MinutaRepository,
) {

    suspend operator fun invoke(nuevaMinuta: NuevaMinuta): Minuta =
        minutaRepository.crearLocal(nuevaMinuta)
}

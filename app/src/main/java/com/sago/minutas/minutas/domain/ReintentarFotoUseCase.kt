package com.sago.minutas.minutas.domain

import javax.inject.Inject

/** Reintento manual de la foto de una minuta ya sincronizada (boton "Reintentar subida"). */
class ReintentarFotoUseCase @Inject constructor(
    private val minutaRepository: MinutaRepository,
) {

    suspend operator fun invoke(id: String) = minutaRepository.reintentarFoto(id)
}

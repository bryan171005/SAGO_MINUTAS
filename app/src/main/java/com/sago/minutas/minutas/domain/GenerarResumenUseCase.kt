package com.sago.minutas.minutas.domain

import com.sago.minutas.core.network.ApiResult
import javax.inject.Inject

/**
 * WP23: pide al backend el resumen IA de una minuta (Gemini) y deja la fila de Room al dia.
 *
 * El servidor cachea el texto: con `forzar = false` reutiliza el resumen ya guardado y solo lo
 * regenera cuando el usuario lo pide de forma explicita.
 */
class GenerarResumenUseCase @Inject constructor(
    private val minutaRepository: MinutaRepository,
) {

    suspend operator fun invoke(id: String, forzar: Boolean = false): ApiResult<Minuta> =
        minutaRepository.generarResumen(id = id, forzar = forzar)
}

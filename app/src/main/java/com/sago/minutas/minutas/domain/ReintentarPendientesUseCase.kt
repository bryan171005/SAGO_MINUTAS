package com.sago.minutas.minutas.domain

import javax.inject.Inject

/**
 * Reintento manual de las minutas locales pendientes. En WP16 el sincronizador es
 * un no-op; WP17 lo conecta a WorkManager.
 */
class ReintentarPendientesUseCase @Inject constructor(
    private val minutaRepository: MinutaRepository,
) {

    suspend operator fun invoke() = minutaRepository.reintentarPendientes()
}

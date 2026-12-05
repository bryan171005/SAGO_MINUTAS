package com.sago.minutas.auth.domain

import com.sago.minutas.core.session.Session
import com.sago.minutas.core.session.SessionManager
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObservarSesionUseCase @Inject constructor(
    private val sessionManager: SessionManager,
) {
    operator fun invoke(): Flow<Session?> = sessionManager.session
}

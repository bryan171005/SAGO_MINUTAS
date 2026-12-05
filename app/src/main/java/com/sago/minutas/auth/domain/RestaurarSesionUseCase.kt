package com.sago.minutas.auth.domain

import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.core.session.SessionManager
import kotlinx.coroutines.flow.firstOrNull
import javax.inject.Inject

class RestaurarSesionUseCase @Inject constructor(
    private val sessionManager: SessionManager,
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(): Usuario? {
        val sesionActual = sessionManager.session.firstOrNull()
        if (sesionActual == null) return null

        val result = authRepository.me()
        return when (result) {
            is ApiResult.Success -> result.data
            is ApiResult.HttpError -> {
                if (result.status == 401) {
                    sessionManager.clear()
                }
                null
            }
            ApiResult.NetworkError,
            is ApiResult.UnknownError,
            -> null
        }
    }
}

package com.sago.minutas.auth.domain

import com.sago.minutas.core.network.ApiResult

interface AuthRepository {
    suspend fun login(firebaseIdToken: String): ApiResult<Usuario>

    suspend fun me(): ApiResult<Usuario>

    suspend fun logout()
}

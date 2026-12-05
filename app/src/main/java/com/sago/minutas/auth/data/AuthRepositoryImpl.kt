package com.sago.minutas.auth.data

import com.sago.minutas.auth.data.remote.AuthApi
import com.sago.minutas.auth.data.remote.LoginRequestDto
import com.sago.minutas.auth.data.remote.toDomain
import com.sago.minutas.auth.domain.AuthRepository
import com.sago.minutas.auth.domain.Usuario
import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.core.network.map
import com.sago.minutas.core.network.safeApiCall
import com.sago.minutas.core.session.Session
import com.sago.minutas.core.session.SessionManager
import javax.inject.Inject

class AuthRepositoryImpl @Inject constructor(
    private val authApi: AuthApi,
    private val sessionManager: SessionManager,
    private val tokenRefresher: TokenRefresher,
) : AuthRepository {
    override suspend fun login(firebaseIdToken: String): ApiResult<Usuario> =
        safeApiCall { authApi.login(LoginRequestDto(firebaseIdToken)) }
            .map { response ->
                val usuario = response.usuario.toDomain()
                sessionManager.save(
                    Session(
                        token = firebaseIdToken,
                        uid = usuario.uid,
                        rol = usuario.rol,
                        nombre = usuario.nombre,
                        email = usuario.email,
                    )
                )
                usuario
            }

    override suspend fun me(): ApiResult<Usuario> {
        var result = safeApiCall { authApi.me() }

        if (result is ApiResult.HttpError && result.status == 401) {
            val refreshedToken = tokenRefresher.refresh()
            if (refreshedToken != null) {
                sessionManager.updateToken(refreshedToken)
                result = safeApiCall { authApi.me() }
            } else {
                sessionManager.clear()
            }
        }

        return result.map { response ->
            val usuario = response.usuario.toDomain()
            sessionManager.updateProfile(
                uid = usuario.uid,
                rol = usuario.rol,
                nombre = usuario.nombre,
                email = usuario.email,
            )
            usuario
        }
    }

    override suspend fun logout() {
        sessionManager.clear()
    }
}

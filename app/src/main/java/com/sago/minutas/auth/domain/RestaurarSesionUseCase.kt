package com.sago.minutas.auth.domain

import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.core.session.Session
import com.sago.minutas.core.session.SessionManager
import kotlinx.coroutines.flow.firstOrNull
import javax.inject.Inject

/**
 * Restaura la sesion guardada en DataStore.
 *
 * Sin red (o con el backend caido) la app **no** debe mandar al login: el operador trabaja
 * offline y la sesion cacheada sigue siendo valida hasta que la API responda `401`. Solo en
 * ese caso se borra la sesion.
 */
class RestaurarSesionUseCase @Inject constructor(
    private val sessionManager: SessionManager,
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(): Usuario? {
        val sesionActual = sessionManager.session.firstOrNull() ?: return null

        return when (val result = authRepository.me()) {
            is ApiResult.Success -> result.data
            is ApiResult.HttpError -> {
                if (result.status == 401) {
                    sessionManager.clear()
                    null
                } else if (result.status >= 500) {
                    // Render reiniciando: se conserva la sesion para no expulsar al usuario.
                    sesionActual.toUsuarioOffline()
                } else {
                    null
                }
            }
            ApiResult.NetworkError,
            is ApiResult.UnknownError,
            -> sesionActual.toUsuarioOffline()
        }
    }
}

/** Perfil minimo reconstruido desde DataStore; alcanza para navegar por rol sin red. */
internal fun Session.toUsuarioOffline(): Usuario = Usuario(
    uid = uid,
    nombre = nombre,
    email = email,
    rol = rol,
    activo = true,
    proveedor = "offline",
    fechaAlta = "",
    ultimoAcceso = "",
)

package com.sago.minutas.testing

import com.sago.minutas.core.session.Rol
import com.sago.minutas.core.session.Session
import com.sago.minutas.core.session.SessionManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSessionManager(initial: Session? = null) : SessionManager {
    private val mutableSession = MutableStateFlow(initial)

    override val session: Flow<Session?> = mutableSession

    override suspend fun save(session: Session) {
        mutableSession.value = session
    }

    override suspend fun updateToken(token: String) {
        mutableSession.value = mutableSession.value?.copy(token = token)
    }

    override suspend fun updateProfile(uid: String, rol: Rol, nombre: String, email: String) {
        mutableSession.value = mutableSession.value?.copy(
            uid = uid,
            rol = rol,
            nombre = nombre,
            email = email,
        )
    }

    override suspend fun clear() {
        mutableSession.value = null
    }
}

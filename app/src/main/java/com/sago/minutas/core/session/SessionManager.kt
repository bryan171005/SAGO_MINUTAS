package com.sago.minutas.core.session

import kotlinx.coroutines.flow.Flow

interface SessionManager {
    val session: Flow<Session?>

    suspend fun save(session: Session)

    suspend fun updateToken(token: String)

    suspend fun updateProfile(uid: String, rol: Rol, nombre: String, email: String)

    suspend fun clear()
}

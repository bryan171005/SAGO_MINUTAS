package com.sago.minutas.core.network

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit

object HttpClientFactory {
    const val TIMEOUT_SECONDS = 30L

    /**
     * Construye el cliente unico de la app.
     *
     * El interceptor de logging se agrega despues de [authInterceptor] para que el header
     * `Authorization` ya este presente cuando se registre la peticion, pero se redacta para no
     * escribir el token en logcat. El cuerpo de `POST /auth/google` si contiene el `idToken` de
     * Google, asi que la evidencia runtime debe filtrarse y nunca commitearse logcat crudo.
     */
    fun create(authInterceptor: Interceptor, isDebug: Boolean): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(
                HttpLoggingInterceptor().apply {
                    redactHeader("Authorization")
                    level = if (isDebug) {
                        HttpLoggingInterceptor.Level.BODY
                    } else {
                        HttpLoggingInterceptor.Level.NONE
                    }
                },
            )
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
}

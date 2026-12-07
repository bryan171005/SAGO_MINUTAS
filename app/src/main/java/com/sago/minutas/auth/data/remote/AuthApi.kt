package com.sago.minutas.auth.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface AuthApi {
    @POST("auth/google")
    suspend fun login(@Body body: LoginRequestDto): Response<AuthResponseDto>

    @GET("auth/me")
    suspend fun me(): Response<AuthResponseDto>
}

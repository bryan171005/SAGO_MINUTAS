package com.sago.minutas.core.di

import com.sago.minutas.BuildConfig
import com.sago.minutas.auth.data.remote.AuthApi
import com.sago.minutas.core.network.ApiClient
import com.sago.minutas.clientes.data.remote.ClienteApi
import com.sago.minutas.minutas.data.remote.MinutaApi
import com.sago.minutas.core.network.AuthInterceptor
import com.sago.minutas.core.network.HttpClientFactory
import com.sago.minutas.core.session.SessionManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Provides
    @Singleton
    fun provideAuthInterceptor(sessionManager: SessionManager): AuthInterceptor =
        AuthInterceptor(sessionManager)

    @Provides
    @Singleton
    fun provideOkHttpClient(authInterceptor: AuthInterceptor): OkHttpClient =
        HttpClientFactory.create(
            authInterceptor = authInterceptor,
            isDebug = BuildConfig.DEBUG,
        )

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient, json: Json): Retrofit =
        ApiClient.create(BuildConfig.API_BASE_URL, okHttpClient, json)

    @Provides
    @Singleton
    fun provideAuthApi(retrofit: Retrofit): AuthApi = retrofit.create(AuthApi::class.java)

    @Provides
    @Singleton
    fun provideMinutaApi(retrofit: Retrofit): MinutaApi = retrofit.create(MinutaApi::class.java)

    @Provides
    @Singleton
    fun provideClienteApi(retrofit: Retrofit): ClienteApi = retrofit.create(ClienteApi::class.java)
}

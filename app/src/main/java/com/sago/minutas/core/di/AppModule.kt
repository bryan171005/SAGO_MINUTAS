package com.sago.minutas.core.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.sago.minutas.auth.data.AuthRepositoryImpl
import com.sago.minutas.auth.data.CredentialManagerGoogleSignInDataSource
import com.sago.minutas.auth.data.FirebaseAuthDataSourceImpl
import com.sago.minutas.auth.data.FirebaseTokenRefresher
import com.sago.minutas.auth.data.GoogleSignInDataSource
import com.sago.minutas.auth.data.FirebaseAuthDataSource
import com.sago.minutas.auth.data.TokenRefresher
import com.sago.minutas.auth.domain.AuthRepository
import com.sago.minutas.core.session.DataStoreSessionManager
import com.sago.minutas.core.session.SessionManager
import com.sago.minutas.core.session.sagoSessionDataStore
import com.sago.minutas.clientes.data.ClienteRepositoryImpl
import com.sago.minutas.clientes.data.local.ClienteCache
import com.sago.minutas.clientes.data.local.ClienteDataStore
import com.sago.minutas.clientes.data.local.DataStoreClienteCache
import com.sago.minutas.clientes.data.local.sagoClienteDataStore
import com.sago.minutas.clientes.domain.ClienteRepository
import com.sago.minutas.minutas.data.MinutaRepositoryImpl
import com.sago.minutas.minutas.data.local.AlmacenFotos
import com.sago.minutas.minutas.data.local.AlmacenFotosLocal
import com.sago.minutas.minutas.data.sync.MinutaApiRemotaSync
import com.sago.minutas.minutas.data.sync.MinutaRemotaSync
import com.sago.minutas.minutas.data.sync.SincronizadorWorkManager
import com.sago.minutas.minutas.domain.MinutaRepository
import com.sago.minutas.minutas.domain.Sincronizador
import com.google.firebase.auth.FirebaseAuth
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {
    @Binds
    @Singleton
    abstract fun bindSessionManager(impl: DataStoreSessionManager): SessionManager

    @Binds
    @Singleton
    abstract fun bindGoogleSignInDataSource(
        impl: CredentialManagerGoogleSignInDataSource,
    ): GoogleSignInDataSource

    @Binds
    @Singleton
    abstract fun bindFirebaseAuthDataSource(
        impl: FirebaseAuthDataSourceImpl,
    ): FirebaseAuthDataSource

    @Binds
    @Singleton
    abstract fun bindTokenRefresher(impl: FirebaseTokenRefresher): TokenRefresher

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindMinutaRepository(impl: MinutaRepositoryImpl): MinutaRepository

    @Binds
    @Singleton
    abstract fun bindAlmacenFotos(impl: AlmacenFotosLocal): AlmacenFotos

    @Binds
    @Singleton
    abstract fun bindSincronizador(impl: SincronizadorWorkManager): Sincronizador

    @Binds
    @Singleton
    abstract fun bindMinutaRemotaSync(impl: MinutaApiRemotaSync): MinutaRemotaSync

    @Binds
    @Singleton
    abstract fun bindClienteRepository(impl: ClienteRepositoryImpl): ClienteRepository

    @Binds
    @Singleton
    abstract fun bindClienteCache(impl: DataStoreClienteCache): ClienteCache

    companion object {
        @Provides
        @Singleton
        fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

        @Provides
        @Singleton
        fun provideSessionDataStore(
            @ApplicationContext context: Context,
        ): DataStore<Preferences> = context.sagoSessionDataStore

        @Provides
        @Singleton
        @ClienteDataStore
        fun provideClienteDataStore(
            @ApplicationContext context: Context,
        ): DataStore<Preferences> = context.sagoClienteDataStore
    }
}

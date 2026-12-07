package com.sago.minutas.core.di

import android.content.Context
import androidx.room.Room
import com.sago.minutas.minutas.data.local.MIGRACION_1_2
import com.sago.minutas.minutas.data.local.MIGRACION_2_3
import com.sago.minutas.minutas.data.local.MinutaDao
import com.sago.minutas.minutas.data.local.SagoDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideSagoDatabase(@ApplicationContext context: Context): SagoDatabase =
        Room.databaseBuilder(context, SagoDatabase::class.java, "sago.db")
            .addMigrations(MIGRACION_1_2, MIGRACION_2_3)
            .build()

    @Provides
    fun provideMinutaDao(database: SagoDatabase): MinutaDao = database.minutaDao()
}

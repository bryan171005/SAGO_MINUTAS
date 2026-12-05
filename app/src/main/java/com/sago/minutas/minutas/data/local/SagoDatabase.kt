package com.sago.minutas.minutas.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [MinutaEntity::class],
    version = 3,
    exportSchema = true,
)
abstract class SagoDatabase : RoomDatabase() {
    abstract fun minutaDao(): MinutaDao
}

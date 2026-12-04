package com.sago.minutas.minutas.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v1 -> v2 (WP17): columna para el motivo de un rechazo no recuperable del servidor. */
val MIGRACION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE minutas ADD COLUMN errorSync TEXT")
    }
}

package com.sago.minutas.minutas.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v1 -> v2 (WP17): columna para el motivo de un rechazo no recuperable del servidor. */
val MIGRACION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE minutas ADD COLUMN errorSync TEXT")
    }
}

/** v2 -> v3 (WP23): resumen generado por IA y su fecha de generacion. */
val MIGRACION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE minutas ADD COLUMN resumenIA TEXT")
        db.execSQL("ALTER TABLE minutas ADD COLUMN resumenIAAt TEXT")
    }
}

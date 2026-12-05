package com.sago.minutas.minutas.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MinutaMigracionTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        SagoDatabase::class.java,
    )

    @Test
    fun migra_de_v1_a_v2_conservando_las_filas_y_sin_error_sync() {
        helper.createDatabase(NOMBRE_BD, 1).apply {
            execSQL(
                "INSERT INTO minutas (id, fecha, hora, detalles, talachear, semaforear, " +
                    "recolectarDesecho, recolectarRenovado, estatus, pendienteSync, fotoPendiente, " +
                    "intentosSync) VALUES ('local-v1-0001', '02/12/2026', '20:15:00', 'Prueba', 1, 0, 0, 0, " +
                    "'Pendiente', 1, 0, 0)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(NOMBRE_BD, 2, true, MIGRACION_1_2)

        db.query("SELECT id, pendienteSync, errorSync FROM minutas WHERE id = 'local-v1-0001'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("local-v1-0001", cursor.getString(0))
            assertEquals(1, cursor.getInt(1))
            assertTrue(cursor.isNull(2))
        }
    }

    @Test
    fun migra_de_v2_a_v3_agregando_el_resumen_sin_perder_filas() {
        helper.createDatabase(NOMBRE_BD, 2).apply {
            execSQL(
                "INSERT INTO minutas (id, fecha, hora, detalles, talachear, semaforear, " +
                    "recolectarDesecho, recolectarRenovado, estatus, pendienteSync, fotoPendiente, " +
                    "intentosSync, errorSync) VALUES ('local-v2-0001', '04/12/2026', '21:00:00', " +
                    "'Prueba v2', 0, 1, 0, 0, 'Pendiente', 0, 0, 0, NULL)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(NOMBRE_BD, 3, true, MIGRACION_2_3)

        db.query(
            "SELECT id, semaforear, resumenIA, resumenIAAt FROM minutas WHERE id = 'local-v2-0001'",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("local-v2-0001", cursor.getString(0))
            assertEquals(1, cursor.getInt(1))
            assertTrue(cursor.isNull(2))
            assertTrue(cursor.isNull(3))
        }
    }

    private companion object {
        const val NOMBRE_BD = "migracion-test.db"
    }
}

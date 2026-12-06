package com.sago.minutas.core.location

import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Prueba en dispositivo real del proveedor de GPS. Para ejecutarla con un punto
 * conocido hay que inyectarlo en el emulador antes de la suite:
 *
 *   adb shell appops set 2000 android:mock_location allow
 *   adb shell cmd location providers add-test-provider gps --requiresSatellite
 *   adb shell cmd location providers set-test-provider-enabled gps true
 *   adb shell cmd location providers set-test-provider-location gps --location 25.54389,-103.40123
 *
 * Sin punto simulado la prueba se omite (assume) para no romper el resto de la
 * suite: la app esta disenada para registrar la minuta aunque no haya GPS.
 */
@RunWith(AndroidJUnit4::class)
class ProveedorUbicacionTest {

    @get:Rule
    val permisoUbicacion: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    )

    @Test
    fun el_permiso_queda_concedido_en_runtime() {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(
            PackageManager.PERMISSION_GRANTED,
            ContextCompat.checkSelfPermission(contexto, Manifest.permission.ACCESS_FINE_LOCATION),
        )
    }

    @Test
    fun obtiene_el_punto_inyectado_en_el_emulador() = runBlocking {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        val instrumentacion = InstrumentationRegistry.getInstrumentation()

        // Android 37 aplica "mientras la app esta en uso": el proceso de test
        // arranca en segundo plano y la ubicacion se rechaza. Traemos la
        // MainActivity al frente para reproducir el uso real del formulario.
        instrumentacion.startActivitySync(
            android.content.Intent(contexto, com.sago.minutas.MainActivity::class.java)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        Thread.sleep(3_000)

        val ubicacion = ProveedorUbicacion(contexto).obtenerUbicacion()
        assumeNotNull("El emulador no tiene ubicacion simulada; se omite la prueba", ubicacion)

        val punto = requireNotNull(ubicacion)
        assertTrue(
            "Latitud fuera del rango esperado: ${punto.latitud}",
            Math.abs(punto.latitud - 25.54389) < 0.05,
        )
        assertTrue(
            "Longitud fuera del rango esperado: ${punto.longitud}",
            Math.abs(punto.longitud - (-103.40123)) < 0.05,
        )
    }
}

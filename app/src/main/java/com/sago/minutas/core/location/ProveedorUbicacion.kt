package com.sago.minutas.core.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** Coordenadas puntuales capturadas para adjuntar a una minuta. */
data class UbicacionCapturada(
    val latitud: Double,
    val longitud: Double,
    val texto: String? = null,
)

/**
 * Captura una sola ubicacion con FusedLocationProvider (no pide updates
 * continuos: la minuta solo necesita el punto de la visita).
 *
 * El permiso lo pide la pantalla; aqui se asume que ya fue concedido. Si el
 * dispositivo no tiene GPS o el proveedor falla, devuelve `null` y la minuta se
 * puede crear igual sin coordenadas.
 */
@Singleton
class ProveedorUbicacion @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val appContext = context.applicationContext
    private val cliente = LocationServices.getFusedLocationProviderClient(appContext)
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    @SuppressLint("MissingPermission")
    suspend fun obtenerUbicacion(): UbicacionCapturada? = withTimeoutOrNull(TIMEOUT_MS) {
        val actual = intentar {
            cliente.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).await()
        }
        val ubicacion = actual ?: intentar { cliente.lastLocation.await() } ?: ultimaDelSistema()

        ubicacion?.let {
            UbicacionCapturada(
                latitud = it.latitude,
                longitud = it.longitude,
                texto = describir(it),
            )
        }
    }

    /**
     * Respaldo sin Google Play Services: la ultima posicion que conozca el
     * framework. En el emulador esto tambien devuelve el punto inyectado con
     * `adb shell cmd location ...` (el proveedor fused a veces lo ignora).
     */
    @SuppressLint("MissingPermission")
    private fun ultimaDelSistema(): Location? = try {
        val manager = locationManager ?: return null
        listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )
            .mapNotNull { proveedor ->
                runCatching { manager.getLastKnownLocation(proveedor) }.getOrNull()
            }
            .maxByOrNull { it.time }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private suspend fun <T> intentar(bloque: suspend () -> T?): T? = try {
        bloque()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /**
     * Texto legible ("calle, ciudad, estado"). El geocoder necesita red; si no
     * esta disponible se devuelve `null` y la UI muestra las coordenadas.
     */
    private suspend fun describir(ubicacion: Location): String? = withContext(Dispatchers.IO) {
        try {
            @Suppress("DEPRECATION")
            val direcciones = Geocoder(appContext, Locale.getDefault())
                .getFromLocation(ubicacion.latitude, ubicacion.longitude, 1)
            val direccion = direcciones?.firstOrNull() ?: return@withContext null
            listOfNotNull(direccion.thoroughfare, direccion.locality, direccion.adminArea)
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(", ")
                .takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private companion object {
        const val TIMEOUT_MS = 15_000L
    }
}

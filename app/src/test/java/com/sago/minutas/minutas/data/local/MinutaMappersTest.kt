package com.sago.minutas.minutas.data.local

import com.sago.minutas.minutas.domain.NuevaMinuta
import com.sago.minutas.minutas.data.remote.dto.toDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MinutaMappersTest {

    @Test
    fun toDomain_conserva_el_motivo_del_error_de_sincronizacion() {
        val entity = fila().copy(pendienteSync = true, errorSync = "409: CONFLICT")

        val minuta = entity.toDomain()

        assertEquals(true, minuta.pendienteSync)
        assertEquals("409: CONFLICT", minuta.errorSync)
    }

    @Test
    fun toDomain_sin_error_deja_error_sync_nulo() {
        assertNull(fila().toDomain().errorSync)
    }

    @Test
    fun toDomain_reconstruye_la_ubicacion_desde_las_columnas_planas() {
        val minuta = fila()
            .copy(latitud = 25.54389, longitud = -103.40123, ubicacionTexto = "Torreón, Coahuila")
            .toDomain()

        assertEquals(25.54389, minuta.ubicacion?.latitud!!, 0.000001)
        assertEquals(-103.40123, minuta.ubicacion?.longitud!!, 0.000001)
        assertEquals("Torreón, Coahuila", minuta.ubicacion?.texto)
    }

    @Test
    fun toEntity_aplana_la_ubicacion_en_columnas() {
        val minuta = fila().toDomain().copy(
            ubicacion = com.sago.minutas.minutas.domain.Ubicacion(
                latitud = 25.5,
                longitud = -103.4,
                texto = "Torreón",
            ),
        )

        val entity = minuta.toEntity()

        assertEquals(25.5, entity.latitud!!, 0.000001)
        assertEquals(-103.4, entity.longitud!!, 0.000001)
        assertEquals("Torreón", entity.ubicacionTexto)
    }

    @Test
    fun nuevaMinuta_toDto_envia_las_coordenadas_y_el_texto() {
        val dto = NuevaMinuta(
            cliente = "Fersa",
            vendedor = "bryan171005",
            fecha = "04/12/2026",
            hora = "09:00:00",
            latitud = 25.54389,
            longitud = -103.40123,
            ubicacionTexto = "Torreón, Coahuila",
        ).toDto()

        assertEquals(25.54389, dto.latitud!!, 0.000001)
        assertEquals(-103.40123, dto.longitud!!, 0.000001)
        assertEquals("Torreón, Coahuila", dto.ubicacionTexto)
    }

    private fun fila() = MinutaEntity(
        id = "local-test-0001",
        cliente = "Fersa",
        vendedor = "bryan171005",
        clienteId = null,
        clienteNombre = "Fersa",
        vendedorId = null,
        vendedorNombre = "bryan171005",
        fecha = "04/12/2026",
        fechaISO = "2026-12-04",
        hora = "09:00:00",
        detalles = "Prueba",
        talachear = false,
        semaforear = false,
        recolectarDesecho = false,
        recolectarRenovado = false,
        estatus = "Pendiente",
        fotoUrl = null,
        latitud = null,
        longitud = null,
        ubicacionTexto = null,
        createdAt = "2026-12-04T09:00:00.000Z",
        updatedAt = "2026-12-04T09:00:00.000Z",
        pendienteSync = false,
    )
}

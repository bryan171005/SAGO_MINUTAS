package com.sago.minutas.minutas.data.local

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

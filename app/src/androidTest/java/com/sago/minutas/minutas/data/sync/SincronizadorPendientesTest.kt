package com.sago.minutas.minutas.data.sync

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sago.minutas.core.network.ApiResult
import com.sago.minutas.minutas.data.local.MinutaDao
import com.sago.minutas.minutas.data.local.MinutaEntity
import com.sago.minutas.minutas.data.local.SagoDatabase
import com.sago.minutas.minutas.data.remote.dto.NuevaMinutaDto
import com.sago.minutas.minutas.domain.Actividades
import com.sago.minutas.minutas.domain.Minuta
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SincronizadorPendientesTest {

    private lateinit var db: SagoDatabase
    private lateinit var dao: MinutaDao
    private lateinit var remota: RemotaFalsa
    private lateinit var sincronizador: SincronizadorPendientes

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, SagoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.minutaDao()
        remota = RemotaFalsa()
        sincronizador = SincronizadorPendientes(dao, remota)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun sube_cada_pendiente_con_su_id_local_y_la_marca_sincronizada() = runBlocking {
        dao.upsertAll(listOf(pendiente("local-aaaa-0001", "2026-12-02T10:00:00.000Z"),
            pendiente("local-bbbb-0002", "2026-12-02T11:00:00.000Z")))

        val resultado = sincronizador.ejecutar()

        assertEquals(ResultadoSincronizacion.COMPLETADA, resultado)
        assertEquals(listOf("local-aaaa-0001", "local-bbbb-0002"), remota.enviados.map { it.idLocal })
        assertTrue(dao.pendientesDeSync().isEmpty())
        val fila = dao.obtenerPorId("local-aaaa-0001")!!
        assertEquals(false, fila.pendienteSync)
        assertEquals("2026-12-02T10:00:05.000Z", fila.createdAt)
        assertNull(fila.errorSync)
    }

    @Test
    fun sin_red_devuelve_reintentar_y_la_fila_sigue_pendiente() = runBlocking {
        dao.upsert(pendiente("local-cccc-0003", "2026-12-02T10:00:00.000Z"))
        remota.respuesta = { ApiResult.NetworkError }

        val resultado = sincronizador.ejecutar()

        assertEquals(ResultadoSincronizacion.REINTENTAR, resultado)
        val fila = dao.obtenerPorId("local-cccc-0003")!!
        assertTrue(fila.pendienteSync)
        assertEquals(1, fila.intentosSync)
    }

    @Test
    fun error_500_reintenta_sin_marcar_error() = runBlocking {
        dao.upsert(pendiente("local-dddd-0004", "2026-12-02T10:00:00.000Z"))
        remota.respuesta = { ApiResult.HttpError(500, "INTERNAL_ERROR", "fallo") }

        assertEquals(ResultadoSincronizacion.REINTENTAR, sincronizador.ejecutar())
        assertNull(dao.obtenerPorId("local-dddd-0004")!!.errorSync)
    }

    @Test
    fun sesion_invalida_401_no_reintenta_ni_marca_error() = runBlocking {
        dao.upsert(pendiente("local-eeee-0005", "2026-12-02T10:00:00.000Z"))
        remota.respuesta = { ApiResult.HttpError(401, "UNAUTHORIZED", "Token invalido") }

        val resultado = sincronizador.ejecutar()

        assertEquals(ResultadoSincronizacion.SESION_INVALIDA, resultado)
        val fila = dao.obtenerPorId("local-eeee-0005")!!
        assertTrue(fila.pendienteSync)
        assertNull(fila.errorSync)
    }

    @Test
    fun rechazo_409_marca_error_no_bloquea_al_resto_y_no_entra_en_bucle() = runBlocking {
        dao.upsertAll(listOf(pendiente("local-ffff-0006", "2026-12-02T10:00:00.000Z"),
            pendiente("local-gggg-0007", "2026-12-02T11:00:00.000Z")))
        remota.respuesta = { dto ->
            if (dto.idLocal == "local-ffff-0006") {
                ApiResult.HttpError(409, "CONFLICT", "Conflicto")
            } else {
                ApiResult.Success(minutaDe(dto.idLocal!!))
            }
        }

        val resultado = sincronizador.ejecutar()

        assertEquals(ResultadoSincronizacion.COMPLETADA, resultado)
        assertEquals(2, remota.enviados.size)
        val rechazada = dao.obtenerPorId("local-ffff-0006")!!
        assertNotNull(rechazada.errorSync)
        assertTrue(rechazada.pendienteSync)
        assertEquals(false, dao.obtenerPorId("local-gggg-0007")!!.pendienteSync)

        // Una segunda pasada no vuelve a enviar la fila rechazada.
        assertEquals(ResultadoSincronizacion.COMPLETADA, sincronizador.ejecutar())
        assertEquals(2, remota.enviados.size)
    }

    @Test
    fun reintento_manual_tras_limpiar_errores_vuelve_a_enviar() = runBlocking {
        dao.upsert(pendiente("local-hhhh-0008", "2026-12-02T10:00:00.000Z").copy(errorSync = "409: Conflicto"))
        remota.respuesta = { ApiResult.Success(minutaDe(it.idLocal!!)) }

        assertEquals(ResultadoSincronizacion.COMPLETADA, sincronizador.ejecutar())
        assertEquals(0, remota.enviados.size)

        dao.limpiarErrores()

        assertEquals(ResultadoSincronizacion.COMPLETADA, sincronizador.ejecutar())
        assertEquals(listOf("local-hhhh-0008"), remota.enviados.map { it.idLocal })
        assertEquals(false, dao.obtenerPorId("local-hhhh-0008")!!.pendienteSync)
    }

    private fun pendiente(id: String, createdAt: String) = MinutaEntity(
        id = id,
        cliente = "Fersa",
        vendedor = "bryan171005",
        clienteId = null,
        clienteNombre = "Fersa",
        vendedorId = null,
        vendedorNombre = "bryan171005",
        fecha = "02/12/2026",
        fechaISO = "2026-12-02",
        hora = "20:15:00",
        detalles = "Prueba",
        talachear = true,
        semaforear = false,
        recolectarDesecho = false,
        recolectarRenovado = false,
        estatus = "Pendiente",
        fotoUrl = null,
        latitud = null,
        longitud = null,
        ubicacionTexto = null,
        createdAt = createdAt,
        updatedAt = createdAt,
        pendienteSync = true,
    )

    private fun minutaDe(id: String) = Minuta(
        id = id,
        cliente = "Fersa",
        vendedor = "bryan171005",
        clienteId = null,
        clienteNombre = "Fersa",
        vendedorId = null,
        vendedorNombre = "bryan171005",
        fecha = "02/12/2026",
        fechaISO = "2026-12-02",
        hora = "20:15:00",
        detalles = "Prueba",
        actividades = Actividades(talachear = true),
        estatus = "Pendiente",
        fotoUrl = null,
        ubicacion = null,
        createdAt = "2026-12-02T10:00:05.000Z",
        updatedAt = "2026-12-02T10:00:05.000Z",
    )

    /** Remoto falso: registra lo que llega y responde lo que indique el test. */
    private inner class RemotaFalsa : MinutaRemotaSync {
        val enviados = mutableListOf<NuevaMinutaDto>()
        var respuesta: (NuevaMinutaDto) -> ApiResult<Minuta> = { ApiResult.Success(minutaDe(it.idLocal!!)) }

        override suspend fun crear(dto: NuevaMinutaDto): ApiResult<Minuta> {
            enviados += dto
            return respuesta(dto)
        }
    }
}

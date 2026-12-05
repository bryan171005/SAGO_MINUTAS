package com.sago.minutas.minutas.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MinutaDaoTest {

    private lateinit var db: SagoDatabase
    private lateinit var dao: MinutaDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, SagoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.minutaDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun entity(
        id: String,
        vendedor: String = "bryan171005",
        estatus: String = "Pendiente",
        pendienteSync: Boolean = false,
        createdAt: String? = "2026-12-03T02:09:28.600Z",
    ): MinutaEntity = MinutaEntity(
        id = id,
        cliente = "Fersa",
        vendedor = vendedor,
        clienteId = "538gT8slms32NBRrhERX",
        clienteNombre = "Fersa",
        vendedorId = "uid-1",
        vendedorNombre = vendedor,
        fecha = "02/12/2026",
        fechaISO = "2026-12-02",
        hora = "20:15:00",
        detalles = "Prueba A3 Fase 4",
        talachear = true,
        semaforear = false,
        recolectarDesecho = false,
        recolectarRenovado = false,
        estatus = estatus,
        fotoUrl = null,
        latitud = null,
        longitud = null,
        ubicacionTexto = null,
        createdAt = createdAt,
        updatedAt = createdAt,
        pendienteSync = pendienteSync,
    )

    @Test
    fun insertar_y_observar_por_vendedor() = runBlocking {
        dao.upsert(entity(id = "m1", vendedor = "bryan171005"))
        dao.upsert(entity(id = "m2", vendedor = "otro"))

        val delOperador = dao.observarPorVendedor("bryan171005").first()

        assertEquals(1, delOperador.size)
        assertEquals("m1", delOperador.first().id)
        assertEquals("bryan171005", delOperador.first().vendedorNombre)
    }

    @Test
    fun upsert_no_duplica_filas() = runBlocking {
        dao.upsert(entity(id = "m1", estatus = "Pendiente"))
        dao.upsert(entity(id = "m1", estatus = "Autorizado"))

        assertEquals(1, dao.contar())
        assertEquals("Autorizado", dao.obtenerPorId("m1")?.estatus)
    }

    @Test
    fun pendientes_de_sync_solo_devuelve_las_locales() = runBlocking {
        dao.upsertAll(
            listOf(
                entity(id = "sincronizada", pendienteSync = false),
                entity(id = "pendiente", pendienteSync = true),
            ),
        )

        val pendientes = dao.pendientesDeSync()

        assertEquals(1, pendientes.size)
        assertEquals("pendiente", pendientes.first().id)
    }

    @Test
    fun marcar_sincronizada_limpia_flag_y_copia_respuesta() = runBlocking {
        dao.upsert(entity(id = "m1", estatus = "Pendiente", pendienteSync = true))

        dao.marcarSincronizada(
            id = "m1",
            estatus = "Autorizado",
            fotoUrl = "https://storage/foto.png",
            createdAt = "2026-12-03T03:00:00.000Z",
            updatedAt = "2026-12-03T03:10:00.000Z",
            intentosSync = 1,
        )

        val fila = dao.obtenerPorId("m1")!!
        assertTrue(!fila.pendienteSync)
        assertEquals("Autorizado", fila.estatus)
        assertEquals("https://storage/foto.png", fila.fotoUrl)
        assertEquals(1, fila.intentosSync)
        assertTrue(dao.pendientesDeSync().isEmpty())
    }

    @Test
    fun marcar_foto_subida_y_observar_pendientes_por_estatus() = runBlocking {
        dao.upsert(entity(id = "m1", estatus = "Pendiente", pendienteSync = true))

        dao.marcarFotoSubida("m1", "https://storage/foto.png")

        val fila = dao.obtenerPorId("m1")!!
        assertEquals("https://storage/foto.png", fila.fotoUrl)
        assertTrue(!fila.fotoPendiente)

        val pendientes = dao.observarPendientes("Pendiente").first()
        assertEquals(1, pendientes.size)

        val autorizadas = dao.observarPendientes("Autorizado").first()
        assertTrue(autorizadas.isEmpty())
    }

    @Test
    fun observar_por_id_inexistente_devuelve_null() = runBlocking {
        val fila = dao.observarPorId("no-existe").first()
        assertNull(fila)
    }

    @Test
    fun la_foto_local_entra_a_la_cola_solo_si_la_minuta_ya_se_sincronizo() = runBlocking {
        dao.upsertAll(
            listOf(
                entity(id = "subida", pendienteSync = false),
                entity(id = "local", pendienteSync = true),
            ),
        )

        dao.registrarFotoLocal("subida", "/datos/subida.jpg")
        dao.registrarFotoLocal("local", "/datos/local.jpg")

        val fila = dao.obtenerPorId("subida")!!
        assertTrue(fila.fotoPendiente)
        assertEquals("/datos/subida.jpg", fila.fotoLocal)
        // La minuta local todavia no existe en la API: primero la sube WP17.
        assertEquals(listOf("subida"), dao.fotosPendientes().map { it.id })

        dao.marcarError("subida", "foto 400: VALIDATION_ERROR")
        assertTrue(dao.fotosPendientes().isEmpty())

        dao.reintentarFoto("subida")
        val reintentada = dao.obtenerPorId("subida")!!
        assertNull(reintentada.errorSync)
        assertTrue(reintentada.fotoPendiente)
        assertEquals(listOf("subida"), dao.fotosPendientes().map { it.id })
    }

    @Test
    fun observar_filtra_por_vendedor_y_estatus_a_la_vez() = runBlocking {
        dao.upsertAll(
            listOf(
                entity(id = "m1", vendedor = "bryan171005", estatus = "Pendiente"),
                entity(id = "m2", vendedor = "bryan171005", estatus = "Autorizado"),
                entity(id = "m3", vendedor = "otro", estatus = "Pendiente"),
            ),
        )

        val pendientesDelOperador = dao.observar(
            vendedor = "bryan171005",
            estatus = "Pendiente",
        ).first()
        assertEquals(listOf("m1"), pendientesDelOperador.map { it.id })

        val todasDelOperador = dao.observar(vendedor = "bryan171005", estatus = null).first()
        assertEquals(setOf("m1", "m2"), todasDelOperador.map { it.id }.toSet())

        val todas = dao.observar(vendedor = null, estatus = null).first()
        assertEquals(3, todas.size)
    }

    @Test
    fun ids_pendientes_de_sync_solo_lista_las_locales() = runBlocking {
        dao.upsertAll(
            listOf(
                entity(id = "sincronizada", pendienteSync = false),
                entity(id = "pendiente", pendienteSync = true),
            ),
        )

        assertEquals(listOf("pendiente"), dao.idsPendientesDeSync())
    }
}

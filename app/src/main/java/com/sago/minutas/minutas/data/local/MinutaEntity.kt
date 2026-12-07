package com.sago.minutas.minutas.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Fila local de una minuta. Guarda tanto las minutas que vienen del servidor
 * como las creadas en el dispositivo que aun no se sincronizan.
 *
 * - [pendienteSync] = `false` -> espejo de la API.
 * - [pendienteSync] = `true`  -> creada en local y pendiente de subir.
 *
 * Los campos de [com.sago.minutas.minutas.domain.Minuta] (y sus objetos
 * `Actividades`/`Ubicacion`) se aplanan en columnas para que Room no necesite
 * converters. `id` es el id del documento en Firestore, no un id aparte.
 */
@Entity(tableName = "minutas")
data class MinutaEntity(
    @PrimaryKey val id: String,
    val cliente: String?,
    val vendedor: String?,
    val clienteId: String?,
    val clienteNombre: String?,
    val vendedorId: String?,
    val vendedorNombre: String?,
    val fecha: String,
    val fechaISO: String?,
    val hora: String,
    val detalles: String,
    val talachear: Boolean,
    val semaforear: Boolean,
    val recolectarDesecho: Boolean,
    val recolectarRenovado: Boolean,
    val estatus: String,
    val fotoUrl: String?,
    val latitud: Double?,
    val longitud: Double?,
    val ubicacionTexto: String?,
    val createdAt: String?,
    val updatedAt: String?,
    val pendienteSync: Boolean = false,
    val fotoLocal: String? = null,
    val fotoPendiente: Boolean = false,
    val intentosSync: Int = 0,
    val errorSync: String? = null,
    /** Resumen generado por IA (WP23); columnas agregadas en la version 3. */
    val resumenIA: String? = null,
    val resumenIAAt: String? = null,
)

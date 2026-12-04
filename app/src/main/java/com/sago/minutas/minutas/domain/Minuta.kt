package com.sago.minutas.minutas.domain

data class Minuta(
    val id: String,
    val cliente: String?,
    val vendedor: String?,
    val clienteId: String?,
    val clienteNombre: String?,
    val vendedorId: String?,
    val vendedorNombre: String?,
    val fecha: String,
    val fechaISO: String?,
    val hora: String,
    val detalles: String = "",
    val actividades: Actividades = Actividades(),
    val estatus: String,
    val fotoUrl: String?,
    val ubicacion: Ubicacion?,
    val createdAt: String?,
    val updatedAt: String?,
    /** `true` mientras la minuta solo existe en Room y aun no la confirma el servidor. */
    val pendienteSync: Boolean = false,
    /** Motivo de un rechazo no recuperable del servidor (4xx); null si no hubo. */
    val errorSync: String? = null,
    /** Ruta local de la foto capturada en el dispositivo (se usa desde WP18). */
    val fotoLocal: String? = null,
    /** `true` mientras la foto local existe pero aun no se ha subido al servidor. */
    val fotoPendiente: Boolean = false,
    /** Resumen generado por Gemini; `null` mientras no se haya solicitado (WP23). */
    val resumenIA: String? = null,
    /** Momento ISO en que se genero [resumenIA]. */
    val resumenIAAt: String? = null,
)

package com.sago.minutas.minutas.domain

data class NuevaMinuta(
    val cliente: String,
    val vendedor: String,
    val clienteId: String? = null,
    val vendedorId: String? = null,
    val fecha: String,
    val hora: String,
    val detalles: String = "",
    val actividades: Actividades = Actividades(),
    val latitud: Double? = null,
    val longitud: Double? = null,
    val ubicacionTexto: String? = null,
)

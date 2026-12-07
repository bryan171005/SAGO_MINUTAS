package com.sago.minutas.minutas.data.remote.dto

import com.sago.minutas.minutas.domain.Actividades
import com.sago.minutas.minutas.domain.NuevaMinuta
import kotlinx.serialization.Serializable

@Serializable
data class NuevaMinutaDto(
    val cliente: String,
    val vendedor: String,
    val clienteId: String? = null,
    val vendedorId: String? = null,
    val fecha: String,
    val hora: String,
    val detalles: String = "",
    val actividades: ActividadesDto = ActividadesDto(),
    val latitud: Double? = null,
    val longitud: Double? = null,
    val ubicacionTexto: String? = null,
    val idLocal: String? = null,
)

fun NuevaMinuta.toDto(vendedorId: String? = null, idLocal: String? = null): NuevaMinutaDto = NuevaMinutaDto(
    cliente = cliente,
    vendedor = vendedor,
    clienteId = clienteId,
    vendedorId = vendedorId,
    fecha = fecha,
    hora = hora,
    detalles = detalles,
    actividades = actividades.toDto(),
    latitud = latitud,
    longitud = longitud,
    ubicacionTexto = ubicacionTexto,
    idLocal = idLocal,
)

private fun Actividades.toDto(): ActividadesDto = ActividadesDto(
    talachear = talachear,
    semaforear = semaforear,
    recolectarDesecho = recolectarDesecho,
    recolectarRenovado = recolectarRenovado,
)

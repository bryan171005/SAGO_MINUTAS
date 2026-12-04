package com.sago.minutas.minutas.data.local

import com.sago.minutas.minutas.domain.Actividades
import com.sago.minutas.minutas.domain.Minuta
import com.sago.minutas.minutas.domain.Ubicacion

fun MinutaEntity.toDomain(): Minuta = Minuta(
    id = id,
    cliente = cliente,
    vendedor = vendedor,
    clienteId = clienteId,
    clienteNombre = clienteNombre,
    vendedorId = vendedorId,
    vendedorNombre = vendedorNombre,
    fecha = fecha,
    fechaISO = fechaISO,
    hora = hora,
    detalles = detalles,
    actividades = Actividades(
        talachear = talachear,
        semaforear = semaforear,
        recolectarDesecho = recolectarDesecho,
        recolectarRenovado = recolectarRenovado,
    ),
    estatus = estatus,
    fotoUrl = fotoUrl,
    ubicacion = if (latitud != null || longitud != null || ubicacionTexto != null) {
        Ubicacion(latitud = latitud, longitud = longitud, texto = ubicacionTexto)
    } else {
        null
    },
    createdAt = createdAt,
    updatedAt = updatedAt,
    pendienteSync = pendienteSync,
    errorSync = errorSync,
    fotoLocal = fotoLocal,
    fotoPendiente = fotoPendiente,
    resumenIA = resumenIA,
    resumenIAAt = resumenIAAt,
)

fun Minuta.toEntity(
    pendienteSync: Boolean = false,
    fotoLocal: String? = null,
    fotoPendiente: Boolean = false,
    intentosSync: Int = 0,
): MinutaEntity = MinutaEntity(
    id = id,
    cliente = cliente,
    vendedor = vendedor,
    clienteId = clienteId,
    clienteNombre = clienteNombre,
    vendedorId = vendedorId,
    vendedorNombre = vendedorNombre,
    fecha = fecha,
    fechaISO = fechaISO,
    hora = hora,
    detalles = detalles,
    talachear = actividades.talachear,
    semaforear = actividades.semaforear,
    recolectarDesecho = actividades.recolectarDesecho,
    recolectarRenovado = actividades.recolectarRenovado,
    estatus = estatus,
    fotoUrl = fotoUrl,
    latitud = ubicacion?.latitud,
    longitud = ubicacion?.longitud,
    ubicacionTexto = ubicacion?.texto,
    createdAt = createdAt,
    updatedAt = updatedAt,
    pendienteSync = pendienteSync,
    fotoLocal = fotoLocal,
    fotoPendiente = fotoPendiente,
    intentosSync = intentosSync,
    resumenIA = resumenIA,
    resumenIAAt = resumenIAAt,
)

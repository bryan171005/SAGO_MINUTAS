package com.sago.minutas.navigation

object Route {
    const val LOGIN = "login"
    const val MINUTA_LISTA = "minuta_lista"
    const val MINUTA_FORMULARIO = "minuta_formulario"
    const val MINUTA_BANDEJA_GERENTE = "minuta_bandeja_gerente"
    const val MINUTA_DETALLE = "minuta_detalle"

    fun detalle(minutaId: String) = "$MINUTA_DETALLE/$minutaId"
}

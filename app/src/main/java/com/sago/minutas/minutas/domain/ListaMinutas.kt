package com.sago.minutas.minutas.domain

data class ListaMinutas(
    val items: List<Minuta> = emptyList(),
    val meta: Meta,
)

package com.sago.minutas.core.session

enum class Rol {
    OPERADOR,
    GERENTE;

    companion object {
        fun from(value: String?): Rol = when (value?.trim()?.lowercase()) {
            "gerente" -> GERENTE
            else -> OPERADOR
        }
    }
}

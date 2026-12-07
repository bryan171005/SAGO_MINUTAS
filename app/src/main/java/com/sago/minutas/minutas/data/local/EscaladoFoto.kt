package com.sago.minutas.minutas.data.local

/**
 * Calcula el tamano al que hay que reducir una imagen para que su lado mayor no pase de
 * [maxLado], conservando la proporcion. Si ya cabe, devuelve las mismas dimensiones.
 *
 * Es una funcion pura (sin `Bitmap`) para poder probarla en tests JVM.
 */
fun dimensionesEscaladas(ancho: Int, alto: Int, maxLado: Int): Pair<Int, Int> {
    require(maxLado > 0) { "maxLado debe ser positivo" }
    if (ancho <= 0 || alto <= 0) return ancho to alto
    val mayor = maxOf(ancho, alto)
    if (mayor <= maxLado) return ancho to alto
    val factor = maxLado.toDouble() / mayor
    val nuevoAncho = (ancho * factor).toInt().coerceAtLeast(1)
    val nuevoAlto = (alto * factor).toInt().coerceAtLeast(1)
    return nuevoAncho to nuevoAlto
}

/** Potencia de 2 que usa `BitmapFactory` para leer la imagen ya reducida en memoria. */
fun factorDeMuestreo(ancho: Int, alto: Int, maxLado: Int): Int {
    if (ancho <= 0 || alto <= 0) return 1
    var muestra = 1
    while (maxOf(ancho, alto) / (muestra * 2) >= maxLado) {
        muestra *= 2
    }
    return muestra
}

package com.sago.minutas.minutas.data.local

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Reglas puras de reduccion de la foto (WP18). La parte que toca `Bitmap` vive en
 * `AlmacenFotosLocal` y se valida en el dispositivo; aqui se prueba el calculo.
 */
class EscaladoFotoTest {

    @Test
    fun una_imagen_que_ya_cabe_no_se_toca() {
        assertEquals(800 to 600, dimensionesEscaladas(800, 600, 1280))
    }

    @Test
    fun el_lado_mayor_se_limita_conservando_la_proporcion() {
        assertEquals(1280 to 960, dimensionesEscaladas(4000, 3000, 1280))
        assertEquals(960 to 1280, dimensionesEscaladas(3000, 4000, 1280))
    }

    @Test
    fun nunca_devuelve_un_lado_en_cero() {
        val (ancho, alto) = dimensionesEscaladas(10_000, 1, 1280)
        assertEquals(1280, ancho)
        assertEquals(1, alto)
    }

    @Test
    fun dimensiones_invalidas_se_respetan() {
        assertEquals(0 to 0, dimensionesEscaladas(0, 0, 1280))
        assertEquals(-1 to 500, dimensionesEscaladas(-1, 500, 1280))
    }

    @Test
    fun el_muestreo_reduce_antes_de_decodificar() {
        // 4000x3000 se decodifica a la mitad (2000x1500) y luego se escala a 1280.
        assertEquals(2, factorDeMuestreo(4000, 3000, 1280))
        assertEquals(4, factorDeMuestreo(8000, 6000, 1280))
        assertEquals(1, factorDeMuestreo(1280, 720, 1280))
        assertEquals(1, factorDeMuestreo(640, 480, 1280))
    }
}

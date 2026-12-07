package com.sago.minutas.core.ui.idioma

import org.junit.Assert.assertEquals
import org.junit.Test

class IdiomaAppTest {

    @Test
    fun etiquetas_en_ingles_se_normalizan_a_en() {
        assertEquals(IDIOMA_INGLES, idiomaSoportado("en"))
        assertEquals(IDIOMA_INGLES, idiomaSoportado("en-US"))
        assertEquals(IDIOMA_INGLES, idiomaSoportado("EN-gb"))
    }

    @Test
    fun cualquier_otro_idioma_o_vacio_cae_en_espanol() {
        assertEquals(IDIOMA_ESPANOL, idiomaSoportado("es"))
        assertEquals(IDIOMA_ESPANOL, idiomaSoportado("fr"))
        assertEquals(IDIOMA_ESPANOL, idiomaSoportado(""))
        assertEquals(IDIOMA_ESPANOL, idiomaSoportado(null))
    }
}

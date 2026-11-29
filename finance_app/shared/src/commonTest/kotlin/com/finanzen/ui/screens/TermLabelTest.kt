package com.finanzen.ui.screens

import kotlin.test.Test
import kotlin.test.assertEquals

class TermLabelTest {
    @Test
    fun plazosMenoresAUnAnioNoDicenCeroAnios() {
        // Bug (cacería nov-2026): la lista de simulaciones guardadas mostraba "0 años" para 6 meses.
        assertEquals("1 mes", termLabel(1))
        assertEquals("6 meses", termLabel(6))
        assertEquals("18 meses", termLabel(18))
        assertEquals("1 año", termLabel(12))
        assertEquals("50 años", termLabel(600))
    }
}

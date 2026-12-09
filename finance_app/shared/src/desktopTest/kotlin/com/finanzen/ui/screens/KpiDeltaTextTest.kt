package com.finanzen.ui.screens

import com.finanzen.ui.components.kpiDelta
import com.finanzen.ui.theme.MASKED_AMOUNT
import com.finanzen.ui.theme.MoneyFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** La comparación con el período anterior: en % hasta ±100, en dinero por encima ("+550 %" no dice nada). */
class KpiDeltaTextTest {
    private val fmt = MoneyFormat()

    @Test
    fun hastaCienPorCientoVaEnPorcentaje() {
        val d = kpiDelta(current = 112_00, previous = 100_00, vsLabel = "2025", upIsGood = true)!!
        assertEquals("+12 % vs 2025", deltaText(d, fmt, "COP"))
    }

    @Test
    fun porEncimaDeCienVaEnDinero() {
        val d = kpiDelta(current = 650_00, previous = 100_00, vsLabel = "2025", upIsGood = false)!!
        val text = deltaText(d, fmt, "COP")
        assertTrue(text.endsWith("más que en 2025"), text)
        assertTrue("550" in text, text)
    }

    @Test
    fun gastosSiempreVaEnPorcentaje() {
        val d = kpiDelta(current = 650_00, previous = 100_00, vsLabel = "2025", upIsGood = false)!!
        assertEquals("+550 % vs 2025", deltaText(d, fmt, "COP", alwaysPct = true))
    }

    @Test
    fun conMontosOcultosNoSeFiltraLaCifra() {
        val d = kpiDelta(current = 650_00, previous = 100_00, vsLabel = "2025", upIsGood = true)!!
        assertEquals("$MASKED_AMOUNT más que en 2025", deltaText(d, fmt.copy(masked = true), "COP"))
    }
}

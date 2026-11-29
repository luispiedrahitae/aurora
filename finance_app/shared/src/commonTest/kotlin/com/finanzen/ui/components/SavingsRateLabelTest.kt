package com.finanzen.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

class SavingsRateLabelTest {
    @Test
    fun deficitEnormeSeAcotaParaQueQuepaEnElAnillo() {
        // Bug (cacería nov-2026): ingresos 1.000 y gastos 1.000.000 mostraban "-99900%".
        assertEquals("<-999%", savingsRateLabel(-999f))
        assertEquals("-950%", savingsRateLabel(-9.5f))
        assertEquals("-40%", savingsRateLabel(-0.4f))
        assertEquals("0%", savingsRateLabel(0f))
        assertEquals("25%", savingsRateLabel(0.25f))
        assertEquals("100%", savingsRateLabel(1.5f))
    }
}

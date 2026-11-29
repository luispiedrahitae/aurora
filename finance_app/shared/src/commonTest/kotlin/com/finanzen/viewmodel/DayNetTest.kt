package com.finanzen.viewmodel

import com.finanzen.db.TransactionRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DayNetTest {
    private fun tx(amount: Long, currency: String, kind: String) = TransactionRow(0, 1, 1, amount, currency, 0, "", kind, null, null, null, null)

    @Test
    fun soloCuentaLaMonedaBase() {
        // Bug (cacería nov-2026): el Calendario sumaba 50.000 COP − 20 USD como un solo número.
        val rows = listOf(tx(50_000, "COP", "INCOME"), tx(2_000, "USD", "EXPENSE"), tx(1_000, "COP", "EXPENSE"))
        assertEquals(49_000, dayNetMinor(rows, "COP"))
        assertEquals(-2_000, dayNetMinor(rows, "USD"))
    }

    @Test
    fun transferenciasNoCuentanYSinMovimientosEsNulo() {
        assertNull(dayNetMinor(listOf(tx(9_000, "USD", "TRANSFER")), "USD"))
        assertNull(dayNetMinor(emptyList(), "USD"))
        assertNull(dayNetMinor(listOf(tx(9_000, "EUR", "INCOME")), "USD"))
        assertEquals(0, dayNetMinor(listOf(tx(500, "USD", "INCOME"), tx(500, "USD", "EXPENSE")), "USD"))
    }
}

package com.finanzen.domain

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** Próximo corte/pago de tarjeta (cacería nov-2026: los avisos se reprograman cada arranque). */
class NextDayOfMonthTest {
    @Test
    fun hoyCuentaSiEsElDia() {
        assertEquals(LocalDate(2026, 3, 5), nextDayOfMonth(5, LocalDate(2026, 3, 5)))
    }

    @Test
    fun siYaPasoVaAlMesSiguienteIncluidoCambioDeAnio() {
        assertEquals(LocalDate(2026, 4, 15), nextDayOfMonth(15, LocalDate(2026, 3, 20)))
        assertEquals(LocalDate(2027, 1, 10), nextDayOfMonth(10, LocalDate(2026, 12, 20)))
    }

    @Test
    fun seAcotaAlFinDeMesCorto() {
        assertEquals(LocalDate(2026, 2, 28), nextDayOfMonth(31, LocalDate(2026, 2, 10)))
        assertEquals(LocalDate(2028, 2, 29), nextDayOfMonth(30, LocalDate(2028, 2, 1)))
        assertEquals(LocalDate(2026, 3, 31), nextDayOfMonth(31, LocalDate(2026, 3, 1)))
        // Pasado el día 31 de enero, el siguiente es fin de febrero, no 3 de marzo.
        assertEquals(LocalDate(2026, 2, 28), nextDayOfMonth(31, LocalDate(2026, 2, 1)))
    }
}

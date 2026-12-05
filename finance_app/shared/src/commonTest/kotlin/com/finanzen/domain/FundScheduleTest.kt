package com.finanzen.domain

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FundScheduleTest {
    private fun day(y: Int, m: Int, d: Int): Long = LocalDate(y, m, d).toEpochDays()

    @Test
    fun venceUnMesDespuesDeLaUltimaCuota() {
        val plan = FundSchedule(day(2026, 3, 15), 12, 100_000, 0.08)
        assertEquals(day(2027, 3, 15), plan.maturityEpochDay)
        assertEquals(day(2027, 2, 15), plan.installmentDate(11))
    }

    @Test
    fun inicioEl31DeEneroRecortaEnFebreroYCruzaElAnio() {
        val plan = FundSchedule(day(2026, 12, 31), 2, 50_000, 0.0)
        assertEquals(day(2027, 1, 31), plan.installmentDate(1))
        assertEquals(day(2027, 2, 28), plan.maturityEpochDay)
    }

    @Test
    fun cuotasVencidasRespetanElDiaDelMes() {
        val plan = FundSchedule(day(2026, 1, 31), 12, 100_000, 0.0)
        assertEquals(0, plan.installmentsDue(day(2026, 1, 30)))
        assertEquals(1, plan.installmentsDue(day(2026, 1, 31)))
        assertEquals(1, plan.installmentsDue(day(2026, 2, 27)))
        assertEquals(2, plan.installmentsDue(day(2026, 2, 28)))
        assertEquals(200_000, plan.expectedContributedMinor(day(2026, 3, 1)))
    }

    @Test
    fun despuesDelVencimientoNoEsperaMasDeLasCuotasDelPlan() {
        val plan = FundSchedule(day(2026, 1, 10), 6, 100_000, 0.05)
        assertEquals(6, plan.installmentsDue(day(2030, 1, 1)))
        assertEquals(600_000, plan.expectedContributedMinor(day(2030, 1, 1)))
        assertTrue(plan.isMatured(day(2026, 7, 10)))
        assertFalse(plan.isMatured(day(2026, 7, 9)))
        assertTrue(plan.includes(day(2026, 6, 10)))
        assertFalse(plan.includes(day(2026, 7, 10)))
    }

    @Test
    fun tasaCeroDevuelveLoAportado() {
        assertEquals(1_200_000, FundSchedule(day(2026, 1, 1), 12, 100_000, 0.0).projectedAtMaturityMinor())
    }

    @Test
    fun conTasaPositivaRecibesMasYConNegativaMenos() {
        val start = day(2026, 1, 1)
        assertTrue(FundSchedule(start, 12, 100_000, 0.08).projectedAtMaturityMinor()!! > 1_200_000)
        assertTrue(FundSchedule(start, 12, 100_000, -0.1).projectedAtMaturityMinor()!! < 1_200_000)
    }

    @Test
    fun unaSolaCuotaCreceUnMes() {
        // 12 % EA → (1,12)^(1/12) ≈ 1,009489 en un mes.
        assertEquals(1_009_489, FundSchedule(day(2026, 1, 1), 1, 1_000_000, 0.12).projectedAtMaturityMinor())
    }

    @Test
    fun plazoDe600MesesEsValidoYDe601No() {
        val start = day(2026, 1, 1)
        assertTrue(FundSchedule(start, 600, 10_000, 0.05).validate().isEmpty())
        assertFalse(FundSchedule(start, 601, 10_000, 0.05).validate().isEmpty())
        assertNull(FundSchedule(start, 601, 10_000, 0.05).projectedAtMaturityMinor())
    }

    @Test
    fun tasaFueraDeRangoONaNSeRechaza() {
        val start = day(2026, 1, 1)
        assertFalse(FundSchedule(start, 12, 10_000, Double.NaN).validate().isEmpty())
        assertFalse(FundSchedule(start, 12, 10_000, 2.0).validate().isEmpty())
        assertFalse(FundSchedule(start, 12, 0, 0.05).validate().isEmpty())
    }

    @Test
    fun sinPlazoOTasaNoHayPlan() {
        assertNull(FundSchedule.of(0, null, 1, 0.1))
        assertNull(FundSchedule.of(0, 12, 1, null))
        assertNull(FundSchedule.of(0, 0, 1, 0.1))
        assertEquals(12, FundSchedule.of(0, 12, 1, 0.1)?.termMonths)
    }
}

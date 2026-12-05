package com.finanzen.viewmodel

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.finanzen.data.AccountRepository
import com.finanzen.data.BackupSerializer
import com.finanzen.data.CategoryRepository
import com.finanzen.data.InvestmentRepository
import com.finanzen.data.SettingsRepository
import com.finanzen.data.TransactionRepository
import com.finanzen.data.seedIfEmpty
import com.finanzen.db.FinanzenDb
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Fondos reales a plazo fijo con cuota fija (tipo "Semilla"). */
class InvestmentFixedTermTest {
    private fun day(y: Int, m: Int, d: Int): Long = LocalDate(y, m, d).toEpochDays()

    private class Env {
        val db = FinanzenDb(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { FinanzenDb.Schema.create(it) }).also { seedIfEmpty(it) }
        val accountRepo = AccountRepository(db)
        val accId = accountRepo.add("Ahorros", "SAVINGS", "USD")
        val vm = InvestmentsViewModel(InvestmentRepository(db), accountRepo, TransactionRepository(db), SettingsRepository(db), CategoryRepository(db))
        fun investment() = db.investmentQueries.selectAll().executeAsList().single()
        fun contributionDays(id: Long) = db.transactionQueries.selectAll().executeAsList().filter { it.investmentId == id }.map { it.date }.sorted()
    }

    @Test
    fun guardaPlazoYTasaYSeVuelveMensualElDiaDelInicio() {
        val env = Env()
        // Aunque el formulario mande "no periódico", un plazo fijo siempre es cuota mensual.
        env.vm.addInvestment("Semilla", 50_000, env.accId, periodic = false, frequency = null, intervalCount = null, startEpochDay = day(2020, 1, 31), termMonths = 3, annualRate = 0.095)
        val inv = env.investment()
        assertEquals(3L, inv.termMonths)
        assertEquals(0.095, inv.annualRate)
        assertEquals(1L, inv.periodic)
        assertEquals("MONTHLY", inv.frequency)
        assertEquals(31L, inv.intervalCount)
    }

    @Test
    fun losAportesAutomaticosSeDetienenAlVencer() {
        val env = Env()
        // Plazo de 3 meses en 2020: hoy ya venció, así que el catch-up registra solo las 3 cuotas
        // (31-ene, 29-feb bisiesto, 31-mar) y no las de los años siguientes.
        env.vm.addInvestment("Semilla", 50_000, env.accId, periodic = true, frequency = "MONTHLY", intervalCount = 31, startEpochDay = day(2020, 1, 31), termMonths = 3, annualRate = 0.095)
        val id = env.investment().id
        assertEquals(listOf(day(2020, 1, 31), day(2020, 2, 29), day(2020, 3, 31)), env.contributionDays(id))

        // Abrir de nuevo la pantalla (nuevo ViewModel → catch-up) no agrega más.
        InvestmentsViewModel(InvestmentRepository(env.db), env.accountRepo, TransactionRepository(env.db), SettingsRepository(env.db), CategoryRepository(env.db))
        assertEquals(3, env.contributionDays(id).size)
    }

    @Test
    fun sinPlazoSigueComoAntes() {
        val env = Env()
        env.vm.addInvestment("Fondo", 10_000, env.accId, periodic = false, frequency = null, intervalCount = null, startEpochDay = day(2020, 1, 1))
        val inv = env.investment()
        assertNull(inv.termMonths)
        assertNull(inv.annualRate)
        assertEquals(0L, inv.periodic)
        assertEquals(1, env.contributionDays(inv.id).size)
    }

    @Test
    fun editarQuitaOPoneElPlazo() {
        val env = Env()
        env.vm.addInvestment("Semilla", 50_000, env.accId, periodic = true, frequency = "MONTHLY", intervalCount = 31, startEpochDay = day(2020, 1, 31), termMonths = 3, annualRate = 0.095)
        val id = env.investment().id
        env.vm.updateInvestment(id, "Semilla 2", 60_000, env.accId, periodic = true, frequency = "MONTHLY", intervalCount = 31, termMonths = 6, annualRate = 0.1)
        assertEquals(6L, env.investment().termMonths)
        assertEquals(0.1, env.investment().annualRate)
        env.vm.updateInvestment(id, "Semilla 2", 60_000, env.accId, periodic = true, frequency = "MONTHLY", intervalCount = 31)
        assertNull(env.investment().termMonths)
        assertNull(env.investment().annualRate)
    }

    @Test
    fun laCopiaDeSeguridadConservaElPlazo() {
        val env = Env()
        env.vm.addInvestment("Semilla", 50_000, env.accId, periodic = true, frequency = "MONTHLY", intervalCount = 31, startEpochDay = day(2020, 1, 31), termMonths = 3, annualRate = 0.095)
        val json = BackupSerializer.toJson(BackupSerializer.snapshotOf(env.db, 0))
        BackupSerializer.restore(env.db, BackupSerializer.fromJson(json))
        val restored = env.investment()
        assertEquals(3L, restored.termMonths)
        assertEquals(0.095, restored.annualRate)
        assertNotNull(InvestmentsViewModel.scheduleOf(restored))
    }
}

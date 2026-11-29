package com.finanzen.viewmodel

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.finanzen.data.AccountRepository
import com.finanzen.data.CategoryRepository
import com.finanzen.data.InvestmentRepository
import com.finanzen.data.SettingsRepository
import com.finanzen.data.TransactionRepository
import com.finanzen.data.seedIfEmpty
import com.finanzen.db.FinanzenDb
import kotlin.test.Test
import kotlin.test.assertEquals

class InvestmentContributeTest {
    @Test
    fun aporteSaleDeLaCuentaElegidaSoloSiEsDeLaMismaMoneda() {
        val db = FinanzenDb(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { FinanzenDb.Schema.create(it) })
        seedIfEmpty(db)
        val accountRepo = AccountRepository(db)
        val fondoAcc = accountRepo.add("Ahorros", "SAVINGS", "USD")
        val otraAcc = accountRepo.add("Nómina", "CHECKING", "USD")
        val euroAcc = accountRepo.add("Euros", "SAVINGS", "EUR")
        val vm = InvestmentsViewModel(InvestmentRepository(db), accountRepo, TransactionRepository(db), SettingsRepository(db), CategoryRepository(db))
        vm.addInvestment("Fondo", 10_000, fondoAcc, periodic = false, frequency = null, intervalCount = null, startEpochDay = 20_000)
        val invId = db.investmentQueries.selectAll().executeAsList().single().id

        vm.contribute(invId, 5_000, accountId = otraAcc)
        vm.contribute(invId, 5_000, accountId = euroAcc) // otra moneda: cae a la cuenta del fondo

        val aportes = db.transactionQueries.selectAll().executeAsList().filter { it.investmentId == invId }
        assertEquals(listOf(fondoAcc, otraAcc, fondoAcc).sorted(), aportes.map { it.accountId }.sorted())
        assertEquals(setOf("Aporte: Fondo"), aportes.map { it.note }.toSet())
    }

    @Test
    fun cerrarConLaCuentaBorradaIgualRegistraElRetiroFinal() {
        // Bug (cacería nov-2026): si la cuenta del fondo ya no existía, withdraw() no hacía nada y el
        // cierre guardaba un rendimiento de −10.000 en vez de +2.000.
        val db = FinanzenDb(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { FinanzenDb.Schema.create(it) })
        seedIfEmpty(db)
        val accountRepo = AccountRepository(db)
        val fondoAcc = accountRepo.add("Ahorros", "SAVINGS", "USD")
        accountRepo.add("Otra", "SAVINGS", "USD")
        val vm = InvestmentsViewModel(InvestmentRepository(db), accountRepo, TransactionRepository(db), SettingsRepository(db), CategoryRepository(db))
        vm.addInvestment("Fondo", 10_000, fondoAcc, periodic = false, frequency = null, intervalCount = null, startEpochDay = 20_000)
        val invId = db.investmentQueries.selectAll().executeAsList().single().id
        db.investmentQueries.clearAccount(fondoAcc) // como al borrar la cuenta

        vm.closeInvestment(invId, 12_000, closedDate = 20_100)

        val retiro = db.transactionQueries.selectAll().executeAsList().single { it.investmentId == invId && it.kind == "INCOME" }
        assertEquals(12_000, retiro.amountMinor)
        assertEquals(20_100, retiro.date) // el retiro final lleva la fecha de cierre
        assertEquals(2_000, db.investmentQueries.selectById(invId).executeAsOne().yieldMinor)
    }
}

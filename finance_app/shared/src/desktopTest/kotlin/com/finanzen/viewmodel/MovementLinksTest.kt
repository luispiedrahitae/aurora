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
import kotlin.test.assertTrue

/**
 * Bug (dic-2026): "Inversiones" aparecía en Gastos por categoría. Un aporte que pierde su fondo
 * (investmentId = null) vuelve a contar como gasto. Pasaba al editar el movimiento y al borrar el
 * fondo desde su formulario.
 */
class MovementLinksTest {
    private val db = FinanzenDb(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { FinanzenDb.Schema.create(it) })
    private val accountRepo = AccountRepository(db)
    private val txRepo = TransactionRepository(db)
    private val vm: InvestmentsViewModel
    private val account: Long
    private val fund: Long

    init {
        seedIfEmpty(db)
        account = accountRepo.add("Ahorros", "SAVINGS", "USD")
        vm = InvestmentsViewModel(InvestmentRepository(db), accountRepo, txRepo, SettingsRepository(db), CategoryRepository(db))
        vm.addInvestment("Fondo", 10_000, account, periodic = false, frequency = null, intervalCount = null, startEpochDay = 20_000)
        fund = db.investmentQueries.selectAll().executeAsList().single().id
    }

    @Test
    fun editarUnAporteNoLoSacaDeSuFondo() {
        vm.contribute(fund, 5_000, accountId = account)
        val aporte = db.transactionQueries.selectAll().executeAsList().first { it.investmentId == fund && it.amountMinor == 5_000L }

        txRepo.update(aporte.id, account, aporte.categoryId, 6_000, "USD", aporte.date, aporte.note, "EXPENSE")

        val edited = txRepo.byId(aporte.id)!!
        assertEquals(fund, edited.investmentId)
        assertEquals(6_000, edited.amountMinor)
    }

    @Test
    fun cambiarElTipoSiSueltaElVinculo() {
        vm.contribute(fund, 5_000, accountId = account)
        val aporte = db.transactionQueries.selectAll().executeAsList().first { it.investmentId == fund && it.amountMinor == 5_000L }
        val incomeCat = db.categoryQueries.selectByKind("INCOME").executeAsList().first().id

        txRepo.update(aporte.id, account, incomeCat, 5_000, "USD", aporte.date, "", "INCOME")

        assertEquals(null, txRepo.byId(aporte.id)!!.investmentId)
    }

    @Test
    fun borrarElFondoBorraSusAportes() {
        vm.contribute(fund, 5_000, accountId = account)

        vm.deleteInvestment(fund)

        val leftovers = db.transactionQueries.selectAll().executeAsList()
            .filter { it.kind == "EXPENSE" && it.note.startsWith("Aporte:") }
        assertTrue(leftovers.isEmpty(), "Quedaron aportes sin fondo: $leftovers")
    }
}

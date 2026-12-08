package com.finanzen.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.finanzen.db.FinanzenDb
import com.finanzen.ui.format.PeriodMode
import com.finanzen.viewmodel.AccountsViewModel
import com.finanzen.viewmodel.DashboardData
import com.finanzen.viewmodel.DashboardViewModel
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Instalación nueva + "Cargar datos de ejemplo" + un segundo arranque: las migraciones de una sola vez
 * no borran nada de lo cargado, y con esos 48 meses de datos el Resumen cuadra en cada mes y cada año.
 */
class DemoDataCloseTest {
    private val today = LocalDate(2026, 12, 7)
    private val firstMonth = LocalDate(2023, 1, 1)

    private fun freshInstallWithDemoData(): FinanzenDb {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        FinanzenDb.Schema.create(driver)
        val db = FinanzenDb(driver)
        // Primer arranque, como en AppModule.kt.
        seedIfEmpty(db)
        cleanupLeakedDemoData(db)
        loadDemoData(db, today)
        return db
    }

    private fun FinanzenDb.compute(mode: PeriodMode, month: LocalDate, year: Int): DashboardData = DashboardViewModel.computeDashboard(
        txs = transactionQueries.selectAll().executeAsList(),
        accounts = accountQueries.selectAll().executeAsList(),
        cats = categoryQueries.selectAll().executeAsList(),
        subscriptions = subscriptionQueries.selectAll().executeAsList(),
        investments = investmentQueries.selectAll().executeAsList(),
        mode = mode,
        month = month,
        year = year,
        baseCurrency = accountQueries.selectAll().executeAsList().first().currency,
        today = today,
    )

    /** Cambio real de todas las cuentas entre [from] (incluido) y [until] (excluido). */
    private fun FinanzenDb.realChange(from: LocalDate, until: LocalDate): Long {
        val accounts = accountQueries.selectAll().executeAsList()
        val txs = transactionQueries.selectAll().executeAsList()
        val before = AccountsViewModel.computeBalances(accounts, txs.filter { it.date < from.toEpochDays() }).values.sum()
        val after = AccountsViewModel.computeBalances(accounts, txs.filter { it.date < until.toEpochDays() }).values.sum()
        return after - before
    }

    private fun DashboardData.closing() = periodIncomeMinor - periodExpenseMinor - toFundsMinor + fromFundsMinor + adjustmentsMinor

    private fun months(): List<LocalDate> = generateSequence(firstMonth) { it.plus(DatePeriod(months = 1)) }.takeWhile { it <= today }.toList()

    @Test
    fun unSegundoArranqueNoBorraNadaDeLosDatosDeEjemplo() {
        val db = freshInstallWithDemoData()
        val txCount = db.transactionQueries.selectAll().executeAsList().size

        seedIfEmpty(db)
        cleanupLeakedDemoData(db)

        assertEquals(txCount, db.transactionQueries.selectAll().executeAsList().size)
        assertTrue(db.subscriptionQueries.selectAll().executeAsList().any { it.name == "Streaming Plus" })
        val funds = db.investmentQueries.selectAll().executeAsList().map { it.name }
        assertTrue("Fondo indexado" in funds && "Semilla" in funds, "fondos: $funds")
        assertTrue(db.installmentPlanQueries.selectAll().executeAsList().any { it.description == "Electrodoméstico" })
        assertTrue(db.transactionQueries.selectAll().executeAsList().any { it.investmentId != null })
    }

    @Test
    fun cadaMesCuadraConElCambioRealDeLasCuentas() {
        val db = freshInstallWithDemoData()
        months().forEach { month ->
            val data = db.compute(PeriodMode.MONTH, month, month.year)
            val real = db.realChange(month, month.plus(DatePeriod(months = 1)))
            assertEquals(real, data.accountsChangeMinor, "cambio real de $month")
            assertEquals(data.accountsChangeMinor, data.closing(), "cierre de $month")
            assertEquals(data.periodExpenseMinor, data.categoryBreakdown.sumOf { it.amountMinor }, "gastos por categoría de $month")
            assertTrue(data.categoryBreakdown.none { it.name == "Inversiones" }, "Inversiones en gastos de $month")
        }
    }

    @Test
    fun cadaAnioCuadraYEsLaSumaDeSusMeses() {
        val db = freshInstallWithDemoData()
        for (year in firstMonth.year..today.year) {
            val data = db.compute(PeriodMode.YEAR, LocalDate(year, 1, 1), year)
            assertEquals(db.realChange(LocalDate(year, 1, 1), LocalDate(year + 1, 1, 1)), data.accountsChangeMinor, "cambio real de $year")
            assertEquals(data.accountsChangeMinor, data.closing(), "cierre de $year")
            val monthsSum = months().filter { it.year == year }.sumOf { db.compute(PeriodMode.MONTH, it, year).accountsChangeMinor }
            assertEquals(data.accountsChangeMinor, monthsSum, "meses de $year")
        }
    }

    @Test
    fun saldoYPatrimonioCuadranConLasCuentas() {
        val db = freshInstallWithDemoData()
        val data = db.compute(PeriodMode.YEAR, LocalDate(today.year, 1, 1), today.year)
        val accounts = db.accountQueries.selectAll().executeAsList()
        val balances = AccountsViewModel.computeBalances(accounts, db.transactionQueries.selectAll().executeAsList())
        // "Tu saldo" son las cuentas de dinero; las tarjetas van aparte en "Debes".
        val cards = accounts.filter { it.type == "CREDIT" }.map { it.id }.toSet()

        assertEquals(balances.filterKeys { it !in cards }.values.sum(), data.totalBalanceMinor)
        assertEquals(-balances.filterKeys { it in cards }.values.sum(), data.cardDebtMinor)
        assertEquals(data.accounts.filter { it.type != "CREDIT" }.sumOf { it.balanceMinor }, data.totalBalanceMinor)
        assertEquals(data.totalBalanceMinor + data.fundsMinor - data.cardDebtMinor, data.netWorthMinor)
        assertTrue(data.fundsMinor > 0 && data.cardDebtMinor > 0, "fondos ${data.fundsMinor}, deuda ${data.cardDebtMinor}")
    }

    @Test
    fun ningunGastoSueltoCaeEnCategoriasDeSistema() {
        val db = freshInstallWithDemoData()
        val cats = db.categoryQueries.selectAll().executeAsList()
        val topName = cats.associate { c -> c.id to (c.parentId?.let { p -> cats.first { it.id == p }.name } ?: c.name) }
        val expenses = db.transactionQueries.selectAll().executeAsList().filter { it.kind == "EXPENSE" }

        assertTrue(expenses.none { topName[it.categoryId] == "Inversiones" && it.investmentId == null })
        assertTrue(expenses.none { topName[it.categoryId] == "Suscripciones" && it.subscriptionId == null })
    }
}

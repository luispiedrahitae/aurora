package com.finanzen.viewmodel

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.finanzen.data.seedIfEmpty
import com.finanzen.db.FinanzenDb
import com.finanzen.ui.format.PeriodMode
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Cierre del mes (decisión 1 de docs/UX_REVIEW_2026-12.md): los aportes y retiros de fondos no son
 * ingresos ni gastos, pero el mes tiene que cuadrar:
 * Ingresos − Gastos − A tus fondos + De tus fondos = Cambio en tus cuentas (tarjetas incluidas).
 */
class MonthCloseTest {
    private val month = LocalDate(2026, 11, 1)
    private val day = LocalDate(2026, 11, 10).toEpochDays()

    private class Fixture(val db: FinanzenDb, val cash: Long, val card: Long, val fund: Long, val expenseCat: Long, val incomeCat: Long, val currency: String)

    private fun fixture(): Fixture {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        FinanzenDb.Schema.create(driver)
        val db = FinanzenDb(driver)
        seedIfEmpty(db)
        val currency = db.currencyQueries.selectAll().executeAsList().first().code
        db.accountQueries.insert("Billetera", "CASH", currency, 50_000, 0, 0)
        db.accountQueries.insert("Visa", "CREDIT", currency, 0, 0, 0)
        val accounts = db.accountQueries.selectAll().executeAsList()
        val expenseCat = db.categoryQueries.selectByKind("EXPENSE").executeAsList().first { it.parentId != null }.id
        val incomeCat = db.categoryQueries.selectByKind("INCOME").executeAsList().first().id
        db.investmentQueries.insertFull("CDT", 1_000, currency, null, expenseCat, 0, null, null, null, day, "OPEN", null, null, null, null, null)
        val fund = db.investmentQueries.selectAll().executeAsList().single().id
        return Fixture(db, accounts.first { it.name == "Billetera" }.id, accounts.first { it.name == "Visa" }.id, fund, expenseCat, incomeCat, currency)
    }

    private fun Fixture.tx(account: Long, amount: Long, kind: String, investment: Long? = null, category: Long = if (kind == "INCOME") incomeCat else expenseCat) {
        db.transactionQueries.insert(account, category, amount, currency, day, "", kind, null, null, investment, null)
    }

    private fun Fixture.compute() = DashboardViewModel.computeDashboard(
        txs = db.transactionQueries.selectAll().executeAsList(),
        accounts = db.accountQueries.selectAll().executeAsList(),
        cats = db.categoryQueries.selectAll().executeAsList(),
        investments = db.investmentQueries.selectAll().executeAsList(),
        mode = PeriodMode.MONTH,
        month = month,
        year = month.year,
        baseCurrency = currency,
        today = LocalDate(2026, 11, 30),
    )

    /** Cambio real del saldo de todas las cuentas (tarjetas incluidas) dentro del mes. */
    private fun Fixture.realAccountsChange(): Long {
        val accounts = db.accountQueries.selectAll().executeAsList()
        val txs = db.transactionQueries.selectAll().executeAsList()
        val start = month.toEpochDays()
        val end = LocalDate(2026, 12, 1).toEpochDays()
        val before = AccountsViewModel.computeBalances(accounts, txs.filter { it.date < start }).values.sum()
        val after = AccountsViewModel.computeBalances(accounts, txs.filter { it.date < end }).values.sum()
        return after - before
    }

    @Test
    fun aportesYRetirosNoSonIngresoNiGasto() {
        val f = fixture()
        f.tx(f.cash, 10_000, "INCOME")
        f.tx(f.cash, 3_000, "EXPENSE")
        f.tx(f.cash, 2_000, "EXPENSE", investment = f.fund)
        f.tx(f.cash, 500, "INCOME", investment = f.fund)

        val data = f.compute()

        assertEquals(10_000, data.periodIncomeMinor)
        assertEquals(3_000, data.periodExpenseMinor)
        assertEquals(2_000, data.toFundsMinor)
        assertEquals(500, data.fromFundsMinor)
    }

    @Test
    fun elCierreCuadraConElCambioDeLasCuentas() {
        val f = fixture()
        f.tx(f.cash, 10_000, "INCOME")
        f.tx(f.cash, 3_000, "EXPENSE")
        f.tx(f.card, 4_000, "EXPENSE")
        f.tx(f.cash, 2_000, "EXPENSE", investment = f.fund)
        // Aporte pagado con tarjeta: sube la deuda, pero no es un gasto.
        f.tx(f.card, 1_500, "EXPENSE", investment = f.fund)
        f.tx(f.cash, 500, "INCOME", investment = f.fund)

        val data = f.compute()
        val closing = data.periodIncomeMinor - data.periodExpenseMinor - data.toFundsMinor + data.fromFundsMinor

        assertEquals(10_000 - 7_000 - 3_500 + 500, closing)
        assertEquals(f.realAccountsChange(), closing)
        assertEquals(closing, data.accountsChangeMinor)
    }

    @Test
    fun losAjustesDeSaldoTambienCuadranElCierre() {
        val f = fixture()
        f.tx(f.cash, 10_000, "INCOME")
        f.tx(f.cash, 3_000, "EXPENSE")
        // Los ajustes se guardan con signo: uno sube el saldo y otro lo baja.
        f.tx(f.cash, 700, "ADJUSTMENT")
        f.tx(f.card, -250, "ADJUSTMENT")

        val data = f.compute()
        val closing = data.periodIncomeMinor - data.periodExpenseMinor - data.toFundsMinor + data.fromFundsMinor + data.adjustmentsMinor

        assertEquals(450, data.adjustmentsMinor)
        assertEquals(f.realAccountsChange(), closing)
        assertEquals(closing, data.accountsChangeMinor)
    }

    @Test
    fun elPatrimonioSumaCuentasFondosAbiertosYRestaTarjetas() {
        val f = fixture()
        f.tx(f.card, 4_000, "EXPENSE")
        f.tx(f.cash, 2_000, "EXPENSE", investment = f.fund)
        f.tx(f.cash, 500, "INCOME", investment = f.fund)
        // Un fondo cerrado ya no guarda dinero: sus aportes no cuentan en "En fondos".
        f.db.investmentQueries.insertFull("Cerrado", 0, f.currency, null, f.expenseCat, 0, null, null, null, day, "CLOSED", 900, day, -100, null, null)
        val closed = f.db.investmentQueries.selectAll().executeAsList().first { it.name == "Cerrado" }.id
        f.tx(f.cash, 1_000, "EXPENSE", investment = closed)
        f.tx(f.cash, 900, "INCOME", investment = closed)

        val data = f.compute()

        assertEquals(50_000 - 2_000 + 500 - 1_000 + 900, data.cashMinor)
        assertEquals(1_500, data.fundsMinor)
        assertEquals(4_000, data.cardDebtMinor)
        assertEquals(data.cashMinor + data.fundsMinor - data.cardDebtMinor, data.netWorthMinor)
    }

    @Test
    fun losAportesNoAparecenEnElGastoPorCategoria() {
        val f = fixture()
        f.tx(f.cash, 3_000, "EXPENSE")
        f.tx(f.cash, 2_000, "EXPENSE", investment = f.fund)

        val data = f.compute()

        assertEquals(3_000, data.categoryBreakdown.sumOf { it.amountMinor })
        assertTrue(data.frequent.none { it.amountMinor == 2_000L })
    }

    @Test
    fun tendenciasNoCuentanLosAportesComoGasto() {
        val f = fixture()
        f.tx(f.cash, 3_000, "EXPENSE")
        f.tx(f.cash, 2_000, "EXPENSE", investment = f.fund)

        val trends = computeTrends(
            f.db.transactionQueries.selectAll().executeAsList(),
            f.db.categoryQueries.selectAll().executeAsList(),
            f.currency,
            TrendGrouping.DAY,
            month,
            LocalDate(2026, 11, 30),
        )

        assertEquals(3_000, trends.split.totalMinor)
        assertEquals(3_000, trends.categories.sumOf { it.amountMinor })
    }

    @Test
    fun losAportesNoConsumenPresupuesto() {
        val f = fixture()
        f.tx(f.cash, 2_000, "EXPENSE", investment = f.fund)
        val periodMonth = (month.year * 100 + 11).toLong()
        f.db.budgetQueries.upsert(f.expenseCat, periodMonth, 10_000)

        val budgets = BudgetsViewModel.computeBudgets(
            f.db.budgetQueries.selectAll().executeAsList(),
            f.db.categoryQueries.selectAll().executeAsList(),
            f.db.transactionQueries.selectAll().executeAsList(),
            periodMonth,
            f.currency,
        )

        assertEquals(0, budgets.rows.sumOf { it.spentMinor })
    }
}

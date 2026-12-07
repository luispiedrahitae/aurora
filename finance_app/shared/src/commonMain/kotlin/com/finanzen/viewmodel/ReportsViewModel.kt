package com.finanzen.viewmodel

import androidx.lifecycle.ViewModel
import com.finanzen.data.AccountRepository
import com.finanzen.data.BudgetSummaryRow
import com.finanzen.data.CategoryRepository
import com.finanzen.data.InvestmentRepository
import com.finanzen.data.ReportBuilder
import com.finanzen.data.SettingsRepository
import com.finanzen.data.SubscriptionRepository
import com.finanzen.db.Budget
import com.finanzen.db.Category
import com.finanzen.db.FinanzenDb
import com.finanzen.db.TransactionRow
import com.finanzen.platform.ReportExporter
import com.finanzen.ui.format.PeriodMode
import com.finanzen.ui.format.formatMesAnio
import com.finanzen.ui.format.monthPeriod
import com.finanzen.ui.format.periodOfEpochDay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.todayIn
import kotlin.time.Clock

data class ExportStatus(val message: String, val isError: Boolean)

/**
 * Traduce el resultado crudo de las plataformas ("error: <excepción>", "stub: …", una ruta) a un
 * mensaje para el usuario: nunca mostrar texto de excepción ni la palabra "stub".
 */
internal fun exportStatusOf(result: String): ExportStatus = when {
    result.startsWith("error") -> ExportStatus("No se pudo guardar el archivo. Revisa el espacio disponible e inténtalo de nuevo.", isError = true)
    result.startsWith("stub") -> ExportStatus("Aún no disponible en esta plataforma.", isError = true)
    result.startsWith("Guardado") -> ExportStatus(result, isError = false)
    else -> ExportStatus("Guardado en $result", isError = false)
}

/**
 * Exportación de reportes (CSV/PDF), filtrada por mes o año. La agregación de presupuestos/
 * patrimonio/inversiones reutiliza [BudgetsViewModel.computeBudgets] y
 * [DashboardViewModel.computeMonthlyNetWorth] tal cual — nada se recalcula aquí.
 */
class ReportsViewModel(
    private val db: FinanzenDb,
    private val accountRepo: AccountRepository,
    private val categoryRepo: CategoryRepository,
    private val investRepo: InvestmentRepository,
    private val subscriptionRepo: SubscriptionRepository,
    private val exporter: ReportExporter,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {

    private val _mode = MutableStateFlow(PeriodMode.MONTH)
    val mode: StateFlow<PeriodMode> = _mode.asStateFlow()

    private val _month = MutableStateFlow(
        run {
            val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
            LocalDate(today.year, today.month, 1)
        },
    )
    val month: StateFlow<LocalDate> = _month.asStateFlow()

    private val _year = MutableStateFlow(Clock.System.todayIn(TimeZone.currentSystemDefault()).year)
    val year: StateFlow<Int> = _year.asStateFlow()

    private val _status = MutableStateFlow<ExportStatus?>(null)
    val status: StateFlow<ExportStatus?> = _status.asStateFlow()

    fun setMode(mode: PeriodMode) {
        _mode.value = mode
    }

    fun setMonth(month: LocalDate) {
        _month.value = month
    }

    fun setYear(year: Int) {
        _year.value = year
    }

    /** Etiqueta legible del periodo activo (encabezado del PDF, subtítulos de las tarjetas). */
    fun periodLabel(): String = when (_mode.value) {
        PeriodMode.MONTH -> formatMesAnio(_month.value)
        PeriodMode.YEAR -> _year.value.toString()
    }

    fun exportTransactionsCsv() {
        val allTxs = db.transactionQueries.selectAll().executeAsList()
        val rows = filterByPeriod(allTxs, _mode.value, _month.value, _year.value)
        val cats = db.categoryQueries.selectAll().executeAsList()
        val accs = accountRepo.allIncludingArchived().associate { it.id to it.name }
        val csv = ReportBuilder.transactionsCsv(rows, cats, accs, subscriptionRepo.all(), investRepo.all(), currencyDecimals())
        val result = exporter.saveCsv("finanzen-movimientos-${periodSuffix()}", csv)
        _status.value = exportStatusOf(result)
    }

    fun exportPeriodSummaryPdf() {
        val allTxs = db.transactionQueries.selectAll().executeAsList()
        // Siempre la moneda base: antes se tomaba la de la primera fila (o "USD" sin filas) y se
        // sumaban todas las monedas juntas. Mismo criterio que el Resumen.
        val currency = settingsRepo.baseCurrency()
        // Aportes y retiros de fondos no son ingreso ni gasto (cierre del mes, como el Resumen): el
        // balance y los presupuestos van sin ellos; los fondos tienen su propia sección.
        val ownTxs = allTxs.filter { it.investmentId == null }
        val rows = filterByPeriod(ownTxs, _mode.value, _month.value, _year.value).filter { it.currency == currency }
        val categories = db.categoryQueries.selectAll().executeAsList()

        val budgets = db.budgetQueries.selectAll().executeAsList()
        val budgetRows = aggregateBudgets(budgets, categories, ownTxs, _mode.value, _month.value, _year.value, currency)

        val netWorthAccounts = accountRepo.all().filter { it.currency == currency }
        val netWorthAccountIds = netWorthAccounts.map { it.id }.toSet()
        val netWorthTxs = allTxs.filter { it.accountId in netWorthAccountIds }
        val netWorthByMonth = DashboardViewModel.computeMonthlyNetWorth(netWorthAccounts, netWorthTxs, periodYear())
        val netWorthMinor = when (_mode.value) {
            PeriodMode.MONTH -> netWorthByMonth.getOrNull(_month.value.month.number - 1)?.netWorthMinor ?: 0L
            PeriodMode.YEAR -> netWorthByMonth.lastOrNull()?.netWorthMinor ?: 0L
        }

        val lines = ReportBuilder.periodSummaryPdfLines(
            periodLabel = periodLabel(),
            rows = rows,
            categories = categories,
            currency = currency,
            budgetRows = budgetRows,
            netWorthMinor = netWorthMinor,
            openInvestments = investRepo.openNow(),
            subscriptions = subscriptionRepo.all(),
            investments = investRepo.all(),
            currencyDecimals = currencyDecimals(),
            investedMinorById = investedByInvestment(allTxs),
        )
        val result = exporter.savePdf("finanzen-resumen-${periodSuffix()}", lines)
        _status.value = exportStatusOf(result)
    }

    private fun currencyDecimals(): Map<String, Int> = db.currencyQueries.selectAll().executeAsList().associate { it.code to it.decimals.toInt() }

    fun clearStatus() {
        _status.value = null
    }

    private fun periodYear(): Int = when (_mode.value) {
        PeriodMode.MONTH -> _month.value.year
        PeriodMode.YEAR -> _year.value
    }

    private fun periodSuffix(): String = when (_mode.value) {
        PeriodMode.MONTH -> monthPeriod(_month.value).toString()
        PeriodMode.YEAR -> _year.value.toString()
    }

    companion object {
        /** Filtra transacciones al mes o año activo. */
        internal fun filterByPeriod(rows: List<TransactionRow>, mode: PeriodMode, month: LocalDate, year: Int): List<TransactionRow> = when (mode) {
            PeriodMode.MONTH -> rows.filter { periodOfEpochDay(it.date) == monthPeriod(month) }
            PeriodMode.YEAR -> rows.filter { periodOfEpochDay(it.date) / 100 == year.toLong() }
        }

        /** Lo invertido en cada fondo según su historial: aportado − retirado, nunca negativo. */
        internal fun investedByInvestment(allTxs: List<TransactionRow>): Map<Long, Long> = InvestmentsViewModel.groupByInvestment(allTxs)
            .mapValues { (_, txs) -> InvestmentsViewModel.fundTotals(txs).let { (it.contributedMinor - it.withdrawnMinor).coerceAtLeast(0) } }

        /** Une los presupuestos mes a mes (uno solo en modo Mensual, los 12 sumados en modo Anual)
         * por categoría — [BudgetsViewModel.computeBudgets] no cambia, solo se llama varias veces. */
        internal fun aggregateBudgets(
            budgets: List<Budget>,
            cats: List<Category>,
            allTxs: List<TransactionRow>,
            mode: PeriodMode,
            month: LocalDate,
            year: Int,
            currency: String,
        ): List<BudgetSummaryRow> {
            val periods = when (mode) {
                PeriodMode.MONTH -> listOf(monthPeriod(month))
                PeriodMode.YEAR -> (1..12).map { year * 100L + it }
            }
            val totals = LinkedHashMap<Long, BudgetSummaryRow>()
            periods.forEach { period ->
                BudgetsViewModel.computeBudgets(budgets, cats, allTxs, period, currency).rows.forEach { row ->
                    val existing = totals[row.categoryId]
                    totals[row.categoryId] = BudgetSummaryRow(
                        categoryName = row.categoryName,
                        parentName = row.parentName,
                        limitMinor = (existing?.limitMinor ?: 0L) + row.limitMinor,
                        spentMinor = (existing?.spentMinor ?: 0L) + row.spentMinor,
                    )
                }
            }
            return totals.values.sortedByDescending { it.spentMinor }
        }
    }
}

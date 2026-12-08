package com.finanzen.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finanzen.data.AccountRepository
import com.finanzen.data.CURRENCY_LOCALE_INFO
import com.finanzen.data.CategoryRepository
import com.finanzen.data.CurrencyLocaleInfo
import com.finanzen.data.DEFAULT_LOCALE_INFO
import com.finanzen.data.InvestmentRepository
import com.finanzen.data.SettingsRepository
import com.finanzen.data.SubscriptionRepository
import com.finanzen.data.TransactionRepository
import com.finanzen.db.Account
import com.finanzen.db.Category
import com.finanzen.db.Investment
import com.finanzen.db.Subscription
import com.finanzen.db.TransactionRow
import com.finanzen.domain.RecurrenceSchedule
import com.finanzen.domain.SpendingAnalytics
import com.finanzen.domain.daysInMonth
import com.finanzen.ui.format.PeriodMode
import com.finanzen.ui.format.formatDiaMes
import com.finanzen.ui.format.mesCorto
import com.finanzen.ui.format.monthPeriod
import com.finanzen.ui.format.periodOfEpochDay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlin.time.Clock

data class DashboardData(
    val totalBalanceMinor: Long,
    val periodIncomeMinor: Long,
    val periodExpenseMinor: Long,
    val currency: String,
    val netMinor: Long,
    val savingsRate: Float,
    val accounts: List<AccountBar>,
    val netWorthTrend: List<MonthNetWorth>,
    val incomeExpenseTrend: List<TrendPoint>,
    val subscriptionCostMinor: Long,
    val categoryBreakdown: List<CategorySpend>,
    val frequent: List<FrequentExpense>,
    // Totales del periodo anterior (mes o año, según el modo activo), para los deltas "vs
    // anterior" de los KPI. Con default para no romper los constructores posicionales existentes
    // (estado inicial y tests).
    val prevPeriodIncomeMinor: Long = 0,
    val prevPeriodExpenseMinor: Long = 0,
    // Gasto proyectado a fin de mes (regla de tres sobre los días transcurridos); solo se calcula
    // en modo MONTH cuando el mes seleccionado es el mes en curso, null en cualquier otro caso.
    val projectedExpenseMinor: Long? = null,
    // Cierre del mes: aportes y retiros de fondos van aparte (no son ingreso ni gasto) y
    // ingresos − gastos − aportes + retiros + ajustes de saldo = cambio en las cuentas, tarjetas incluidas.
    val toFundsMinor: Long = 0,
    val fromFundsMinor: Long = 0,
    // Ajustes de saldo del periodo, con signo: no son ingreso ni gasto, pero sí mueven las cuentas.
    val adjustmentsMinor: Long = 0,
    val accountsChangeMinor: Long = 0,
    // Patrimonio = en cuentas + en fondos abiertos − deuda de tarjetas (deuda en positivo).
    val cashMinor: Long = 0,
    val fundsMinor: Long = 0,
    val cardDebtMinor: Long = 0,
    val netWorthMinor: Long = 0,
)

/** Una cuenta con su saldo actual, para la fila de barras del inicio. */
data class AccountBar(val name: String, val type: String, val balanceMinor: Long)

/** Un punto del gráfico de patrimonio neto: etiqueta corta + monto acumulado a esa fecha. Se
 * reutiliza tal cual para ambos modos — un punto por mes (modo AÑO) o un punto por día (modo MES,
 * ver [DashboardViewModel.computeDailyNetWorth]) — el tipo ya era genérico (label + valor), solo
 * el nombre viene del uso original mensual. */
data class MonthNetWorth(val label: String, val netWorthMinor: Long)

/** Un punto (día o mes, según el modo) del gráfico de ingresos/gastos: [axisLabel] es la etiqueta
 * corta del eje X ("15" en modo mes, "Jul" en modo año); [label] es la etiqueta completa que se
 * muestra como titular al seleccionar la columna ("15 jul" en modo mes, "Jul" en modo año). */
data class TrendPoint(val label: String, val axisLabel: String, val incomeMinor: Long, val expenseMinor: Long)

data class CategorySlice(val name: String, val amountMinor: Long, val pct: Float, val color: Long = 0L)

/** Categoría de gasto ordenada por frecuencia (gasto hormiga). [amountMinor] es el total acumulado
 * de esos movimientos — la frecuencia dice qué compras seguido; el monto dice cuánto suma, que es
 * lo que habilita la decisión. Solo incluye movimientos etiquetados con una subcategoría real
 * (categoría con parentId); [name] es la categoría padre y [subcategoryName] la subcategoría —
 * ver [DashboardViewModel.computeFrequentExpenses]. */
data class FrequentExpense(val name: String, val count: Int, val amountMinor: Long, val subcategoryName: String? = null)

/** Gasto total de una categoría padre en el periodo, con su desglose por subcategoría (vacío si
 * ninguna transacción de esta categoría está etiquetada con una subcategoría). [pct] es relativo
 * al total del periodo; el [pct] de cada [CategorySlice] en [subcategories] es relativo al total
 * de esta categoría, no al del periodo completo. */
data class CategorySpend(val name: String, val amountMinor: Long, val pct: Float, val color: Long, val subcategories: List<CategorySlice>)

/**
 * Pantalla de inicio ("Resumen"): balance general (saldos iniciales + ingresos − gastos de todo el
 * histórico, sin acotar al periodo), ingreso/gasto/tasa de ahorro/patrimonio neto/costo de
 * suscripciones del periodo seleccionado, saldos por cuenta (foto actual) y gasto por categoría del
 * periodo (con subcategorías). El periodo se filtra por mes o por año según [mode] — todos los
 * tableros que dependen del periodo (KPIs, tendencia ingresos/gastos, patrimonio neto, categorías,
 * gastos frecuentes) se recalculan sobre esa ventana; el balance total y "saldos por cuenta" son
 * una foto actual y no dependen de [mode]. El cálculo vive en [computeDashboard] (testeable); nada
 * se calcula en la UI.
 */
class DashboardViewModel(
    txRepo: TransactionRepository,
    accountRepo: AccountRepository,
    categoryRepo: CategoryRepository,
    subscriptionRepo: SubscriptionRepository,
    settingsRepo: SettingsRepository,
    investmentRepo: InvestmentRepository,
) : ViewModel() {

    private val _mode = MutableStateFlow(PeriodMode.YEAR)
    val mode: StateFlow<PeriodMode> = _mode

    private val _month = MutableStateFlow(
        run {
            val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
            LocalDate(today.year, today.month, 1)
        },
    )
    val month: StateFlow<LocalDate> = _month

    private val _year = MutableStateFlow(Clock.System.todayIn(TimeZone.currentSystemDefault()).year)
    val year: StateFlow<Int> = _year

    fun setMode(mode: PeriodMode) {
        _mode.value = mode
    }

    fun setMonth(month: LocalDate) {
        _month.value = month
    }

    fun setYear(year: Int) {
        _year.value = year
    }

    val data: StateFlow<DashboardData> =
        combine(
            txRepo.observeAll(),
            accountRepo.observeAll(),
            categoryRepo.observeAll(),
            // Suscripciones y fondos abiertos juntos: combine tipado admite hasta 5 flujos.
            combine(subscriptionRepo.observeActive(), investmentRepo.observeOpen()) { subs, funds -> subs to funds },
            combine(_mode, _month, _year) { mode, month, year -> Triple(mode, month, year) },
        ) { txs, accounts, cats, (subscriptions, openFunds), (mode, month, year) ->
            val baseCurrency = settingsRepo.baseCurrency()
            val locale = CURRENCY_LOCALE_INFO[baseCurrency] ?: DEFAULT_LOCALE_INFO
            computeDashboard(txs, accounts, cats, subscriptions, mode, month, year, baseCurrency, locale, investments = openFunds)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            DashboardData(0, 0, 0, DEFAULT_CURRENCY, 0L, 0f, emptyList(), emptyList(), emptyList(), 0L, emptyList(), emptyList()),
        )

    companion object {
        private const val DEFAULT_CURRENCY = "USD"
        private const val FREQUENT_TOP = 5
        internal val NET_WORTH_TYPES = setOf("CASH", "DEBIT", "SAVINGS")

        private fun monthKey(year: Int, monthNumber: Int): Int = year * 100 + monthNumber
        private fun monthKeyOf(epochDay: Long): Int = LocalDate.fromEpochDays(epochDay.toInt()).let { monthKey(it.year, it.month.number) }
        private fun daysInMonth(firstOfMonth: LocalDate): Int = firstOfMonth.daysInMonth()

        /** (ingreso − gasto) ÷ ingreso, tope 100%; sin ingresos, 0% (no divide por cero). Puede ser
         * negativa: gastar más de lo ingresado es un déficit y la UI debe poder mostrarlo, no
         * aplanarlo a 0%. */
        internal fun computeSavingsRate(income: Long, expense: Long): Float = if (income == 0L) {
            0f
        } else {
            ((income - expense).toFloat() / income.toFloat()).coerceAtMost(1f)
        }

        /** Filtra transacciones al mes o año activo (mismo patrón que [ReportsViewModel.filterByPeriod]). */
        internal fun filterByPeriod(txs: List<TransactionRow>, mode: PeriodMode, month: LocalDate, year: Int): List<TransactionRow> = when (mode) {
            PeriodMode.MONTH -> txs.filter { periodOfEpochDay(it.date) == monthPeriod(month) }
            PeriodMode.YEAR -> txs.filter { periodOfEpochDay(it.date) / 100 == year.toLong() }
        }

        /** Agregación pura. `mode`/`month`/`year` alimentan todos los totales (inyectable para tests). */
        internal fun computeDashboard(
            txs: List<TransactionRow>,
            accounts: List<Account>,
            cats: List<Category>,
            subscriptions: List<Subscription> = emptyList(),
            mode: PeriodMode,
            month: LocalDate,
            year: Int,
            baseCurrency: String,
            locale: CurrencyLocaleInfo = DEFAULT_LOCALE_INFO,
            today: LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault()),
            investments: List<Investment> = emptyList(),
        ): DashboardData {
            // La app no maneja FX (ver SettingsRepository.setBaseCurrency): una cuenta o transacción
            // en una moneda distinta a la base no se convierte, se excluye de los totales para no
            // sumar monedas distintas como si fueran una sola.
            val currency = baseCurrency
            val baseAccounts = accounts.filter { it.currency == baseCurrency }
            val baseAccountIds = baseAccounts.map { it.id }.toSet()
            val baseTxs = txs.filter { it.accountId in baseAccountIds }

            // Mismo saldo que muestra cada cuenta (incluye ajustes de saldo inicial y transferencias):
            // antes solo se sumaban ingresos − gastos y el saldo inicial de una cuenta quedaba fuera.
            val totalBalance = netWorthAt(baseAccounts, baseTxs, Long.MAX_VALUE)

            // Aportes y retiros de fondos (investmentId) no son ingreso ni gasto: el dinero sigue
            // siendo tuyo, solo cambia de lugar. Van aparte en el cierre del mes.
            val ownTxs = baseTxs.filter { it.investmentId == null }
            val periodAllTxs = filterByPeriod(baseTxs, mode, month, year)
            val periodTxs = periodAllTxs.filter { it.investmentId == null }
            val periodIncome = periodTxs.filter { it.kind == "INCOME" }.sumOf { it.amountMinor }
            val periodExpense = periodTxs.filter { it.kind == "EXPENSE" }.sumOf { it.amountMinor }
            val periodFundTxs = periodAllTxs.filter { it.investmentId != null }
            val toFunds = periodFundTxs.filter { it.kind == "EXPENSE" }.sumOf { it.amountMinor }
            val fromFunds = periodFundTxs.filter { it.kind == "INCOME" }.sumOf { it.amountMinor }
            val adjustments = periodTxs.filter { it.kind == "ADJUSTMENT" }.sumOf { it.amountMinor }
            // Cambio real de todas las cuentas (tarjetas incluidas) en el periodo, no la fórmula: así
            // el cierre se puede comprobar contra él.
            val accountsChange = AccountsViewModel.computeBalances(baseAccounts, periodAllTxs).values.sum() -
                baseAccounts.sumOf { it.openingBalanceMinor }

            // Periodo anterior (mes previo o año previo, según el modo), para los deltas "vs
            // anterior" de los KPI de ingresos/gastos.
            val prevPeriodTxs = when (mode) {
                PeriodMode.MONTH -> filterByPeriod(ownTxs, mode, month.plus(DatePeriod(months = -1)), year)
                PeriodMode.YEAR -> filterByPeriod(ownTxs, mode, month, year - 1)
            }
            val prevIncome = prevPeriodTxs.filter { it.kind == "INCOME" }.sumOf { it.amountMinor }
            val prevExpense = prevPeriodTxs.filter { it.kind == "EXPENSE" }.sumOf { it.amountMinor }

            val netMinor = periodIncome - periodExpense
            val savingsRate = computeSavingsRate(periodIncome, periodExpense)

            val balanceByAccountId = AccountsViewModel.computeBalances(baseAccounts, baseTxs)
            val accountBars = baseAccounts.map {
                AccountBar(name = it.name, type = it.type, balanceMinor = balanceByAccountId[it.id] ?: 0L)
            }

            val periodExpenseTxs = periodTxs.filter { it.kind == "EXPENSE" }
            val categoryBreakdown = computeCategoryBreakdown(periodExpenseTxs, cats, subscriptions)
            val frequent = computeFrequentExpenses(periodExpenseTxs, cats)

            val incomeExpenseTrend = when (mode) {
                PeriodMode.MONTH -> computeDailyTrend(ownTxs, month)
                PeriodMode.YEAR -> computeMonthlyTrend(periodTxs, locale)
            }
            val netWorthTrend = when (mode) {
                PeriodMode.MONTH -> computeDailyNetWorth(baseAccounts, baseTxs, month)
                PeriodMode.YEAR -> computeMonthlyNetWorth(baseAccounts, baseTxs, year, locale)
            }

            // Costo recurrente mensual de las suscripciones activas: en modo AÑO se anualiza (× 12)
            // en vez de sumar el gasto histórico por transacción, para tener una sola fuente de
            // cálculo (el repositorio de suscripciones) en ambos modos.
            // Solo las de la moneda base, como el resto del Resumen (no se suman monedas distintas).
            val subscriptionMonthlyCost = computeSubscriptionMonthlyCost(subscriptions.filter { it.currency == baseCurrency })
            val subscriptionCost = when (mode) {
                PeriodMode.MONTH -> subscriptionMonthlyCost
                PeriodMode.YEAR -> subscriptionMonthlyCost * 12
            }

            val projected = if (mode == PeriodMode.MONTH) projectMonthEndExpense(periodExpense, today, month) else null

            val cardDebt = -baseAccounts.filter { it.type == "CREDIT" }.sumOf { balanceByAccountId[it.id] ?: 0L }
            val funds = fundsBalance(investments.filter { it.currency == baseCurrency }, baseTxs)

            return DashboardData(
                toFundsMinor = toFunds,
                fromFundsMinor = fromFunds,
                adjustmentsMinor = adjustments,
                accountsChangeMinor = accountsChange,
                cashMinor = totalBalance,
                fundsMinor = funds,
                cardDebtMinor = cardDebt,
                netWorthMinor = totalBalance + funds - cardDebt,
                totalBalanceMinor = totalBalance,
                periodIncomeMinor = periodIncome,
                periodExpenseMinor = periodExpense,
                currency = currency,
                netMinor = netMinor,
                savingsRate = savingsRate,
                accounts = accountBars,
                netWorthTrend = netWorthTrend,
                incomeExpenseTrend = incomeExpenseTrend,
                subscriptionCostMinor = subscriptionCost,
                categoryBreakdown = categoryBreakdown,
                frequent = frequent,
                prevPeriodIncomeMinor = prevIncome,
                prevPeriodExpenseMinor = prevExpense,
                projectedExpenseMinor = projected,
            )
        }

        /** Lo que hay hoy en los fondos abiertos: aportes − retiros. Un fondo cerrado ya devolvió
         * su dinero (el retiro final), así que no cuenta. */
        internal fun fundsBalance(investments: List<Investment>, txs: List<TransactionRow>): Long {
            val open = investments.filter { it.status == "OPEN" }.map { it.id }.toSet()
            return txs.filter { it.investmentId in open }.sumOf { if (it.kind == "EXPENSE") it.amountMinor else -it.amountMinor }
        }

        /** Ingreso y gasto de cada mes del año [periodTxs] (ya filtrado a ese año) — 12 puntos. */
        internal fun computeMonthlyTrend(periodTxs: List<TransactionRow>, locale: CurrencyLocaleInfo = DEFAULT_LOCALE_INFO): List<TrendPoint> = (1..12).map { m ->
            val label = mesCorto(m, locale)
            TrendPoint(
                label = label,
                // Eje: solo la inicial (E F M…); el titular al seleccionar conserva el mes abreviado.
                axisLabel = label.take(1).uppercase(),
                incomeMinor = periodTxs.filter { it.kind == "INCOME" && monthKeyOf(it.date) % 100 == m }.sumOf { it.amountMinor },
                expenseMinor = periodTxs.filter { it.kind == "EXPENSE" && monthKeyOf(it.date) % 100 == m }.sumOf { it.amountMinor },
            )
        }

        /** Ingreso y gasto de cada día del mes de [referenceMonth] (equivalente táctil de "hover": cada
         * día es un punto tocable, no hay hover real en Android/iOS). */
        internal fun computeDailyTrend(txs: List<TransactionRow>, referenceMonth: LocalDate): List<TrendPoint> {
            val periodTxs = txs.filter { periodOfEpochDay(it.date) == monthPeriod(referenceMonth) }
            val byDay = periodTxs.groupBy { it.date }
            val firstEpochDay = referenceMonth.toEpochDays()
            return (0 until daysInMonth(referenceMonth)).map { offset ->
                val epochDay = (firstEpochDay + offset)
                val dayTxs = byDay[epochDay].orEmpty()
                TrendPoint(
                    label = formatDiaMes(epochDay),
                    axisLabel = LocalDate.fromEpochDays(epochDay.toInt()).day.toString(),
                    incomeMinor = dayTxs.filter { it.kind == "INCOME" }.sumOf { it.amountMinor },
                    expenseMinor = dayTxs.filter { it.kind == "EXPENSE" }.sumOf { it.amountMinor },
                )
            }
        }

        /** Patrimonio neto acumulado al cierre de cada mes del año [year]: saldo inicial de las
         * cuentas de patrimonio + (ingresos − gastos) de esas cuentas hasta el último día de ese mes,
         * inclusive. Usado también por [ReportsViewModel] — no cambiar su forma sin revisar ese uso. */
        internal fun computeMonthlyNetWorth(
            accounts: List<Account>,
            txs: List<TransactionRow>,
            year: Int,
            locale: CurrencyLocaleInfo = DEFAULT_LOCALE_INFO,
        ): List<MonthNetWorth> = (1..12).map { m ->
            val lastDayEpoch = LocalDate(year, m, 1).plus(DatePeriod(months = 1)).toEpochDays() - 1
            MonthNetWorth(mesCorto(m, locale), netWorthAt(accounts, txs, lastDayEpoch))
        }

        /** Patrimonio neto acumulado al cierre de cada día del mes [month] — mismo cálculo que
         * [computeMonthlyNetWorth] pero con un punto por día en vez de por mes. */
        internal fun computeDailyNetWorth(accounts: List<Account>, txs: List<TransactionRow>, month: LocalDate): List<MonthNetWorth> {
            val firstEpochDay = month.toEpochDays()
            return (0 until daysInMonth(month)).map { offset ->
                val epochDay = (firstEpochDay + offset)
                val dayNumber = LocalDate.fromEpochDays(epochDay.toInt()).day
                MonthNetWorth(dayNumber.toString(), netWorthAt(accounts, txs, epochDay))
            }
        }

        /**
         * Patrimonio al cierre de [epochDay]: suma de los saldos (como en Cuentas, ver
         * [AccountsViewModel.computeBalances]) de las cuentas de patrimonio, con los movimientos hasta
         * ese día. Cuenta ajustes de saldo y transferencias: pasar dinero a una tarjeta de crédito
         * sale del patrimonio, moverlo entre cuentas propias de patrimonio no cambia nada.
         */
        internal fun netWorthAt(accounts: List<Account>, txs: List<TransactionRow>, epochDay: Long): Long {
            val counted = accounts.filter { it.type in NET_WORTH_TYPES }
            val balances = AccountsViewModel.computeBalances(counted, txs.filter { it.date <= epochDay })
            return counted.sumOf { balances[it.id] ?: 0L }
        }

        /** Gasto proyectado a fin de mes: regla de tres sobre los días transcurridos. Solo aplica
         * al mes en curso (null para meses pasados o futuros — allí no hay nada que proyectar). */
        internal fun projectMonthEndExpense(expenseSoFarMinor: Long, today: LocalDate, month: LocalDate): Long? = SpendingAnalytics.projectMonthEnd(expenseSoFarMinor, today, month)

        /** Fusiona las categorías mayores con la porción sintética "Otros" (ver `CategoryDonutChart`),
         * reordenando el conjunto final por pct descendente — "Otros" es la suma de todo lo que no
         * entró en el top y puede ser la porción más grande, así que no debe quedar fija al final. */
        internal fun mergeOthersByPct(top: List<CategorySlice>, otros: CategorySlice?): List<CategorySlice> = if (otros == null) top else (top + otros).sortedByDescending { it.pct }

        /** Gasto hormiga: subcategorías de gasto ordenadas por número de movimientos. [expenseTxs]
         * debe venir ya filtrado a gasto y al periodo deseado (mensual o anual), igual que
         * [computeCategoryBreakdown] — así ambas se reutilizan desde el mismo cómputo sin duplicar el
         * filtrado de periodo. Descarta movimientos etiquetados directamente en una categoría padre
         * (sin subcategoría, p.ej. datos legados de antes de que la subcategoría fuera obligatoria) —
         * esta lista es de subcategorías, no de categorías. */
        internal fun computeFrequentExpenses(expenseTxs: List<TransactionRow>, cats: List<Category>, topN: Int = FREQUENT_TOP): List<FrequentExpense> {
            val catById = cats.associateBy { it.id }
            return expenseTxs
                .groupBy { it.categoryId }
                .mapNotNull { (catId, list) ->
                    val leaf = catById[catId] ?: return@mapNotNull null
                    val parent = leaf.parentId?.let { catById[it] } ?: return@mapNotNull null
                    FrequentExpense(
                        name = parent.name,
                        count = list.size,
                        amountMinor = list.sumOf { it.amountMinor },
                        subcategoryName = leaf.name,
                    )
                }
                .sortedByDescending { it.count }
                .take(topN)
        }

        /** Costo mensual equivalente sumado de todas las [subscriptions] recibidas (ya filtradas a
         * activas por el repositorio — ver [SubscriptionRepository.observeActive]). */
        internal fun computeSubscriptionMonthlyCost(subscriptions: List<Subscription>): Long = subscriptions.sumOf { RecurrenceSchedule.monthlyEquivalent(it.amountMinor, it.frequency, it.intervalCount) }

        /** Gasto por categoría (subiendo cada subcategoría a su padre, igual que [computeFrequentExpenses])
         * con el desglose por subcategoría anidado dentro de cada una. A diferencia de [computeFrequentExpenses]
         * (que ordena por número de movimientos), esto ordena por monto en ambos niveles — es la vista de
         * "cuánto gasté", no de "qué compro seguido". [expenseTxs] debe venir ya filtrado a gasto y al
         * periodo deseado (mensual o anual); esta función no filtra por fecha.
         *
         * Caso especial "Suscripciones": todas las suscripciones comparten una única subcategoría de
         * sistema (ver [DefaultSeed]), así que agruparían en una sola fila. En su lugar, dentro de esa
         * categoría se desglosa por suscripción individual (usando [subscriptions] para el nombre), para
         * que Netflix/Spotify/etc. aparezcan como si fueran subcategorías propias. */
        internal fun computeCategoryBreakdown(
            expenseTxs: List<TransactionRow>,
            cats: List<Category>,
            subscriptions: List<Subscription> = emptyList(),
        ): List<CategorySpend> {
            val catById = cats.associateBy { it.id }
            val subscriptionById = subscriptions.associateBy { it.id }
            val total = expenseTxs.sumOf { it.amountMinor }.coerceAtLeast(1L).toFloat()
            return expenseTxs.groupBy { tx ->
                val leaf = catById[tx.categoryId]
                leaf?.parentId?.let { catById[it] } ?: leaf
            }.map { (parent, list) ->
                val parentAmount = list.sumOf { it.amountMinor }
                val parentTotal = parentAmount.coerceAtLeast(1L).toFloat()
                val subcategories = if (parent?.name == "Suscripciones") {
                    list.groupBy { tx -> tx.subscriptionId?.let { subscriptionById[it] }?.name ?: catById[tx.categoryId]?.name ?: "Suscripción" }
                        .map { (name, subList) ->
                            val subAmount = subList.sumOf { it.amountMinor }
                            CategorySlice(name = name, amountMinor = subAmount, pct = subAmount / parentTotal, color = 0L)
                        }
                        .sortedByDescending { it.amountMinor }
                } else {
                    list.groupBy { catById[it.categoryId] }
                        .filterKeys { it != null && it.id != parent?.id }
                        .map { (leaf, subList) ->
                            val subAmount = subList.sumOf { it.amountMinor }
                            CategorySlice(name = leaf!!.name, amountMinor = subAmount, pct = subAmount / parentTotal, color = leaf.color)
                        }
                        .sortedByDescending { it.amountMinor }
                }
                CategorySpend(
                    name = parent!!.name,
                    amountMinor = parentAmount,
                    pct = parentAmount / total,
                    color = parent.color,
                    subcategories = subcategories,
                )
            }.sortedByDescending { it.amountMinor }
        }
    }
}

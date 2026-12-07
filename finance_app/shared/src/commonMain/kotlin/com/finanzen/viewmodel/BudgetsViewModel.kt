package com.finanzen.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finanzen.data.BudgetRepository
import com.finanzen.data.CategoryRepository
import com.finanzen.data.SettingsRepository
import com.finanzen.data.TransactionRepository
import com.finanzen.db.Budget
import com.finanzen.db.Category
import com.finanzen.db.TransactionRow
import com.finanzen.ui.format.monthPeriod
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** Una categoría de gasto con su límite del mes (0 = sin presupuesto) y lo gastado en el mes.
 * [parentName] es null si [categoryId] es una categoría de nivel superior, o el nombre de su
 * categoría padre si es una subcategoría — así la UI puede distinguir un nivel del otro. */
data class BudgetRow(
    val categoryId: Long,
    val categoryName: String,
    val limitMinor: Long,
    val spentMinor: Long,
    val icon: String = "",
    val color: Long = 0L,
    val parentName: String? = null,
    val parentId: Long? = null,
)

/** Lo gastado y lo presupuestado del mes en total. */
data class BudgetTotals(val spentMinor: Long, val limitMinor: Long)

/** [loaded] = false solo en el valor inicial, antes de la primera lectura de la BD. */
data class BudgetsData(val periodMonth: Long, val rows: List<BudgetRow>, val currency: String = "", val loaded: Boolean = true)

class BudgetsViewModel(
    private val budgetRepo: BudgetRepository,
    categoryRepo: CategoryRepository,
    txRepo: TransactionRepository,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {

    private val _month = MutableStateFlow(
        run {
            val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
            LocalDate(today.year, today.month, 1)
        },
    )
    val month: StateFlow<LocalDate> = _month

    fun setMonth(month: LocalDate) {
        _month.value = month
    }

    val data: StateFlow<BudgetsData> =
        combine(
            budgetRepo.observeAll(),
            categoryRepo.observeAll(),
            txRepo.observeAll(),
            _month,
        ) { budgets, cats, txs, month ->
            computeBudgets(budgets, cats, txs, monthPeriod(month), settingsRepo.baseCurrency())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetsData(currentPeriodMonth(), emptyList(), loaded = false))

    fun setLimit(categoryId: Long, limitMinor: Long) = budgetRepo.setLimit(categoryId, monthPeriod(_month.value), limitMinor)

    companion object {
        /** YYYYMM del mes en curso, p.ej. 202606. */
        fun currentPeriodMonth(): Long {
            val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
            return (today.year * 100 + today.month.number).toLong()
        }

        private fun monthOf(epochDay: Long): Long = LocalDate.fromEpochDays(epochDay.toInt()).let { (it.year * 100 + it.month.number).toLong() }

        /**
         * Totales del mes sin contar dos veces: una subcategoría con presupuesto cuya categoría padre
         * también lo tiene ya está incluida en el padre (su gasto suma al del padre). Antes se sumaban
         * todas las filas y el gasto de esa subcategoría, y su límite, contaban doble.
         */
        fun budgetTotals(rows: List<BudgetRow>): BudgetTotals {
            val budgeted = rows.filter { it.limitMinor > 0 }
            val budgetedParents = budgeted.filter { it.parentId == null }.map { it.categoryId }.toSet()
            val counted = budgeted.filter { it.parentId == null || it.parentId !in budgetedParents }
            return BudgetTotals(counted.sumOf { it.spentMinor }, counted.sumOf { it.limitMinor })
        }

        /** Solo cuenta gastos en [currency] (la moneda base): sumar monedas distintas sin conversión
         * daba totales sin sentido (100 USD + 100.000 COP). Mismo criterio que el Resumen. */
        internal fun computeBudgets(
            budgets: List<Budget>,
            cats: List<Category>,
            txs: List<TransactionRow>,
            period: Long,
            currency: String,
        ): BudgetsData {
            // Herencia: si el mes no tiene una fila propia, se usa la más reciente anterior a él.
            val limitByCat = budgets.groupBy { it.categoryId }
                .mapValues { (_, rows) -> rows.filter { it.periodMonth <= period }.maxByOrNull { it.periodMonth }?.limitMinor ?: 0L }
            val spentByCat = txs.asSequence()
                // Los aportes a fondos no son gasto: no consumen presupuesto (cierre del mes).
                .filter { it.kind == "EXPENSE" && it.investmentId == null && it.currency == currency && monthOf(it.date) == period }
                .groupBy { it.categoryId }
                .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
            val catById = cats.associateBy { it.id }
            // Las transacciones siempre guardan el id de una subcategoría hoja (ver Transaction.sq),
            // nunca el de la categoría padre. El gasto de una fila "categoría completa"
            // (parentId == null) debe sumar también el de sus hijas, o quedaría siempre en 0 aunque
            // haya movimientos reales.
            val childrenByParent: Map<Long, List<Category>> = cats.filter { it.parentId != null }.groupBy { it.parentId!! }
            val rows = cats.filter { it.kind == "EXPENSE" }.map { cat ->
                val spent = if (cat.parentId == null) {
                    (spentByCat[cat.id] ?: 0L) + childrenByParent[cat.id].orEmpty().sumOf { spentByCat[it.id] ?: 0L }
                } else {
                    spentByCat[cat.id] ?: 0L
                }
                BudgetRow(
                    categoryId = cat.id,
                    categoryName = cat.name,
                    limitMinor = limitByCat[cat.id] ?: 0L,
                    spentMinor = spent,
                    icon = cat.icon,
                    color = cat.color,
                    parentName = cat.parentId?.let { catById[it]?.name },
                    parentId = cat.parentId,
                )
            }.sortedWith(compareBy({ it.parentName != null }, { it.parentName ?: it.categoryName }, { it.categoryName }))
            return BudgetsData(period, rows, currency)
        }
    }
}

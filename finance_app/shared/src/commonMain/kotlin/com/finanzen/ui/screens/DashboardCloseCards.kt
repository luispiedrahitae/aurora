package com.finanzen.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.finanzen.ui.components.BadgeTone
import com.finanzen.ui.components.FinanceCard
import com.finanzen.ui.components.KpiDelta
import com.finanzen.ui.components.MoneyText
import com.finanzen.ui.components.Overline
import com.finanzen.ui.components.RowDivider
import com.finanzen.ui.components.SageBadge
import com.finanzen.ui.format.PeriodMode
import com.finanzen.ui.icons.LucideIcons
import com.finanzen.ui.theme.LocalFinanceColors
import com.finanzen.ui.theme.LocalMoneyFormat
import com.finanzen.ui.theme.LocalSageType
import com.finanzen.viewmodel.DashboardData
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** ¿El mes o año elegido es el actual? Decide entre "Cómo va" y "Cómo cerró". */
internal fun isCurrentPeriod(mode: PeriodMode, month: LocalDate, year: Int): Boolean {
    val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
    return when (mode) {
        PeriodMode.MONTH -> month.year == today.year && month.month == today.month
        PeriodMode.YEAR -> year == today.year
    }
}

/**
 * Debajo de "Tu saldo": lo que hay en fondos, lo que se debe en tarjetas y el patrimonio que resulta
 * (saldo + fondos − tarjetas). Sin fondos ni deuda no aporta nada y no se muestra.
 */
@Composable
internal fun NetWorthBreakdown(data: DashboardData, modifier: Modifier = Modifier) {
    if (data.fundsMinor == 0L && data.cardDebtMinor == 0L) return
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BreakdownStat("En fondos", data.fundsMinor, data.currency, Modifier.weight(1f))
        BreakdownStat("Debes", data.cardDebtMinor, data.currency, Modifier.weight(1f), LocalFinanceColors.current.expense.takeIf { data.cardDebtMinor > 0 })
        BreakdownStat("Patrimonio", data.netWorthMinor, data.currency, Modifier.weight(1f))
    }
}

@Composable
private fun BreakdownStat(label: String, amountMinor: Long, currency: String, modifier: Modifier, color: Color? = null) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = LocalSageType.current.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        MoneyText(amountMinor, currency, style = LocalSageType.current.amountSm, colorOverride = color)
    }
}

/**
 * Cierre del periodo (decisión 1 de docs/UX_REVIEW_2026-12.md): los aportes a fondos no son gasto,
 * pero el periodo tiene que cuadrar. Ingresos − Gastos − A tus fondos + De tus fondos ≈ Cambio en tus cuentas,
 * el mismo cambio que muestran las cuentas (tarjetas incluidas). Los ajustes de saldo no llevan línea propia
 * (decisión del usuario): entran en el cambio real y la diferencia queda como aproximación.
 */
@Composable
internal fun PeriodCloseCard(
    data: DashboardData,
    mode: PeriodMode,
    isCurrentPeriod: Boolean,
    modifier: Modifier = Modifier,
    incomeDelta: KpiDelta? = null,
    expenseDelta: KpiDelta? = null,
) {
    val finance = LocalFinanceColors.current
    val unit = if (mode == PeriodMode.MONTH) "el mes" else "el año"
    FinanceCard(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Overline(if (isCurrentPeriod) "Cómo va $unit" else "Cómo cerró $unit")
            CloseLine("Ingresos", data.periodIncomeMinor, data.currency, finance.income) {
                incomeDelta?.let { DeltaBadge(it, data.currency) }
            }
            CloseLine("Gastos", -data.periodExpenseMinor, data.currency, finance.expense) {
                expenseDelta?.let { DeltaBadge(it, data.currency, alwaysPct = true) }
            }
            if (data.toFundsMinor != 0L) CloseLine("A tus fondos", -data.toFundsMinor, data.currency)
            if (data.fromFundsMinor != 0L) CloseLine("De tus fondos", data.fromFundsMinor, data.currency)
            Column(Modifier.padding(top = 4.dp)) { RowDivider() }
            CloseLine("Cambio en tus cuentas", data.accountsChangeMinor, data.currency, emphasized = true)
        }
    }
}

/** Comparación con el periodo anterior, junto a la etiqueta de su línea ("+12 % vs 2025" o "$X más que en 2025"). */
@Composable
private fun DeltaBadge(delta: KpiDelta, currency: String, alwaysPct: Boolean = false) {
    SageBadge(
        deltaText(delta, LocalMoneyFormat.current, currency, alwaysPct),
        tone = if (delta.isGood) BadgeTone.Income else BadgeTone.Expense,
        icon = if (delta.pct >= 0) LucideIcons.ChevronUp else LucideIcons.ChevronDown,
    )
}

@Composable
private fun CloseLine(
    label: String,
    amountMinor: Long,
    currency: String,
    color: Color? = null,
    emphasized: Boolean = false,
    badge: @Composable () -> Unit = {},
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = if (emphasized) LocalSageType.current.titleCard else MaterialTheme.typography.bodyMedium,
                color = if (emphasized) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            badge()
        }
        MoneyText(
            amountMinor,
            currency,
            style = if (emphasized) LocalSageType.current.amountMd else MaterialTheme.typography.bodyMedium,
            signed = true,
            colorOverride = color ?: MaterialTheme.colorScheme.onSurface,
        )
    }
}

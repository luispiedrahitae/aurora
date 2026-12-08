package com.finanzen.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.finanzen.ui.components.AccountBalanceBars
import com.finanzen.ui.components.AutoSizeText
import com.finanzen.ui.components.BentoTileSize
import com.finanzen.ui.components.CategoryBreakdownSection
import com.finanzen.ui.components.FinanceCard
import com.finanzen.ui.components.IconAvatar
import com.finanzen.ui.components.IncomeExpenseBarChart
import com.finanzen.ui.components.KpiDelta
import com.finanzen.ui.components.ListRow
import com.finanzen.ui.components.MainTabHeader
import com.finanzen.ui.components.MonthSelector
import com.finanzen.ui.components.Overline
import com.finanzen.ui.components.PeriodModeChip
import com.finanzen.ui.components.SavingsRateGauge
import com.finanzen.ui.components.SectionHeader
import com.finanzen.ui.components.TopFrequentExpensesList
import com.finanzen.ui.components.YearSelector
import com.finanzen.ui.components.kpiDelta
import com.finanzen.ui.format.PeriodMode
import com.finanzen.ui.format.formatMesAnio
import com.finanzen.ui.format.mesLargo
import com.finanzen.ui.icons.LucideIcons
import com.finanzen.ui.theme.LocalDateLocale
import com.finanzen.ui.theme.LocalFinanceColors
import com.finanzen.ui.theme.LocalMoneyFormat
import com.finanzen.ui.theme.LocalSageType
import com.finanzen.ui.theme.LocalSpacing
import com.finanzen.ui.theme.MASKED_AMOUNT
import com.finanzen.ui.theme.MoneyFormat
import com.finanzen.ui.theme.motionTween
import com.finanzen.viewmodel.DashboardViewModel
import com.finanzen.viewmodel.SettingsViewModel
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Clock

@Composable
fun DashboardScreen(
    onOpenSubscriptions: () -> Unit = {},
    vm: DashboardViewModel = koinViewModel(),
    settingsVm: SettingsViewModel = koinInject(),
) {
    val data by vm.data.collectAsState()
    val mode by vm.mode.collectAsState()
    val month by vm.month.collectAsState()
    val year by vm.year.collectAsState()
    val hideAmounts by settingsVm.hideAmounts.collectAsState()
    val savingsGoalPct by settingsVm.savingsGoalPct.collectAsState()
    val spacing = LocalSpacing.current
    val fmt = LocalMoneyFormat.current
    val dateLocale = LocalDateLocale.current
    // Columna única de tarjetas planas a todo el ancho (Sage.dc.html: nada de grid bento de 2
    // columnas salvo el par Ingresos/Gastos, que es una fila explícita). Todo salvo el hero y
    // "Tus cuentas" está acotado al periodo seleccionado (chip Mes/Año arriba a la derecha
    // del título + selector debajo).
    Column(Modifier.fillMaxSize()) {
        MainTabHeader(
            // "Resumen" (mismo label que la pestaña en Destinations.kt) en vez del wordmark "Sage" —
            // las otras 4 pestañas usan su nombre de sección, no la marca, en este header.
            title = "Resumen",
            action = {
                PeriodModeChip(
                    mode = mode,
                    onToggle = { vm.setMode(if (mode == PeriodMode.MONTH) PeriodMode.YEAR else PeriodMode.MONTH) },
                )
            },
        )
        if (mode == PeriodMode.MONTH) {
            MonthSelector(
                label = formatMesAnio(month, dateLocale),
                onPrev = { vm.setMonth(month.plus(DatePeriod(months = -1))) },
                onNext = { vm.setMonth(month.plus(DatePeriod(months = 1))) },
                modifier = Modifier.padding(horizontal = spacing.lg),
                onLabelClick = {
                    val t = Clock.System.todayIn(TimeZone.currentSystemDefault())
                    vm.setMonth(LocalDate(t.year, t.month, 1))
                },
            )
        } else {
            YearSelector(
                label = year.toString(),
                onPrev = { vm.setYear(year - 1) },
                onNext = { vm.setYear(year + 1) },
                modifier = Modifier.padding(horizontal = spacing.lg),
                onLabelClick = { vm.setYear(Clock.System.todayIn(TimeZone.currentSystemDefault()).year) },
            )
        }
        // "Ocultar montos" ya viene de App(); se repite aquí para que el Resumen no dependa de eso.
        CompositionLocalProvider(LocalMoneyFormat provides fmt.copy(masked = hideAmounts)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                // bottom extra para que el FAB central no tape la última tarjeta.
                contentPadding = PaddingValues(start = spacing.lg, end = spacing.lg, top = spacing.sm, bottom = spacing.xl),
                verticalArrangement = Arrangement.spacedBy(spacing.xl),
            ) {
                item {
                    BalanceHeroCard(
                        totalBalance = data.totalBalanceMinor,
                        currency = data.currency,
                        hidden = hideAmounts,
                        onToggleHidden = { settingsVm.setHideAmounts(!hideAmounts) },
                    ) { NetWorthBreakdown(data, Modifier.padding(top = spacing.sm)) }
                }

                // El mes va en minúscula porque queda dentro de la frase ("-24 % vs octubre").
                val prevLabel = when (mode) {
                    PeriodMode.MONTH -> mesLargo(month.plus(DatePeriod(months = -1)).month.number)
                    PeriodMode.YEAR -> "${year - 1}"
                }
                // Ingresos y Gastos van solo en la tarjeta del cierre, con su comparación: antes se
                // repetían arriba en dos tarjetas KPI (tres bloques para los mismos números).
                item {
                    PeriodCloseCard(
                        data,
                        mode,
                        isCurrentPeriod(mode, month, year),
                        incomeDelta = kpiDelta(data.periodIncomeMinor, data.prevPeriodIncomeMinor, prevLabel, upIsGood = true),
                        expenseDelta = kpiDelta(data.periodExpenseMinor, data.prevPeriodExpenseMinor, prevLabel, upIsGood = false),
                    )
                }
                item {
                    SubscriptionsSummaryRow(
                        yearly = mode == PeriodMode.YEAR,
                        valueText = if (hideAmounts) MASK else fmt.format(data.subscriptionCostMinor, data.currency),
                        masked = hideAmounts,
                        onClick = onOpenSubscriptions,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                item {
                    SavingsRateGauge(
                        savingsRate = data.savingsRate,
                        goalPct = savingsGoalPct,
                        onGoalChange = settingsVm::setSavingsGoalPct,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (data.accounts.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            SectionHeader("Tus cuentas")
                            AccountBalanceBars(data.accounts, data.currency, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }

                if (data.incomeExpenseTrend.any { it.incomeMinor > 0 || it.expenseMinor > 0 }) {
                    item {
                        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
                        val todayIndex = when (mode) {
                            PeriodMode.MONTH -> if (month.year == today.year && month.month.number == today.month.number) today.day - 1 else null
                            PeriodMode.YEAR -> if (year == today.year) today.month.number - 1 else null
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            SectionHeader("Ingresos y gastos")
                            IncomeExpenseBarChart(
                                data.incomeExpenseTrend,
                                data.currency,
                                modifier = Modifier.fillMaxWidth(),
                                scrollToIndex = todayIndex,
                                totalLabel = when (mode) {
                                    PeriodMode.MONTH -> "Total de ${mesLargo(month.month.number)}"
                                    PeriodMode.YEAR -> "Total de $year"
                                },
                            )
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        SectionHeader("Gastos por categoría")
                        CategoryBreakdownSection(data.categoryBreakdown, data.currency, modifier = Modifier.fillMaxWidth())
                    }
                }

                if (data.frequent.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            SectionHeader("Lo que más repites")
                            TopFrequentExpensesList(data.frequent, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}

private const val MASK = MASKED_AMOUNT
private val EYE_ICON_SIZE = 20.dp
private val EYE_BUTTON_SIZE = 40.dp
private val EYE_TOUCH_SIZE = 48.dp

@Composable
private fun BalanceHeroCard(
    totalBalance: Long,
    currency: String,
    hidden: Boolean,
    onToggleHidden: () -> Unit,
    breakdown: @Composable () -> Unit = {},
) {
    val spacing = LocalSpacing.current

    // El balance general es histórico (saldos iniciales + ingresos − gastos de todo el
    // histórico), con el mismo formato global (símbolo + separadores) que el resto de montos de
    // la app. No cambia con el periodo seleccionado (mes/año): es el hero fijo de la pantalla — el
    // número que el usuario más consulta al abrir la app. AutoSizeText se encarga de que la cifra
    // grande siempre quepa en una línea.
    val fmt = LocalMoneyFormat.current
    val haptic = LocalHapticFeedback.current
    // La cifra va en tinta; solo un saldo negativo toma el color de gasto (con su signo).
    val heroColor = if (totalBalance < 0 && !hidden) LocalFinanceColors.current.expense else MaterialTheme.colorScheme.onSurface
    val animatedBalance by animateFloatAsState(targetValue = totalBalance.toFloat(), animationSpec = motionTween(400))
    val balanceText = if (hidden) MASK else fmt.format(animatedBalance.toLong(), currency)

    FinanceCard(modifier = Modifier.fillMaxWidth(), size = BentoTileSize.Hero) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            // El ojo es un botón redondo suave al ras del margen de la tarjeta, con su borde de arriba a la
            // altura de "Tu saldo"; la etiqueta y la cifra van a su izquierda.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Overline("Tu saldo")
                    AutoSizeText(
                        text = balanceText,
                        modifier = Modifier.fillMaxWidth()
                            .then(if (hidden) Modifier.semantics { contentDescription = "Monto oculto" } else Modifier),
                        maxFontSize = LocalSageType.current.amountHero.fontSize,
                        color = heroColor,
                        style = LocalSageType.current.amountHero,
                    )
                }
                // Se ve de 40 dp y se toca en 48 dp, sin que el área táctil lo despegue del margen.
                Box(
                    Modifier.padding(start = spacing.sm).size(EYE_BUTTON_SIZE)
                        .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleHidden()
                        },
                        modifier = Modifier.requiredSize(EYE_TOUCH_SIZE),
                    ) {
                        Icon(
                            if (hidden) LucideIcons.EyeOff else LucideIcons.Eye,
                            contentDescription = if (hidden) "Mostrar montos" else "Ocultar montos",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(EYE_ICON_SIZE),
                        )
                    }
                }
            }
            breakdown()
        }
    }
}

/** "+12 % vs 2025"; si pasa de ±100 %, en dinero: "$X más que en 2025" / "$X menos que en 2025". */
internal fun deltaText(delta: KpiDelta, fmt: MoneyFormat, currency: String): String = if (delta.showInMoney) {
    val amount = fmt.format(kotlin.math.abs(delta.diffMinor), currency)
    "$amount ${if (delta.diffMinor >= 0) "más" else "menos"} que en ${delta.vsLabel}"
} else {
    "${if (delta.pct >= 0) "+" else ""}${delta.pct} % vs ${delta.vsLabel}"
}

/** Fila resumen de suscripciones: icono + etiqueta + monto mensual + chevron, tocable → abre
 * Suscripciones (mismo patrón de fila-resumen-navegable que Sage.dc.html). Envuelta en
 * FinanceCard para que quede consistente con el resto de bloques del dashboard (todos con
 * superficie/sombra de tarjeta) en vez del tratamiento "al ras" del handoff original.
 */
@Composable
private fun SubscriptionsSummaryRow(valueText: String, masked: Boolean, yearly: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FinanceCard(modifier = modifier, onClick = onClick, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
        ListRow(
            title = "Suscripciones",
            subtitle = if (yearly) "Lo que pagas este año" else "Lo que pagas este mes",
            leading = { IconAvatar(LucideIcons.Repeat) },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        valueText,
                        // Precio de suscripciones: sin signo ni rojo, como en la pantalla de Suscripciones.
                        style = LocalSageType.current.amountMd,
                        maxLines = 1,
                        modifier = if (masked) Modifier.semantics { contentDescription = "Monto oculto" } else Modifier,
                    )
                    Icon(LucideIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
        )
    }
}

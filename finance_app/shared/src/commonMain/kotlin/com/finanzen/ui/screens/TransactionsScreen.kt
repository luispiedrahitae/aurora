package com.finanzen.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.finanzen.data.CurrencyLocaleInfo
import com.finanzen.db.Account
import com.finanzen.db.Category
import com.finanzen.db.Investment
import com.finanzen.db.Subscription
import com.finanzen.db.TransactionRow
import com.finanzen.ui.components.AvatarTone
import com.finanzen.ui.components.BottomSnackbarHost
import com.finanzen.ui.components.CategoryAvatar
import com.finanzen.ui.components.ConfirmDialog
import com.finanzen.ui.components.EmptyState
import com.finanzen.ui.components.FabClearance
import com.finanzen.ui.components.GroupCard
import com.finanzen.ui.components.KindAvatar
import com.finanzen.ui.components.ListRow
import com.finanzen.ui.components.LoadingState
import com.finanzen.ui.components.MainTabHeader
import com.finanzen.ui.components.MoneyText
import com.finanzen.ui.components.MonthSelector
import com.finanzen.ui.components.Overline
import com.finanzen.ui.components.RowDivider
import com.finanzen.ui.components.SageTextField
import com.finanzen.ui.components.ScreenList
import com.finanzen.ui.components.SegmentedControl
import com.finanzen.ui.components.SwipeToDeleteRow
import com.finanzen.ui.components.kindLabel
import com.finanzen.ui.components.signedAmountAndColor
import com.finanzen.ui.format.diaSemana
import com.finanzen.ui.format.formatDiaMes
import com.finanzen.ui.format.formatMesAnio
import com.finanzen.ui.format.formatMesDeAnio
import com.finanzen.ui.format.monthPeriod
import com.finanzen.ui.format.periodOfEpochDay
import com.finanzen.ui.icons.LucideIcons
import com.finanzen.ui.theme.LocalDateLocale
import com.finanzen.ui.theme.LocalFinanceColors
import com.finanzen.ui.theme.LocalMoneyFormat
import com.finanzen.ui.theme.LocalSageType
import com.finanzen.ui.theme.LocalSpacing
import com.finanzen.viewmodel.DemoDataViewModel
import com.finanzen.viewmodel.TransactionsViewModel
import com.finanzen.viewmodel.dayNetMinor
import com.finanzen.viewmodel.matchesSearch
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Clock

@Composable
fun TransactionsScreen(
    onEdit: (Long) -> Unit,
    vm: TransactionsViewModel = koinViewModel(),
) {
    val rows by vm.transactions.collectAsState()
    val loaded by vm.loaded.collectAsState()
    val categories by vm.categories.collectAsState()
    val accounts by vm.allAccounts.collectAsState()
    val spacing = LocalSpacing.current
    val dateLocale = LocalDateLocale.current
    var query by remember { mutableStateOf("") }
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val todayEpochDay = remember(today) { today.toEpochDays() }
    var month by remember { mutableStateOf(LocalDate(today.year, today.month, 1)) }
    var searchOpen by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(TxFilter.All) }
    var pendingDeleteIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var blockedDelete by remember { mutableStateOf<TransactionsViewModel.DeleteBlock?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val categoriesById = remember(categories) { categories.associateBy { it.id } }
    val accountsById = remember(accounts) { accounts.associateBy { it.id } }
    val period = monthPeriod(month)

    val baseCurrency = remember { vm.baseCurrency }
    val groups = remember(rows, query, period, pendingDeleteIds, filter, categoriesById, accountsById) {
        visibleDayGroups(rows, query, period, pendingDeleteIds, filter, categoriesById, accountsById)
    }

    fun requestDelete(id: Long) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        // Una cuota arrastra la compra completa (ver TransactionsViewModel.delete).
        val group = vm.deletionGroup(id)
        pendingDeleteIds = pendingDeleteIds + group
        scope.launch {
            // finally: salir de la pantalla cancela la corrutina antes de que el snackbar termine;
            // el borrado se confirma igual salvo que el usuario haya tocado "Deshacer".
            var undone = false
            try {
                undone = snackbarHostState.showSnackbar(
                    message = if (group.size > 1) "Se eliminó la compra y sus ${group.size} cuotas" else "Movimiento eliminado",
                    actionLabel = "Deshacer",
                    duration = SnackbarDuration.Short,
                ) == SnackbarResult.ActionPerformed
            } finally {
                if (!undone) vm.delete(id)
                pendingDeleteIds = pendingDeleteIds - group
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            MainTabHeader(
                title = "Movimientos",
                action = {
                    IconButton(onClick = {
                        searchOpen = !searchOpen
                        if (!searchOpen) query = ""
                    }) {
                        Icon(if (searchOpen) LucideIcons.X else LucideIcons.Search, contentDescription = if (searchOpen) "Cerrar búsqueda" else "Buscar")
                    }
                },
            )
            // Selector fijo bajo el título, a la misma altura que en Resumen. Buscando se muestra todo
            // el historial, así que el mes no aplica.
            if (query.isBlank()) {
                MonthSelector(
                    label = formatMesAnio(month, dateLocale),
                    onPrev = { month = month.plus(DatePeriod(months = -1)) },
                    onNext = { month = month.plus(DatePeriod(months = 1)) },
                    modifier = Modifier.padding(horizontal = spacing.lg),
                    onLabelClick = { month = LocalDate(today.year, today.month, 1) },
                )
            }
            ScreenList(gap = spacing.lg, bottomPadding = FabClearance) {
                item(key = "filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (searchOpen) {
                            SageTextField(
                                value = query,
                                onValueChange = { query = it },
                                label = "Buscar",
                                placeholder = "Busca por categoría o cuenta",
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                        SegmentedControl(
                            options = TxFilter.entries.toList(),
                            selected = filter,
                            onSelect = { filter = it },
                            label = { it.label },
                        )
                    }
                }
                when {
                    !loaded -> item(key = "loading") { LoadingState(rows = 5) }

                    groups.isEmpty() -> item(key = "empty") { TransactionsEmpty(query = query.trim(), filter = filter, monthLabel = formatMesDeAnio(month)) }

                    else -> groups.forEach { (day, dayRows) ->
                        item(key = "day_$day") {
                            Column(Modifier.fillMaxWidth().animateItem(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                DayHeader(day, todayEpochDay, dayRows, dateLocale, baseCurrency)
                                GroupCard {
                                    dayRows.forEachIndexed { index, row ->
                                        key(row.id) {
                                            if (index > 0) RowDivider()
                                            val subcategory = categoriesById[row.categoryId]
                                            TransactionItem(
                                                row = row,
                                                category = subcategory,
                                                parentCategory = subcategory?.parentId?.let { categoriesById[it] },
                                                account = accountsById[row.accountId],
                                                onClick = { onEdit(row.id) },
                                                onSwipeToDelete = {
                                                    val block = vm.deleteBlockReason(row.id)
                                                    if (block != null) {
                                                        blockedDelete = block
                                                        false
                                                    } else {
                                                        requestDelete(row.id)
                                                        true
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        BottomSnackbarHost(snackbarHostState, aboveFab = true)
    }

    blockedDelete?.let { block -> BlockedDeleteDialog(block) { blockedDelete = null } }
}

/** Explica por qué un movimiento vinculado no se borra desde aquí. */
@Composable
internal fun BlockedDeleteDialog(block: TransactionsViewModel.DeleteBlock, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = "No se puede eliminar",
        body = when (block) {
            is TransactionsViewModel.DeleteBlock.Subscription ->
                "\"${block.name}\" es una suscripción periódica. Elimínala desde Suscripciones; después podrás borrar este movimiento aquí."

            is TransactionsViewModel.DeleteBlock.Investment ->
                "\"${block.name}\" es un aporte periódico a un fondo. Gestiónalo desde Fondos de inversión."
        },
        confirmLabel = "Entendido",
        onConfirm = onDismiss,
        onDismiss = onDismiss,
        destructive = false,
    )
}

/** Título de la fila: la nota, o la categoría si no hay. "Aporte: Fondo" → "Aporte · Fondo". */
private fun transactionTitle(row: TransactionRow, category: Category?): String = when {
    row.kind == "TRANSFER" -> row.note.ifBlank { "Transferencia" }
    row.investmentId != null -> row.note.replaceFirst(": ", " · ").ifBlank { category?.name ?: kindLabel(row.kind) }
    else -> row.note.ifBlank { category?.name ?: kindLabel(row.kind) }
}

/** Estado vacío: distingue "no hay nada" de "nada coincide con la búsqueda o el filtro", y dice cuál. */
@Composable
private fun TransactionsEmpty(query: String, filter: TxFilter, monthLabel: String, demoVm: DemoDataViewModel = koinViewModel()) {
    val filtered = query.isNotEmpty() || filter != TxFilter.All
    val noMovements by demoVm.canLoad.collectAsState()
    if (!filtered && noMovements == true) {
        DemoDataEmptyState(
            onLoad = demoVm::load,
            icon = LucideIcons.Receipt,
            subtitle = "Toca + Movimiento para registrar el primero, o prueba la app con datos de ejemplo.",
        )
        return
    }
    EmptyState(
        icon = LucideIcons.Receipt,
        title = when {
            query.isNotEmpty() -> "Nada coincide con «$query»"
            filter == TxFilter.Income -> "No hay ingresos en $monthLabel"
            filter == TxFilter.Expense -> "No hay gastos en $monthLabel"
            else -> "Aún no hay movimientos"
        },
        subtitle = when {
            query.isNotEmpty() -> "Prueba con otra palabra."
            filtered -> "Prueba con otro filtro o cambia de mes."
            else -> "Toca + Movimiento para registrar el primero."
        },
    )
}

/** Movimientos visibles agrupados por día, del más reciente al más antiguo. Al buscar, en todo el
 * historial; si no, solo el mes [period]. */
private fun visibleDayGroups(
    rows: List<TransactionRow>,
    query: String,
    period: Long,
    hiddenIds: Set<Long>,
    filter: TxFilter,
    categoriesById: Map<Long, Category>,
    accountsById: Map<Long, Account>,
): List<Map.Entry<Long, List<TransactionRow>>> = rows.asSequence()
    .filter { it.id !in hiddenIds }
    .filter { query.isNotBlank() || periodOfEpochDay(it.date) == period }
    .filter { filter.matches(it.kind) }
    .filter { tx ->
        val category = categoriesById[tx.categoryId]
        matchesSearch(query, tx.note, category, category?.parentId?.let { categoriesById[it] }, accountsById[tx.accountId]?.name)
    }
    .groupBy { it.date }
    .entries.sortedByDescending { it.key }

/** Filtro por tipo de movimiento. */
private enum class TxFilter(val label: String, private val kind: String?) {
    All("Todos", null),
    Income("Ingresos", "INCOME"),
    Expense("Gastos", "EXPENSE"),
    ;

    fun matches(rowKind: String): Boolean = kind == null || rowKind == kind
}

/** Cabecera de un día: "HOY · 16 NOV" (o "SÁBADO · 14 NOV") y el neto del día a la derecha. */
@Composable
private fun DayHeader(day: Long, todayEpochDay: Long, dayRows: List<TransactionRow>, dateLocale: CurrencyLocaleInfo, baseCurrency: String) {
    val label = when (day) {
        todayEpochDay -> "Hoy"
        todayEpochDay - 1 -> "Ayer"
        else -> diaSemana(day)
    }
    // Solo la moneda base: antes sumaba montos de monedas distintas con la moneda de la 1.ª fila.
    val net = dayNetMinor(dayRows, baseCurrency) ?: 0L
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Overline("$label · ${formatDiaMes(day, dateLocale)}", modifier = Modifier.semantics { heading() })
        if (net != 0L) {
            MoneyText(
                amountMinor = net,
                currency = baseCurrency,
                style = LocalSageType.current.amountSm,
                signed = true,
                colorOverride = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TransactionItem(
    row: TransactionRow,
    category: Category?,
    parentCategory: Category?,
    account: Account?,
    onClick: () -> Unit,
    onSwipeToDelete: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    val isTransfer = row.kind == "TRANSFER"
    val isSubscription = row.subscriptionId != null
    val isAdjustment = row.kind == "ADJUSTMENT"
    val isInvestment = row.investmentId != null
    val finance = LocalFinanceColors.current
    val (signedAmount, amountColor) = signedAmountAndColor(row.kind, row.amountMinor, finance)
    val tone = when {
        isTransfer || isAdjustment || isInvestment -> AvatarTone.Accent
        row.kind == "INCOME" -> AvatarTone.Income
        else -> AvatarTone.Expense
    }
    val subtitle = listOfNotNull(
        parentCategory?.name ?: category?.name ?: kindLabel(row.kind),
        account?.name,
        "Se repite".takeIf { isSubscription },
    ).joinToString(" · ")

    SwipeToDeleteRow(onSwipeToDelete = onSwipeToDelete, modifier = modifier, shape = RectangleShape) {
        Box(Modifier.background(MaterialTheme.colorScheme.surface)) {
            ListRow(
                title = transactionTitle(row, category),
                subtitle = subtitle,
                onClick = onClick,
                leading = {
                    when {
                        // La suscripción se distingue aun si tiene categoría.
                        isSubscription -> KindAvatar(kind = row.kind, icon = Icons.Outlined.Autorenew)

                        // Transferencias, ajustes e inversiones usan una categoría del sistema: su
                        // inicial no aporta, así que se usa la de la nota.
                        isTransfer || isAdjustment || isInvestment -> CategoryAvatar(name = row.note.ifBlank { kindLabel(row.kind) }, tone = tone)

                        category != null -> CategoryAvatar(name = category.name, tone = tone)

                        else -> KindAvatar(kind = row.kind)
                    }
                },
                trailing = {
                    if (isTransfer) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(LucideIcons.ArrowLeftRight, contentDescription = "Transferencia", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            Text(
                                LocalMoneyFormat.current.format(row.amountMinor, row.currency),
                                style = LocalSageType.current.amountMd,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        MoneyText(
                            amountMinor = signedAmount,
                            currency = row.currency,
                            style = LocalSageType.current.amountMd,
                            signed = true,
                            // Aporte o retiro de un fondo: el dinero sigue siendo tuyo, no es gasto ni
                            // ingreso (cierre del mes) → color neutro, como las transferencias.
                            colorOverride = if (isInvestment) MaterialTheme.colorScheme.onSurfaceVariant else amountColor,
                        )
                    }
                },
            )
        }
    }
}

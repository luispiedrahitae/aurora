package com.finanzen.data

import com.finanzen.db.Category
import com.finanzen.db.Investment
import com.finanzen.db.Subscription
import com.finanzen.db.TransactionRow
import com.finanzen.domain.Money
import com.finanzen.platform.ReportLine
import com.finanzen.ui.format.formatFechaLarga
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** Una fila de presupuesto ya agregada para el periodo del reporte (mes o suma de un año). */
data class BudgetSummaryRow(
    val categoryName: String,
    val parentName: String?,
    val limitMinor: Long,
    val spentMinor: Long,
)

/**
 * Construye contenido de reportes en formato textual/estructurado. Pure functions, sin I/O — el
 * escribir queda para [com.finanzen.platform.ReportExporter] por plataforma.
 */
object ReportBuilder {

    /** CSV RFC 4180-ish, en español para lectura directa en hojas de cálculo. Headers:
     * Fecha,Tipo,Categoría,Subcategoría,Cuenta,Monto,Moneda,Nota (sin id: no hay reimportación). */
    fun transactionsCsv(
        rows: List<TransactionRow>,
        categories: List<Category>,
        accountNameById: Map<Long, String>,
        subscriptions: List<Subscription> = emptyList(),
        investments: List<Investment> = emptyList(),
        currencyDecimals: Map<String, Int> = emptyMap(),
    ): String {
        val catById = categories.associateBy { it.id }
        val subById = subscriptions.associateBy { it.id }
        val invById = investments.associateBy { it.id }
        val sb = StringBuilder()
        sb.append("Fecha,Tipo,Categoría,Subcategoría,Cuenta,Monto,Moneda,Nota\n")
        for (r in rows) {
            val leaf = catById[r.categoryId]
            val parent = leaf?.parentId?.let { catById[it] }
            val category = parent?.name ?: leaf?.name ?: ""
            val subcategory = when {
                r.subscriptionId != null -> subById[r.subscriptionId]?.name ?: leaf?.name ?: ""
                r.investmentId != null -> invById[r.investmentId]?.name ?: leaf?.name ?: ""
                parent != null -> leaf.name
                else -> ""
            }
            // ISO (2026-05-01): antes salía el número interno del día (20574), ilegible en una hoja.
            sb.append(LocalDate.fromEpochDays(r.date.toInt())).append(',')
                .append(kindLabel(r.kind)).append(',')
                .append(csv(category)).append(',')
                .append(csv(subcategory)).append(',')
                .append(csv(accountNameById[r.accountId] ?: "?")).append(',')
                .append(Money(r.amountMinor, r.currency).format(currencyDecimals[r.currency] ?: DEFAULT_DECIMALS)).append(',')
                .append(r.currency).append(',')
                .append(csv(r.note))
                .append('\n')
        }
        return sb.toString()
    }

    /**
     * Resumen enriquecido del periodo (mes o año, ya filtrado por el caller), como líneas
     * estructuradas ([ReportLine]) — cada plataforma decide cómo dibujar cada rol.
     */
    fun periodSummaryPdfLines(
        periodLabel: String,
        rows: List<TransactionRow>,
        categories: List<Category>,
        currency: String,
        budgetRows: List<BudgetSummaryRow>,
        netWorthMinor: Long,
        openInvestments: List<Investment>,
        subscriptions: List<Subscription> = emptyList(),
        investments: List<Investment> = emptyList(),
        currencyDecimals: Map<String, Int> = emptyMap(),
        investedMinorById: Map<Long, Long> = emptyMap(),
    ): List<ReportLine> {
        // Decimales de cada moneda: con 2 fijos, 40.000 COP salía como 400.00.
        fun money(amountMinor: Long, currency: String) = formatMoney(amountMinor, currency, currencyDecimals)
        val income = rows.filter { it.kind == "INCOME" }.sumOf { it.amountMinor }
        val expense = rows.filter { it.kind == "EXPENSE" }.sumOf { it.amountMinor }
        val net = income - expense
        val catName = categories.associate { it.id to it.name }
        val catById = categories.associateBy { it.id }
        val subscriptionById = subscriptions.associateBy { it.id }
        val investmentById = investments.associateBy { it.id }

        /** Ingresos/gastos por categoría, anidado: la categoría padre con su total y debajo cada
         * subcategoría. Las transacciones siempre apuntan a una subcategoría (hoja), así que agrupar
         * por `parentId` reconstruye la jerarquía sin depender de un campo adicional.
         *
         * Caso especial "Suscripciones"/"Inversiones": todas comparten una única subcategoría de
         * sistema (ver [DefaultSeed]), así que agruparían en una sola fila genérica. En su lugar, se
         * desglosa por suscripción/inversión individual (nombre propio), igual que
         * [com.finanzen.viewmodel.DashboardViewModel.computeCategoryBreakdown] hace para suscripciones
         * en el dashboard. */
        fun breakdownLines(kind: String, emptyMessage: String): List<ReportLine> {
            val tone = if (kind == "INCOME") ReportLine.RowTone.Positive else ReportLine.RowTone.Negative
            val filtered = rows.filter { it.kind == kind }
            if (filtered.isEmpty()) return listOf(ReportLine.Row(emptyMessage))

            val byParent = filtered.groupBy { catById[it.categoryId]?.parentId ?: it.categoryId }
                .entries.sortedByDescending { (_, list) -> list.sumOf { it.amountMinor } }

            val lines = mutableListOf<ReportLine>()
            byParent.forEach { (parentId, parentRows) ->
                val parentName = catName.getValue(parentId)
                val parentTotal = parentRows.sumOf { it.amountMinor }
                lines += ReportLine.Row(parentName, money(parentTotal, currency), emphasis = true, tone = tone)

                val childTotals: Map<String, Long> = when (parentName) {
                    "Suscripciones" -> parentRows.groupBy { tx -> tx.subscriptionId?.let { subscriptionById[it] }?.name ?: catById[tx.categoryId]?.name ?: "Suscripción" }
                        .mapValues { (_, list) -> list.sumOf { it.amountMinor } }

                    "Inversiones" -> parentRows.groupBy { tx -> tx.investmentId?.let { investmentById[it] }?.name ?: catById[tx.categoryId]?.name ?: "Inversión" }
                        .mapValues { (_, list) -> list.sumOf { it.amountMinor } }

                    else -> parentRows.groupBy { it.categoryId }
                        .filterKeys { it != parentId }
                        .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
                        .mapKeys { (catId, _) -> catName.getValue(catId) }
                }
                childTotals.entries.sortedByDescending { it.value }.forEach { (name, amount) ->
                    lines += ReportLine.Row("   › $name", money(amount, currency), tone = tone)
                }
            }
            return lines
        }

        val lines = mutableListOf<ReportLine>()
        lines += ReportLine.Title("Sage — Resumen de $periodLabel")
        lines += ReportLine.Row("Generado el ${nowLabel()}")
        lines += ReportLine.Blank

        lines += ReportLine.Section("Balance del periodo")
        lines += ReportLine.Row("Ingresos", money(income, currency), tone = ReportLine.RowTone.Positive)
        lines += ReportLine.Row("Gastos", money(expense, currency), tone = ReportLine.RowTone.Negative)
        lines += ReportLine.Row(
            "Neto",
            money(net, currency),
            emphasis = true,
            tone = if (net >= 0) ReportLine.RowTone.Positive else ReportLine.RowTone.Negative,
        )
        lines += ReportLine.Row("Patrimonio", money(netWorthMinor, currency), emphasis = true)
        lines += ReportLine.Blank

        lines += ReportLine.Section("Ingresos por categoría")
        lines += breakdownLines("INCOME", "(sin ingresos en el periodo)")
        lines += ReportLine.Blank

        lines += ReportLine.Section("Gastos por categoría")
        lines += breakdownLines("EXPENSE", "(sin gastos en el periodo)")
        lines += ReportLine.Blank

        val budgeted = budgetRows.filter { it.limitMinor > 0 }
        lines += budgetLines(budgeted, currency, currencyDecimals)
        lines += ReportLine.Blank

        lines += investmentLines(openInvestments, currency, investedMinorById, currencyDecimals)
        lines += ReportLine.Divider

        lines += ReportLine.Row("Total de movimientos del periodo", rows.size.toString())

        if (budgeted.any { it.spentMinor > it.limitMinor }) {
            lines += ReportLine.Blank
            lines += ReportLine.Row("$WARNING_SYMBOL Presupuesto excedido en el periodo", tone = ReportLine.RowTone.Warning)
        }
        return lines
    }

    private const val DEFAULT_DECIMALS = 2
    private const val WARNING_SYMBOL = "⚠"

    private fun kindLabel(kind: String): String = when (kind) {
        "INCOME" -> "Ingreso"
        "EXPENSE" -> "Gasto"
        "TRANSFER" -> "Transferencia"
        else -> kind
    }

    /** Sección "Presupuestos del periodo" (solo los que tienen límite). */
    private fun budgetLines(budgeted: List<BudgetSummaryRow>, currency: String, decimals: Map<String, Int>): List<ReportLine> = buildList {
        add(ReportLine.Section("Presupuestos del periodo"))
        if (budgeted.isEmpty()) {
            add(ReportLine.Row("(sin presupuestos configurados)"))
        } else {
            // Categorías primero, luego subcategorías — mismo formato de label de siempre
            // ("Ocio" / "Ocio › Streaming"), solo se reordena para no mezclar los dos niveles.
            val categoryLevel = budgeted.filter { it.parentName == null }.sortedByDescending { it.spentMinor }
            val subcategoryLevel = budgeted.filter { it.parentName != null }.sortedByDescending { it.spentMinor }
            (categoryLevel + subcategoryLevel).forEach { b ->
                val baseLabel = b.parentName?.let { "$it › ${b.categoryName}" } ?: b.categoryName
                val over = b.spentMinor > b.limitMinor
                val label = if (over) "$baseLabel $WARNING_SYMBOL" else baseLabel
                add(
                    ReportLine.Row(
                        label,
                        "${formatMoney(b.spentMinor, currency, decimals)} de ${formatMoney(b.limitMinor, currency, decimals)}",
                        emphasis = over,
                        tone = if (over) ReportLine.RowTone.Warning else ReportLine.RowTone.Neutral,
                    ),
                )
            }
        }
    }

    /**
     * Sección "Inversiones abiertas": lo invertido de cada fondo (aportado − retirado) y el total en
     * [currency]. Antes era el monto de un solo aporte y el total sumaba monedas distintas.
     */
    private fun investmentLines(
        openInvestments: List<Investment>,
        currency: String,
        investedMinorById: Map<Long, Long>,
        decimals: Map<String, Int>,
    ): List<ReportLine> = buildList {
        add(ReportLine.Section("Inversiones abiertas"))
        if (openInvestments.isEmpty()) {
            add(ReportLine.Row("(sin inversiones abiertas)"))
            return@buildList
        }
        fun invested(inv: Investment) = investedMinorById[inv.id] ?: inv.amountMinor
        openInvestments.forEach { inv -> add(ReportLine.Row(inv.name, formatMoney(invested(inv), inv.currency, decimals))) }
        val total = openInvestments.filter { it.currency == currency }.sumOf { invested(it) }
        add(ReportLine.Row("Total invertido", formatMoney(total, currency, decimals), emphasis = true))
    }

    private fun formatMoney(amountMinor: Long, currency: String, decimals: Map<String, Int>): String = "${Money(amountMinor, currency).format(decimals[currency] ?: DEFAULT_DECIMALS)} $currency"

    private fun nowLabel(): String = formatFechaLarga(Clock.System.todayIn(TimeZone.currentSystemDefault()))

    private fun csv(s: String): String {
        if (s.isEmpty()) return ""
        val needsQuote = s.contains(',') || s.contains('"') || s.contains('\n') || s.contains('\r')
        val escaped = s.replace("\"", "\"\"")
        return if (needsQuote) "\"$escaped\"" else escaped
    }
}

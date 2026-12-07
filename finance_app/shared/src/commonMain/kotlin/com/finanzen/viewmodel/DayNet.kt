package com.finanzen.viewmodel

import com.finanzen.db.TransactionRow

/**
 * Neto de un día (ingresos − gastos; las transferencias y los aportes o retiros de fondos no cuentan,
 * como en el cierre del mes) solo en [currency]. Nulo si ese
 * día no tuvo ingresos ni gastos en esa moneda. Antes el Calendario sumaba todas las monedas del día
 * y las mostraba con la moneda de la primera fila.
 */
internal fun dayNetMinor(rows: List<TransactionRow>, currency: String): Long? {
    val counted = rows.filter { it.currency == currency && it.investmentId == null && (it.kind == "INCOME" || it.kind == "EXPENSE") }
    if (counted.isEmpty()) return null
    return counted.sumOf { if (it.kind == "INCOME") it.amountMinor else -it.amountMinor }
}

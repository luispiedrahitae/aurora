package com.finanzen.domain

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Cálculo de planes de cuotas. La tasa se interpreta como **anual nominal**; la mensual es tasa/12.
 * - Sin interés (tasa ≤ 0): división del total entre el número de cuotas; la última cuota absorbe
 *   el residuo ([installmentAmountMinor]) para que la suma sea exactamente el total.
 * - Con interés: amortización francesa (cuota fija) con la fórmula estándar de anualidades.
 *
 * `// ponytail:` modelo francés básico. Comisiones/seguros y redondeo banco-específico se añaden
 * cuando se afine el sistema; con interés el total es cuota × número de cuotas.
 */
object InstallmentMath {
    /** Valor de cada cuota (minor units). */
    fun monthlyPaymentMinor(totalMinor: Long, installments: Long, annualRatePct: Double): Long {
        if (installments <= 0) return 0
        if (annualRatePct <= 0.0) return totalMinor / installments
        val r = annualRatePct / 100.0 / 12.0
        val n = installments.toDouble()
        return (totalMinor * r / (1 - (1 + r).pow(-n))).roundToLong()
    }

    /** Total a pagar: el principal exacto sin interés; cuota × número de cuotas con interés. */
    fun totalWithInterestMinor(totalMinor: Long, installments: Long, annualRatePct: Double): Long = when {
        installments <= 0 -> 0
        annualRatePct <= 0.0 -> totalMinor
        else -> monthlyPaymentMinor(totalMinor, installments, annualRatePct) * installments
    }

    /**
     * Monto de la cuota [index] (0-based). Todas valen [monthlyPaymentMinor] salvo la última, que
     * absorbe el residuo de la división (100.000 en 3 cuotas = 33.333 + 33.333 + 33.334), así la
     * suma de lo facturado es exactamente [totalWithInterestMinor].
     */
    fun installmentAmountMinor(totalMinor: Long, installments: Long, annualRatePct: Double, index: Long): Long {
        val monthly = monthlyPaymentMinor(totalMinor, installments, annualRatePct)
        if (index != installments - 1) return monthly
        return totalWithInterestMinor(totalMinor, installments, annualRatePct) - monthly * (installments - 1)
    }

    /**
     * Cuotas ya transcurridas: meses desde el inicio cuya fecha de cobro ([installmentDueDate]) ya
     * llegó, acotado a [0, installments]. Antes contaba meses de calendario e ignoraba el día, así que
     * una compra del 31-ene facturaba la cuota de febrero el 1-feb (con fecha futura, 28-feb).
     */
    fun elapsedInstallments(startEpochDay: Long, todayEpochDay: Long, installments: Long): Long {
        if (todayEpochDay < startEpochDay) return 0
        val start = LocalDate.fromEpochDays(startEpochDay.toInt())
        val today = LocalDate.fromEpochDays(todayEpochDay.toInt())
        val calendarMonths = ((today.year - start.year) * 12 + (today.month.number - start.month.number)).toLong()
        val months = if (installmentDueDate(startEpochDay, calendarMonths) > todayEpochDay) calendarMonths - 1 else calendarMonths
        return months.coerceIn(0, installments)
    }

    /** Fecha (epoch day) de la cuota [index] (0-based): mismo día de mes que el inicio, acotado a fin de mes. */
    fun installmentDueDate(startEpochDay: Long, index: Long): Long {
        val start = LocalDate.fromEpochDays(startEpochDay.toInt())
        val firstOfTargetMonth = LocalDate(start.year, start.month.number, 1).plus(DatePeriod(months = index.toInt()))
        val daysInTargetMonth = firstOfTargetMonth.daysInMonth()
        val day = minOf(start.day, daysInTargetMonth)
        return LocalDate(firstOfTargetMonth.year, firstOfTargetMonth.month.number, day).toEpochDays()
    }

    /** Compromiso restante (aún no facturado) de un plan; 0 si está saldado antes de tiempo o ya completo. */
    fun remainingCommitmentMinor(
        totalMinor: Long,
        installments: Long,
        annualRatePct: Double,
        startEpochDay: Long,
        todayEpochDay: Long,
        settled: Boolean,
    ): Long {
        if (settled) return 0
        val posted = (elapsedInstallments(startEpochDay, todayEpochDay, installments) + 1).coerceAtMost(installments)
        if (installments - posted <= 0) return 0
        // Lo facturado son cuotas normales (la última, con el residuo, aún no): total − facturado.
        return totalWithInterestMinor(totalMinor, installments, annualRatePct) - monthlyPaymentMinor(totalMinor, installments, annualRatePct) * posted
    }
}

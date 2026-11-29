package com.finanzen.domain

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** Número de días del mes de esta fecha (28–31) */
fun LocalDate.daysInMonth(): Int {
    val first = LocalDate(year, month, 1)
    return (first.plus(DatePeriod(months = 1)).toEpochDays() - first.toEpochDays()).toInt()
}

/**
 * Próxima fecha con el día [day] del mes, desde [today] incluido. En meses cortos se acota al último
 * día (día 31 en febrero → 28/29).
 */
fun nextDayOfMonth(day: Int, today: LocalDate): LocalDate {
    fun candidate(base: LocalDate): LocalDate = LocalDate(base.year, base.month, day.coerceIn(1, base.daysInMonth()))
    val thisMonth = candidate(today)
    if (thisMonth >= today) return thisMonth
    val nextMonth = LocalDate(today.year, today.month, 1).plus(DatePeriod(months = 1))
    return candidate(nextMonth)
}

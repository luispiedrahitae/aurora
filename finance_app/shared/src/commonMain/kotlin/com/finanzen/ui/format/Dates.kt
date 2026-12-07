package com.finanzen.ui.format

import com.finanzen.data.CurrencyLocaleInfo
import com.finanzen.data.DEFAULT_LOCALE_INFO
import com.finanzen.domain.DateOrder
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number

private val MESES_CORTOS = listOf("ene.", "feb.", "mar.", "abr.", "may.", "jun.", "jul.", "ago.", "sep.", "oct.", "nov.", "dic.")
private val MESES_LARGOS = listOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre")

// ponytail: nombres de mes fijos en español, igual que DIAS_SEMANA -- la UI es 100% español,
// solo el orden día/mes/año varía por moneda (locale.dateOrder), no el idioma del texto.
fun mesCorto(monthNumber: Int, locale: CurrencyLocaleInfo = DEFAULT_LOCALE_INFO): String = MESES_CORTOS[monthNumber - 1]

fun mesLargo(monthNumber: Int, locale: CurrencyLocaleInfo = DEFAULT_LOCALE_INFO): String = MESES_LARGOS[monthNumber - 1]

/** "julio de 2026": el mes a mitad de frase, en minúscula ("No hay ingresos en julio de 2026"). */
fun formatMesDeAnio(date: LocalDate, locale: CurrencyLocaleInfo = DEFAULT_LOCALE_INFO): String = "${mesLargo(date.month.number, locale)} de ${date.year}"

/** "Julio 2026" / "July 2026" — para cabeceras de mes/selector. */
fun formatMesAnio(date: LocalDate, locale: CurrencyLocaleInfo = DEFAULT_LOCALE_INFO): String = "${mesLargo(date.month.number, locale).replaceFirstChar { it.uppercase() }} ${date.year}"

/** Clave "AAAAMM" para agrupar/filtrar por mes (Movimientos, Análisis, Cuentas). */
fun monthPeriod(date: LocalDate): Long = (date.year * 100 + date.month.number).toLong()

fun periodOfEpochDay(epochDay: Long): Long = monthPeriod(LocalDate.fromEpochDays(epochDay.toInt()))

/** "1 jul" / "Jul 1" — cabecera de día sin año (acordeón de Movimientos), orden según [locale]. */
fun formatDiaMes(epochDay: Long, locale: CurrencyLocaleInfo = DEFAULT_LOCALE_INFO): String {
    val d = LocalDate.fromEpochDays(epochDay.toInt())
    val mes = mesCorto(d.month.number, locale)
    return if (locale.dateOrder == DateOrder.MDY) "$mes ${d.day}" else "${d.day} $mes"
}

private val DIAS_SEMANA = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo")

// ponytail: nombres de día fijos en español (no CLDR por moneda como shortMonths/longMonths).
// Si hace falta el mismo nivel de detalle que los meses, habría que añadir shortWeekdays/
// longWeekdays a CurrencyLocaleInfo y regenerar las 149 entradas de WorldLocales.kt.
fun diaSemana(epochDay: Long): String = DIAS_SEMANA[LocalDate.fromEpochDays(epochDay.toInt()).dayOfWeek.isoDayNumber - 1]

/** "1 jul 2026" / "Jul 1, 2026" / "2026 jul 1" — fecha completa compacta (formulario de movimiento). */
fun formatFechaCorta(epochDay: Long, locale: CurrencyLocaleInfo = DEFAULT_LOCALE_INFO): String {
    val d = LocalDate.fromEpochDays(epochDay.toInt())
    return formatDiaMesAnio(d.day, mesCorto(d.month.number, locale), d.year, locale.dateOrder)
}

/** "1 julio 2026" / "July 1, 2026" / "2026 julio 1" — fecha completa larga (Calendario). */
fun formatFechaLarga(date: LocalDate, locale: CurrencyLocaleInfo = DEFAULT_LOCALE_INFO): String = formatDiaMesAnio(date.day, mesLargo(date.month.number, locale), date.year, locale.dateOrder)

// ponytail: orden genérico día/mes/año sin conectores gramaticales (ej. el "de" del español,
// "d. MMMM" del alemán): DateOrder solo captura el orden, no el patrón completo de cada idioma.
// Si hace falta el patrón exacto por idioma, habría que guardar el patrón CLDR completo en vez
// del enum de 3 valores — fuera de alcance de este cambio.
private fun formatDiaMesAnio(day: Int, mes: String, year: Int, order: DateOrder): String = when (order) {
    DateOrder.MDY -> "$mes $day, $year"
    DateOrder.YMD -> "$year $mes $day"
    DateOrder.DMY -> "$day $mes $year"
}

package com.finanzen.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import com.finanzen.data.DEFAULT_LOCALE_INFO
import com.finanzen.db.Currency
import com.finanzen.domain.Money
import com.finanzen.domain.SymbolPosition

/**
 * Formato de moneda global elegido por el usuario (Más › Moneda). El símbolo (`$`, `€`) sale de
 * `Currency.symbol`; la posición es una preferencia del usuario. Centraliza el formateo para que
 * TODO valor monetario de la app respete la misma opción. El signo `-`/`+` queda por fuera del símbolo.
 */
data class MoneyFormat(
    val position: SymbolPosition = SymbolPosition.PREFIX,
    val currencies: Map<String, Currency> = emptyMap(),
    /** "Ocultar montos" (ojo del Resumen, para toda la app): todo monto formateado sale como [MASKED_AMOUNT]. */
    val masked: Boolean = false,
    /**
     * "Mostrar decimales" (Más › Moneda). Apagado, los montos salen redondeados a la unidad
     * ("$1,235"); los guardados no cambian. Un [format] con `decimals` explícito lo ignora.
     */
    val showDecimals: Boolean = true,
) {
    fun format(amountMinor: Long, currency: String, signed: Boolean = false, decimals: Int? = null): String {
        if (masked) return MASKED_AMOUNT
        val row = currencies[currency]
        val currencyDecimals = row?.decimals?.toInt() ?: 2
        val rounded = decimals == null && !showDecimals && currencyDecimals > 0
        val effectiveDecimals = if (rounded) 0 else decimals ?: currencyDecimals
        val amount = if (rounded) roundToUnit(amountMinor, currencyDecimals) else amountMinor
        val base = Money(amount, currency).format(
            effectiveDecimals,
            row?.decimalSeparator ?: ".",
            row?.groupSeparator ?: "",
        )
        val withSign = if (signed && amount > 0) "+$base" else base
        val sym = row?.symbol ?: ""
        if (position == SymbolPosition.NONE || sym.isEmpty()) return withSign
        return if (position == SymbolPosition.SUFFIX) {
            "$withSign $sym"
        } else {
            when {
                withSign.startsWith("-") -> "-$sym${withSign.drop(1)}"
                withSign.startsWith("+") -> "+$sym${withSign.drop(1)}"
                else -> "$sym$withSign"
            }
        }
    }

    companion object {
        /** Redondea a la unidad mayor, la mitad lejos de cero; devuelve unidades enteras. */
        private fun roundToUnit(amountMinor: Long, decimals: Int): Long {
            var divisor = 1L
            repeat(decimals) { divisor *= 10 }
            val units = (kotlin.math.abs(amountMinor) + divisor / 2) / divisor
            return if (amountMinor < 0) -units else units
        }

        // El legado "auto" (opción "Automático", retirada de la UI) migra a PREFIX al leerse.
        fun parse(raw: String): SymbolPosition = when (raw.lowercase()) {
            "suffix" -> SymbolPosition.SUFFIX
            "none" -> SymbolPosition.NONE
            else -> SymbolPosition.PREFIX
        }
    }
}

val LocalMoneyFormat = staticCompositionLocalOf { MoneyFormat() }

/** Lo que se muestra en lugar de un monto cuando el usuario los oculta. */
const val MASKED_AMOUNT = "******"

/** Convención de fecha (orden + nombres de mes) de la moneda base actual. Ver [CURRENCY_LOCALE_INFO]. */
val LocalDateLocale = staticCompositionLocalOf { DEFAULT_LOCALE_INFO }

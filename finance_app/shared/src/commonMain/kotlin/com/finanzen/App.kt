package com.finanzen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.finanzen.data.CURRENCY_LOCALE_INFO
import com.finanzen.data.DEFAULT_LOCALE_INFO
import com.finanzen.ui.navigation.AppNav
import com.finanzen.ui.screens.LockScreen
import com.finanzen.ui.theme.FinanZenTheme
import com.finanzen.ui.theme.LocalDateLocale
import com.finanzen.ui.theme.LocalMoneyFormat
import com.finanzen.ui.theme.MoneyFormat
import com.finanzen.viewmodel.LockState
import com.finanzen.viewmodel.SecurityViewModel
import com.finanzen.viewmodel.SettingsViewModel
import org.koin.compose.koinInject

@Composable
fun App() {
    val settingsVm: SettingsViewModel = koinInject()
    val accent by settingsVm.accent.collectAsState()
    val symbolPos by settingsVm.symbolPosition.collectAsState()
    val baseCurrency by settingsVm.baseCurrency.collectAsState()
    val reduceMotion by settingsVm.reduceMotion.collectAsState()
    val hideAmounts by settingsVm.hideAmounts.collectAsState()
    val showDecimals by settingsVm.showDecimals.collectAsState()
    // Formato de moneda global (símbolo desde Currency.symbol + posición elegida) para toda la app.
    // "Ocultar montos" (ojo del Resumen) aplica a toda la app, no solo al Resumen. Los campos de
    // monto no pasan por format(), así que al escribir se sigue viendo la cifra.
    val moneyFormat = remember(symbolPos, settingsVm.currencies, hideAmounts, showDecimals) {
        MoneyFormat(symbolPos, settingsVm.currencies.associateBy { it.code }, masked = hideAmounts, showDecimals = showDecimals)
    }
    // Convención de fecha (orden + idioma de mes) derivada de la moneda base, para toda la app.
    val dateLocale = remember(baseCurrency) {
        CURRENCY_LOCALE_INFO[baseCurrency] ?: DEFAULT_LOCALE_INFO
    }
    val themeMode by settingsVm.themeMode.collectAsState()
    FinanZenTheme(themeMode = themeMode, accent = accent, reduceMotion = reduceMotion) {
        CompositionLocalProvider(LocalMoneyFormat provides moneyFormat, LocalDateLocale provides dateLocale) {
            val securityVm: SecurityViewModel = koinInject()
            val lockState by securityVm.state.collectAsState()
            when (lockState) {
                LockState.Locked -> LockScreen(securityVm)
                LockState.Unlocked -> AppNav()
            }
        }
    }
}

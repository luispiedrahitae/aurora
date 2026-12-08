package com.finanzen.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.finanzen.ui.theme.LocalFinanceColors
import com.finanzen.ui.theme.LocalMoneyFormat
import com.finanzen.ui.theme.LocalSageType
import com.finanzen.ui.theme.LocalSpacing
import com.finanzen.viewmodel.AccountBar
import kotlin.math.abs

/**
 * "Tus cuentas": nombre + saldo por fila, con una barra delgada debajo dimensionada al %
 * del saldo (en valor absoluto) frente a la cuenta con mayor saldo — igual que `Sage.dc.html`
 * (lista vertical con barra de progreso, sin avatares ni scroll horizontal).
 */
@Composable
fun AccountBalanceBars(accounts: List<AccountBar>, currency: String, modifier: Modifier = Modifier) {
    if (accounts.isEmpty()) return
    val fmt = LocalMoneyFormat.current
    val spacing = LocalSpacing.current
    val maxAbs = accounts.maxOf { abs(it.balanceMinor) }.coerceAtLeast(1L)

    FinanceCard(modifier = modifier.semantics { contentDescription = "Tus cuentas" }) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
            accounts.forEach { acc ->
                val fraction = (abs(acc.balanceMinor).toFloat() / maxAbs.toFloat()).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        Text(
                            acc.name,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        FitText(
                            fmt.format(acc.balanceMinor, currency, signed = true),
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium,
                            color = balanceColor(acc.balanceMinor),
                        )
                    }
                    // Saldo negativo (deuda) en el tono de gasto: la barra usa valor absoluto y sin esto se veía igual que un saldo a favor.
                    ProgressBar(fraction, color = if (acc.balanceMinor < 0) LocalFinanceColors.current.expense else MaterialTheme.colorScheme.primary)
                }
            }
            // Sin esto la barra no decía qué mide, y una tarjeta con mucha deuda salía llena sin explicación.
            Text(
                "Cada barra compara el saldo con el de la cuenta más grande. En el color de los gastos, lo que debes.",
                style = LocalSageType.current.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

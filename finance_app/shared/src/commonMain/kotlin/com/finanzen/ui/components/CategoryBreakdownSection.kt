package com.finanzen.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.finanzen.ui.icons.LucideIcons
import com.finanzen.ui.theme.LocalFinanceColors
import com.finanzen.ui.theme.LocalMoneyFormat
import com.finanzen.ui.theme.LocalSpacing
import com.finanzen.viewmodel.CategorySlice
import com.finanzen.viewmodel.CategorySpend

/**
 * Sección "Gastos por categoría": donut de vistazo rápido (máx. 6 porciones, ver
 * [CategoryDonutChart]) y lista completa expandible con desglose por subcategoría, para el
 * período que ya tenga resuelto la pantalla que la aloja (el mes seleccionado en Análisis, el año
 * seleccionado en Resumen — sin un selector de periodo propio y duplicado). Mismo componente en
 * ambas pantallas, para que lean igual (DESIGN.md, "Trust through consistency").
 */
@Composable
fun CategoryBreakdownSection(spend: List<CategorySpend>, currency: String, modifier: Modifier = Modifier) {
    val spacing = LocalSpacing.current

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.md)) {
        if (spend.isEmpty()) {
            EmptyState(
                icon = LucideIcons.PieChart,
                title = "Sin gastos en este período",
                subtitle = "Añade movimientos desde la pestaña Movimientos.",
                modifier = Modifier.padding(spacing.xl),
            )
        } else {
            // Una sola tarjeta con filas y divisores (antes una tarjeta por categoría: 8 bloques pesados).
            GroupCard {
                spend.forEachIndexed { index, item ->
                    if (index > 0) RowDivider()
                    CategoryBreakdownRow(item, currency)
                }
            }
        }
    }
}

/** Fila de categoría (reusa [CategoryProgressRow]); si tiene subcategorías, es tocable y revela su
 * desglose, alineado con el inicio/fin de la barra (no indentado). Sin subcategorías, el chevron se
 * omite pero su espacio se reserva igual, para que la barra mida lo mismo en ambos casos. */
@Composable
private fun CategoryBreakdownRow(spend: CategorySpend, currency: String) {
    var expanded by remember(spend.name) { mutableStateOf(false) }
    val expandable = spend.subcategories.isNotEmpty()
    val spacing = LocalSpacing.current

    val rowModifier = if (expandable) Modifier.rowClickable({ expanded = !expanded }, label = if (expanded) "Contraer" else "Expandir") else Modifier
    Box(rowModifier.fillMaxWidth().padding(vertical = spacing.md)) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                CategoryProgressRow(
                    name = spend.name,
                    amountMinor = spend.amountMinor,
                    currency = currency,
                    pct = spend.pct,
                    modifier = Modifier.weight(1f),
                )
                // Tamaño reservado siempre (haya o no chevron), para que la barra mida el mismo
                // ancho disponible con o sin subcategorías — si no, una fila sin chevron estira su
                // barra más que una con chevron y quedan desalineadas entre sí.
                Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                    if (expandable) {
                        Icon(
                            if (expanded) LucideIcons.ChevronUp else LucideIcons.ChevronDown,
                            contentDescription = if (expanded) "Contraer" else "Expandir",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            if (expanded) {
                // Mismo Row de dos columnas que el header (contenido + carril de 24dp) para que el
                // nombre de cada subcategoría arranque donde arranca la barra, y el monto termine
                // donde termina la barra — no donde termina la tarjeta completa.
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        spend.subcategories.forEach { sub -> SubcategoryRow(sub, currency) }
                    }
                    Spacer(modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

/** Fila liviana de subcategoría: nombre + monto — la jerarquía se marca con tamaño, no con color. */
@Composable
private fun SubcategoryRow(slice: CategorySlice, currency: String) {
    val fmt = LocalMoneyFormat.current
    val spacing = LocalSpacing.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Text(slice.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        FitText(
            fmt.format(slice.amountMinor, currency),
            style = MaterialTheme.typography.labelSmall,
            color = LocalFinanceColors.current.expense,
        )
    }
}

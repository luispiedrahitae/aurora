package com.finanzen.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.finanzen.ui.icons.LucideIcons
import com.finanzen.ui.theme.LocalFinanceColors
import com.finanzen.ui.theme.LocalSageType
import com.finanzen.ui.theme.LocalSpacing
import com.finanzen.ui.theme.motionTween

/**
 * Medidor compacto de la tasa de ahorro (círculo de 64dp + texto al lado), igual que
 * `Sage.dc.html`: anillo de progreso (verde ingreso) sobre pista neutra, porcentaje en el centro.
 * Tocar la tarjeta abre un diálogo para editar la meta.
 */
@Composable
fun SavingsRateGauge(savingsRate: Float, goalPct: Long, onGoalChange: (Long) -> Unit, modifier: Modifier = Modifier) {
    val spacing = LocalSpacing.current
    val finance = LocalFinanceColors.current
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    // El anillo no puede pintar un déficit (no hay barrido negativo): se recorta a 0. El número sí
    // muestra la tasa real, incluida negativa — aplanarla a 0% escondería que el mes fue deficitario.
    val arcTarget = savingsRate.coerceIn(0f, 1f)
    val animated by animateFloatAsState(targetValue = arcTarget, animationSpec = motionTween(600))
    val pctInt = (savingsRate.coerceAtMost(1f) * 100).toInt()
    val pctLabel = savingsRateLabel(savingsRate)
    val valueColor = if (pctInt < 0) finance.expense else finance.income
    var showGoalDialog by remember { mutableStateOf(false) }

    FinanceCard(
        modifier = modifier.semantics {
            contentDescription = "Tasa de ahorro: $pctInt por ciento. Meta $goalPct por ciento. Toca para editar la meta."
        },
        onClick = { showGoalDialog = true },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
            // Sage.dc.html: anillo conic-gradient de 84px con un círculo hueco de 64px encima (del
            // mismo tono que la tarjeta) — no un solo trazo de 64px total como antes, que quedaba
            // chico y sin el hueco central del diseño original.
            Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(84.dp)) {
                    val strokeW = 10.dp.toPx()
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokeW, cap = StrokeCap.Butt),
                    )
                    drawArc(
                        color = finance.income,
                        startAngle = -90f,
                        sweepAngle = 360f * animated,
                        useCenter = false,
                        style = Stroke(width = strokeW, cap = StrokeCap.Butt),
                    )
                }
                Box(
                    Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    // Un déficit enorme ("-99900%") no cabía en el círculo de 64 dp.
                    FitText(
                        pctLabel,
                        Modifier.padding(horizontal = 6.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = valueColor,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "META DE AHORRO",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "$goalPct %",
                    style = LocalSageType.current.amountLg,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                // Nombra el número del anillo: sin esto había dos porcentajes y solo uno con etiqueta.
                Text(
                    // Un estado que se entiende sin leer el anillo (antes "Tu ahorro actual: -165%").
                    when {
                        savingsRate < 0f -> "Gastaste más de lo que ganaste"
                        pctInt >= goalPct -> "Cumpliste tu meta: ahorras $pctLabel"
                        else -> "Vas en $pctLabel"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Pista visible de que la tarjeta se toca para editar la meta (antes solo en semántica).
            Icon(LucideIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (showGoalDialog) {
        SavingsGoalDialog(goalPct = goalPct, onChange = onGoalChange, onDismiss = { showGoalDialog = false })
    }
}

/** Editor de la meta de ahorro: pasos de 5 puntos porcentuales, persiste en cada toque. */
@Composable
private fun SavingsGoalDialog(goalPct: Long, onChange: (Long) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Meta de ahorro") },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { onChange((goalPct - 5).coerceAtLeast(0)) }, enabled = goalPct > 0) {
                    Icon(LucideIcons.Minus, contentDescription = "Reducir meta")
                }
                Text(
                    "$goalPct %",
                    style = LocalSageType.current.amountLg,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                IconButton(onClick = { onChange((goalPct + 5).coerceAtMost(100)) }, enabled = goalPct < 100) {
                    Icon(LucideIcons.Plus, contentDescription = "Aumentar meta")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Listo") } },
    )
}

/** Tasa de ahorro como texto ("25%", "-40%"). Por debajo de −999 % se muestra "<-999%": más allá de
 * eso el número no dice nada útil y no cabe en el anillo. */
internal fun savingsRateLabel(rate: Float): String {
    val pct = (rate.coerceAtMost(1f) * 100).toInt()
    return if (pct < MIN_SHOWN_PCT) "<$MIN_SHOWN_PCT%" else "$pct%"
}

private const val MIN_SHOWN_PCT = -999

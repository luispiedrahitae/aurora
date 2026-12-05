package com.finanzen.domain

/**
 * Plan de un fondo real a plazo fijo con cuota fija (p. ej. un ahorro programado): [termMonths]
 * cuotas de [installmentMinor], una por mes desde [startEpochDay] (mismo día de mes, recortado en
 * meses cortos), y vencimiento un mes después de la última cuota.
 *
 * La proyección al vencimiento reutiliza [FundProjector] con aporte al inicio de cada mes: la
 * primera cuota crece [termMonths] meses y la última uno, sin comisiones.
 */
data class FundSchedule(
    val startEpochDay: Long,
    val termMonths: Int,
    val installmentMinor: Long,
    val annualRate: Double,
) {
    /** Fecha de vencimiento: [termMonths] meses después del inicio. */
    val maturityEpochDay: Long get() = InstallmentMath.installmentDueDate(startEpochDay, termMonths.toLong())

    /** Fecha de la cuota [index] (0-based). */
    fun installmentDate(index: Int): Long = InstallmentMath.installmentDueDate(startEpochDay, index.toLong())

    /** Cuotas cuya fecha ya llegó a [todayEpochDay] (0 antes del inicio, como máximo [termMonths]). */
    fun installmentsDue(todayEpochDay: Long): Int {
        if (todayEpochDay < startEpochDay) return 0
        val elapsed = InstallmentMath.elapsedInstallments(startEpochDay, todayEpochDay, termMonths.toLong())
        return (elapsed + 1).coerceAtMost(termMonths.toLong()).toInt()
    }

    /** Lo que deberías llevar aportado a [todayEpochDay] según el plan. */
    fun expectedContributedMinor(todayEpochDay: Long): Long = installmentsDue(todayEpochDay) * installmentMinor

    /** Ya llegó la fecha de vencimiento. */
    fun isMatured(todayEpochDay: Long): Boolean = todayEpochDay >= maturityEpochDay

    /** Una cuota con esta fecha entra en el plan (las posteriores a la última no se registran). */
    fun includes(epochDay: Long): Boolean = epochDay < maturityEpochDay

    /** Entradas de la proyección, para validarlas o proyectar. */
    val projectionInput: ProjectionInput get() = ProjectionInput(0, installmentMinor, termMonths, annualRate)

    /** Errores del plan (mismos mensajes y límites del simulador); vacía si es válido. */
    fun validate(): List<String> = FundProjector.validate(projectionInput)

    /** Saldo estimado al vencimiento si pagas todas las cuotas a tiempo; null si el plan no es válido. */
    fun projectedAtMaturityMinor(): Long? = if (validate().isEmpty()) FundProjector.project(projectionInput).finalBalanceMinor else null

    companion object {
        /** El plan de un fondo si tiene plazo y tasa guardados; null si es un fondo sin plazo. */
        fun of(startEpochDay: Long, termMonths: Long?, installmentMinor: Long, annualRate: Double?): FundSchedule? {
            if (termMonths == null || annualRate == null || termMonths <= 0) return null
            return FundSchedule(startEpochDay, termMonths.toInt(), installmentMinor, annualRate)
        }
    }
}

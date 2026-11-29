package com.finanzen.viewmodel

import com.finanzen.data.AccountRepository
import com.finanzen.data.CardRepository
import com.finanzen.data.InstallmentPlanRepository
import com.finanzen.data.SettingsRepository
import com.finanzen.data.TransactionRepository
import com.finanzen.domain.InstallmentMath
import com.finanzen.domain.nextDayOfMonth
import com.finanzen.platform.NotificationScheduler
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/**
 * Pone al día las tarjetas de crédito al arrancar la app (ver `AppModule.kt`) y al abrir Cuentas:
 * - registra las cuotas vencidas de cada plan activo (antes solo pasaba al abrir Cuentas, así que el
 *   Resumen y Presupuestos no veían las cuotas del mes hasta entrar a esa pantalla);
 * - reprograma los recordatorios de corte y pago para su próxima fecha (antes se programaban una sola
 *   vez al crear la tarjeta y dejaban de sonar después del primer mes).
 */
class CardCatchUp(
    private val accountRepo: AccountRepository,
    private val cardRepo: CardRepository,
    private val planRepo: InstallmentPlanRepository,
    private val txRepo: TransactionRepository,
    private val settingsRepo: SettingsRepository,
    private val scheduler: NotificationScheduler,
) {
    fun run() {
        postDueInstallments()
        rescheduleReminders()
    }

    /**
     * Genera las cuotas 2..N pendientes de cada plan activo hasta hoy. La cuota 1 ya se registró al
     * crear el plan (`TransactionsViewModel.maybeCreatePlan`). Idempotente: cuenta las ya registradas.
     */
    fun postDueInstallments() {
        val today = todayEpochDay()
        val accountsById = accountRepo.allIncludingArchived().associateBy { it.id }
        cardRepo.all().forEach { card ->
            val account = accountsById[card.accountId] ?: return@forEach
            planRepo.activeByCard(card.id).forEach { plan ->
                val target = (InstallmentMath.elapsedInstallments(plan.startDate, today, plan.installments) + 1)
                    .coerceAtMost(plan.installments)
                val posted = txRepo.countForPlan(plan.id)
                for (i in posted until target) {
                    txRepo.add(
                        accountId = account.id,
                        categoryId = plan.categoryId,
                        amountMinor = InstallmentMath.installmentAmountMinor(plan.totalAmountMinor, plan.installments, plan.interestRate, i),
                        currency = account.currency,
                        epochDay = InstallmentMath.installmentDueDate(plan.startDate, i),
                        note = plan.description,
                        kind = "EXPENSE",
                        installmentPlanId = plan.id,
                    )
                }
            }
        }
    }

    /** Programa el próximo corte y pago de todas las tarjetas, si el usuario activó esos avisos. */
    fun rescheduleReminders() {
        if (!settingsRepo.cardNotificationsEnabled()) return
        val accountsById = accountRepo.all().associateBy { it.id }
        cardRepo.all().forEach { card ->
            val account = accountsById[card.accountId] ?: return@forEach
            scheduleReminders(account.id, account.name, card.cutoffDay, card.dueDay)
        }
    }

    /** Cancela los avisos de corte y pago de todas las tarjetas (al desactivarlos en Ajustes). */
    fun cancelReminders() {
        cardRepo.all().forEach { card -> cancelReminders(card.accountId) }
    }

    /** Cancela los avisos de la tarjeta de [accountId] (al borrar o archivar su cuenta). */
    fun cancelReminders(accountId: Long) {
        scheduler.cancel(CUTOFF_NOTIF_BASE + accountId)
        scheduler.cancel(DUE_NOTIF_BASE + accountId)
    }

    fun scheduleReminders(accountId: Long, name: String, cutoffDay: Long?, dueDay: Long?) {
        if (!settingsRepo.cardNotificationsEnabled()) return
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        cutoffDay?.let {
            scheduler.scheduleReminder(CUTOFF_NOTIF_BASE + accountId, "Corte de $name", "Hoy es el corte de tu tarjeta.", nextDayOfMonth(it.toInt(), today).toEpochDays())
        }
        dueDay?.let {
            scheduler.scheduleReminder(DUE_NOTIF_BASE + accountId, "Pago de $name", "Hoy vence el pago de tu tarjeta.", nextDayOfMonth(it.toInt(), today).toEpochDays())
        }
    }

    private fun todayEpochDay(): Long = Clock.System.todayIn(TimeZone.currentSystemDefault()).toEpochDays()

    private companion object {
        const val CUTOFF_NOTIF_BASE = 2_000_000L
        const val DUE_NOTIF_BASE = 3_000_000L
    }
}

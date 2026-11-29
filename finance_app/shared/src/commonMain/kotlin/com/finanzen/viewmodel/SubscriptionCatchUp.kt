package com.finanzen.viewmodel

import com.finanzen.data.AccountRepository
import com.finanzen.data.SubscriptionRepository
import com.finanzen.data.TransactionRepository
import com.finanzen.db.Subscription
import com.finanzen.domain.RecurrenceSchedule
import com.finanzen.platform.NotificationScheduler
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/**
 * Cobra las suscripciones vencidas. Compartida entre el catch-up de arranque de la app (ver
 * `AppModule.kt`, `single(createdAtStart = true)`) y `SubscriptionsViewModel` (al abrir la
 * pantalla o al crear una suscripción nueva) para no duplicar la lógica.
 */
class SubscriptionCatchUp(
    private val subsRepo: SubscriptionRepository,
    private val accountRepo: AccountRepository,
    private val txRepo: TransactionRepository,
    private val scheduler: NotificationScheduler,
) {
    /** Registra como gasto cada cobro vencido y avanza la fecha hasta dejarla en el futuro. Idempotente. */
    fun run() {
        subsRepo.activeNow().forEach { runFor(it) }
    }

    /**
     * [snapshot] puede venir desactualizado (la pantalla y el arranque de la app lo llaman cada uno
     * con su copia): por eso se relee la fila y se cobra dentro de una sola transacción. Antes, dos
     * llamadas con la misma copia cobraban dos veces, y un fallo a mitad dejaba cobros registrados
     * sin avanzar la fecha (se repetían en el siguiente arranque).
     */
    fun runFor(snapshot: Subscription) {
        val today = todayEpochDay()
        val (s, next) = subsRepo.inTransaction {
            val current = subsRepo.byId(snapshot.id)?.takeIf { it.active == 1L } ?: return@inTransaction null
            val due = RecurrenceSchedule.occurrencesDueUpTo(current.nextChargeDate, today, current.frequency, current.intervalCount)
            due.dates.forEach { chargeDay ->
                txRepo.add(
                    accountId = current.accountId ?: accountRepo.ensureAny().id,
                    categoryId = current.categoryId,
                    amountMinor = current.amountMinor,
                    currency = current.currency,
                    epochDay = chargeDay,
                    note = current.name,
                    kind = "EXPENSE",
                    subscriptionId = current.id,
                )
            }
            if (due.next != current.nextChargeDate) {
                subsRepo.updateNextCharge(current.id, due.next)
            }
            current to due.next
        } ?: return
        // Se reprograma siempre (no solo cuando avanza la fecha) para que una suscripción recién
        // creada con fecha futura también tenga su primer recordatorio agendado: scheduleReminder
        // es idempotente (WorkManager con ExistingWorkPolicy.REPLACE en Android), así que no hay
        // costo por repetirlo cuando due.next no cambió.
        scheduler.scheduleReminder(
            id = s.id,
            title = s.name,
            body = "Próximo cobro en ${s.remindDaysBefore} día(s)",
            atEpochDay = next - s.remindDaysBefore,
        )
    }

    private fun todayEpochDay(): Long = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.toEpochDays()
}

package com.finanzen.data

import kotlinx.serialization.Serializable

/** Snapshot completo de la DB para backup. Versión 1: schema actual. */
@Serializable
data class BackupSnapshot(
    val version: Int = 1,
    val createdAt: Long,
    val currencies: List<CurrencyDto>,
    val accounts: List<AccountDto>,
    val cards: List<CardDto>,
    val categories: List<CategoryDto>,
    val transactions: List<TransactionDto>,
    val installmentPlans: List<InstallmentPlanDto>,
    val subscriptions: List<SubscriptionDto>,
    val investments: List<InvestmentDto> = emptyList(),
    val budgets: List<BudgetDto>,
    val settings: List<SettingDto>,
    // Desde la versión 2 de la BD; las copias anteriores no lo traen y se restauran con la lista vacía.
    val fundSimulations: List<FundSimulationDto> = emptyList(),
)

@Serializable data class CurrencyDto(
    val code: String,
    val symbol: String,
    val decimals: Long,
    val rateToBase: Double,
    val name: String = "",
    val decimalSeparator: String = ",",
    val groupSeparator: String = ".",
)

@Serializable data class AccountDto(
    val id: Long,
    val name: String,
    val type: String,
    val currency: String,
    val openingBalanceMinor: Long,
    val color: Long,
    val archived: Long,
)

@Serializable data class CardDto(
    val id: Long,
    val accountId: Long,
    val last4: String,
    val network: String,
    val creditLimitMinor: Long?,
    val cutoffDay: Long?,
    val dueDay: Long?,
    val interestRate: Double? = null,
)

@Serializable data class CategoryDto(
    val id: Long,
    val parentId: Long?,
    val name: String,
    val icon: String,
    val color: Long,
    val kind: String,
)

@Serializable data class TransactionDto(
    val id: Long,
    val accountId: Long,
    val categoryId: Long?,
    val amountMinor: Long,
    val currency: String,
    val date: Long,
    val note: String,
    val kind: String,
    val transferAccountId: Long?,
    val installmentPlanId: Long?,
    val investmentId: Long? = null,
    val subscriptionId: Long? = null,
)

@Serializable data class InstallmentPlanDto(
    val id: Long,
    val cardId: Long,
    val categoryId: Long?,
    val totalAmountMinor: Long,
    val installments: Long,
    val interestRate: Double,
    val startDate: Long,
    val description: String,
    val settled: Long,
)

@Serializable data class SubscriptionDto(
    val id: Long,
    val name: String,
    val amountMinor: Long,
    val currency: String,
    val categoryId: Long?,
    val accountId: Long?,
    val frequency: String,
    val intervalCount: Long,
    val nextChargeDate: Long,
    val remindDaysBefore: Long,
    val active: Long,
)

@Serializable data class InvestmentDto(
    val id: Long,
    val name: String,
    val amountMinor: Long,
    val currency: String,
    val accountId: Long?,
    val categoryId: Long?,
    val periodic: Long,
    val frequency: String?,
    val intervalCount: Long?,
    val nextContributionDate: Long?,
    val startDate: Long,
    val status: String,
    val withdrawnAmountMinor: Long?,
    val closedDate: Long?,
    val yieldMinor: Long?,
    // Plazo fijo (migración 2.sqm): las copias anteriores no los traen y se restauran sin plazo.
    val termMonths: Long? = null,
    val annualRate: Double? = null,
)

@Serializable data class BudgetDto(val id: Long, val categoryId: Long, val periodMonth: Long, val limitMinor: Long)

@Serializable data class SettingDto(val key: String, val value: String)

@Serializable data class FundSimulationDto(
    val id: Long,
    val name: String,
    val currency: String,
    val initialMinor: Long,
    val monthlyMinor: Long,
    val months: Long,
    val rateMode: String,
    val rateConservative: Double,
    val rateModerate: Double,
    val rateAggressive: Double,
    val rateFixed: Double,
    val adminFee: Double,
    val contributionFee: Double,
    val createdAt: Long,
)

/** Envelope cifrado escrito al disco. Self-describing; cualquier actual de BackupCrypto puede leerlo. */
@Serializable
data class EncryptedEnvelope(
    val v: Int = 1,
    val s: String, // salt hex
    val i: String, // iv hex
    val c: String, // ciphertext base64
    val it: Int = 600_000, // PBKDF2 iterations usadas para este envelope
)

package com.simpleopen.finance.domain.model

import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.RoundingMode

@Serializable
enum class LedgerSpace {
    PERSONAL,
    PROFESSIONAL,
}

enum class SpaceFilter {
    ALL,
    PERSONAL,
    PROFESSIONAL,
    ;

    fun matches(space: LedgerSpace): Boolean = when (this) {
        ALL -> true
        PERSONAL -> space == LedgerSpace.PERSONAL
        PROFESSIONAL -> space == LedgerSpace.PROFESSIONAL
    }

    fun defaultSpace(): LedgerSpace = when (this) {
        PROFESSIONAL -> LedgerSpace.PROFESSIONAL
        ALL, PERSONAL -> LedgerSpace.PERSONAL
    }
}

@Serializable
enum class AccountType {
    CASH,
    CHECKING,
    SAVINGS,
    CREDIT,
    INVESTMENT,
    OTHER,
}

@Serializable
enum class TransactionType {
    EXPENSE,
    INCOME,
    TRANSFER,
}

@Serializable
enum class CategoryType {
    EXPENSE,
    INCOME,
}

@Serializable
enum class RecurrenceFrequency {
    DAILY,
    WEEKLY,
    BIWEEKLY,
    MONTHLY,
    YEARLY,
}

enum class PlantStage {
    SEED,
    SPROUT,
    STEM,
    BUD,
    BLOOM,
    ;

    companion object {
        fun fromPercent(percent: Int): PlantStage = when {
            percent <= 0 -> SEED
            percent < 25 -> SPROUT
            percent < 60 -> STEM
            percent < 100 -> BUD
            else -> BLOOM
        }
    }
}

data class AccountWithBalance(
    val id: Long,
    val name: String,
    val space: LedgerSpace,
    val type: AccountType,
    val initialBalanceMinor: Long,
    val currentBalanceMinor: Long,
    val iconKey: String,
    val colorArgb: Long,
    val isArchived: Boolean,
)

data class TransactionDetail(
    val id: Long,
    val space: LedgerSpace,
    val type: TransactionType,
    val amountMinor: Long,
    val originalCurrencyCode: String?,
    val originalAmountMinor: Long?,
    val exchangeRateMicros: Long?,
    val accountId: Long,
    val accountName: String,
    val destinationAccountId: Long?,
    val destinationAccountName: String?,
    val categoryId: Long?,
    val categoryName: String?,
    val categoryIconKey: String?,
    val categoryColorArgb: Long?,
    val savingsGoalId: Long?,
    val title: String,
    val note: String,
    val timestampEpochMillis: Long,
    val recurringRuleId: Long?,
)

data class BudgetStatus(
    val budgetId: Long,
    val space: LedgerSpace,
    val categoryId: Long,
    val categoryName: String,
    val categoryIconKey: String,
    val categoryColorArgb: Long,
    val yearMonth: String,
    val limitMinor: Long,
    val spentMinor: Long,
) {
    val ratio: Float
        get() = if (limitMinor <= 0L) 0f else (spentMinor.toFloat() / limitMinor.toFloat())

    val remainingMinor: Long
        get() = limitMinor - spentMinor

    val isWarning: Boolean
        get() = ratio >= 0.8f && ratio < 1.0f

    val isExceeded: Boolean
        get() = spentMinor > limitMinor
}

data class SavingsGoalProgress(
    val id: Long,
    val space: LedgerSpace,
    val name: String,
    val targetAmountMinor: Long,
    val savedAmountMinor: Long,
    val linkedAccountId: Long?,
    val targetEpochDay: Long?,
    val colorArgb: Long,
    val isCompleted: Boolean,
) {
    val ratio: Float
        get() = if (targetAmountMinor <= 0L) 0f else (savedAmountMinor.toFloat() / targetAmountMinor.toFloat()).coerceIn(0f, 1f)

    val percent: Int
        get() {
            if (targetAmountMinor <= 0L || savedAmountMinor <= 0L) return 0
            return BigDecimal.valueOf(savedAmountMinor)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(targetAmountMinor), 0, RoundingMode.DOWN)
                .toInt()
                .coerceAtLeast(0)
        }

    val stage: PlantStage
        get() = PlantStage.fromPercent(percent)
}

data class CategorySpending(
    val categoryId: Long,
    val categoryName: String,
    val iconKey: String,
    val colorArgb: Long,
    val totalMinor: Long,
    val share: Float,
)

package com.simpleopen.finance.domain.model

import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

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

object MoneyFormatter {
    const val RATE_SCALE = 1_000_000L

    val commonCurrencies: List<String> = listOf(
        "MXN", "USD", "EUR", "GBP", "CAD", "COP", "ARS", "CLP", "PEN", "BRL", "JPY", "CHF", "AUD",
    )

    fun formatMinor(
        amountMinor: Long,
        currencyCode: String,
        locale: Locale = Locale.getDefault(),
        showPlusSign: Boolean = false,
    ): String {
        val formatter = NumberFormat.getCurrencyInstance(locale)
        val currency = runCatching { Currency.getInstance(currencyCode) }.getOrNull()
        val fractionDigits = currency?.defaultFractionDigits?.takeIf { it >= 0 } ?: 2
        if (currency != null) {
            formatter.currency = currency
        }
        formatter.maximumFractionDigits = fractionDigits
        formatter.minimumFractionDigits = fractionDigits
        val divisor = BigDecimal.TEN.pow(fractionDigits)
        val decimal = BigDecimal.valueOf(amountMinor).divide(divisor, fractionDigits, RoundingMode.HALF_UP)
        val formatted = formatter.format(decimal)
        return if (showPlusSign && amountMinor > 0L) "+$formatted" else formatted
    }

    fun minorToEditableString(amountMinor: Long, currencyCode: String): String {
        val fractionDigits = fractionDigitsFor(currencyCode)
        val divisor = BigDecimal.TEN.pow(fractionDigits)
        return BigDecimal.valueOf(amountMinor)
            .divide(divisor, fractionDigits, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }

    fun parseToMinor(raw: String, currencyCode: String): Long? {
        val decimal = parseFlexibleDecimal(raw) ?: return null
        val fractionDigits = fractionDigitsFor(currencyCode)
        val multiplier = BigDecimal.TEN.pow(fractionDigits)
        return runCatching {
            decimal.multiply(multiplier).setScale(0, RoundingMode.HALF_UP).longValueExact()
        }.getOrNull()
    }

    fun parseRateToMicros(raw: String): Long? {
        val decimal = parseFlexibleDecimal(raw) ?: return null
        if (decimal <= BigDecimal.ZERO) return null
        return runCatching {
            decimal.multiply(BigDecimal.valueOf(RATE_SCALE))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        }.getOrNull()
    }

    fun formatRateMicros(rateMicros: Long): String {
        return BigDecimal.valueOf(rateMicros)
            .divide(BigDecimal.valueOf(RATE_SCALE), 6, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }

    fun convertForeignToMainMinor(
        foreignAmountMinor: Long,
        foreignCurrencyCode: String,
        mainCurrencyCode: String,
        rateToMainMicros: Long,
    ): Long {
        if (foreignAmountMinor <= 0L || rateToMainMicros <= 0L) return 0L
        val foreignDigits = fractionDigitsFor(foreignCurrencyCode)
        val mainDigits = fractionDigitsFor(mainCurrencyCode)
        val foreignMajor = BigDecimal.valueOf(foreignAmountMinor)
            .divide(BigDecimal.TEN.pow(foreignDigits), 8, RoundingMode.HALF_UP)
        val rate = BigDecimal.valueOf(rateToMainMicros)
            .divide(BigDecimal.valueOf(RATE_SCALE), 8, RoundingMode.HALF_UP)
        val mainMajor = foreignMajor.multiply(rate)
        return runCatching {
            mainMajor.multiply(BigDecimal.TEN.pow(mainDigits))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        }.getOrDefault(0L)
    }

    private fun fractionDigitsFor(currencyCode: String): Int =
        runCatching { Currency.getInstance(currencyCode).defaultFractionDigits }
            .getOrDefault(2)
            .coerceAtLeast(0)

    /**
     * Parses user-entered decimal strings with optional spaces and locale-style thousands/decimal separators
     * (e.g. "1,234.56", "1.234,56", "150,50", "150.50", "1 200").
     */
    private fun parseFlexibleDecimal(raw: String): BigDecimal? {
        val compact = raw.trim().replace(" ", "").replace("\u00A0", "")
        if (compact.isEmpty()) return null
        val lastDot = compact.lastIndexOf('.')
        val lastComma = compact.lastIndexOf(',')
        val normalized = when {
            lastDot >= 0 && lastComma >= 0 -> {
                if (lastDot > lastComma) {
                    compact.replace(",", "")
                } else {
                    compact.replace(".", "").replace(",", ".")
                }
            }
            lastComma >= 0 -> {
                val commaCount = compact.count { it == ',' }
                val digitsAfter = compact.length - lastComma - 1
                if (commaCount > 1 || (digitsAfter == 3 && compact.substringBefore(',').isNotEmpty())) {
                    compact.replace(",", "")
                } else {
                    compact.replace(",", ".")
                }
            }
            else -> compact
        }
        return normalized.toBigDecimalOrNull()
    }
}

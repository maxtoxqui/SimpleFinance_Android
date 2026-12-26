package com.simpleopen.finance.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * Currency formatting, flexible decimal parsing, and offline foreign-exchange conversion.
 * All monetary amounts are stored and calculated in integer minor units (e.g. cents)
 * to avoid floating-point rounding drift.
 */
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

    fun formatRateMicros(rateMicros: Long): String =
        BigDecimal.valueOf(rateMicros)
            .divide(BigDecimal.valueOf(RATE_SCALE), 6, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()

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
     * Parses user-entered decimal strings with optional spaces and locale-style thousands/decimal
     * separators (e.g. "1,234.56", "1.234,56", "150,50", "150.50", "1 200").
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

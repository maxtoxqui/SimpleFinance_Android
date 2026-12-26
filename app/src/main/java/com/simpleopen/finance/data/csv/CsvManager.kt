package com.simpleopen.finance.data.csv

import com.simpleopen.finance.domain.model.LedgerSpace
import com.simpleopen.finance.domain.model.MoneyFormatter
import com.simpleopen.finance.domain.model.TransactionDetail
import com.simpleopen.finance.domain.model.TransactionType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class CsvTransactionRow(
    val dateEpochMillis: Long,
    val space: LedgerSpace,
    val type: TransactionType,
    val amountMinor: Long,
    val accountName: String,
    val destinationAccountName: String?,
    val categoryName: String?,
    val title: String,
    val note: String,
)

object CsvManager {
    private const val HEADER =
        "date,space,type,amount,account,destination_account,category,title,note"
    private const val MAX_ROWS = 50_000
    private val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun exportTransactions(
        transactions: List<TransactionDetail>,
        currencyCode: String,
    ): String {
        val sb = StringBuilder()
        sb.appendLine(HEADER)
        val zone = ZoneId.systemDefault()
        for (tx in transactions) {
            val dateStr = Instant.ofEpochMilli(tx.timestampEpochMillis)
                .atZone(zone)
                .toLocalDate()
                .format(dateFormatter)
            val amountStr = MoneyFormatter.minorToEditableString(tx.amountMinor, currencyCode)
            val cols = listOf(
                dateStr,
                tx.space.name,
                tx.type.name,
                amountStr,
                tx.accountName,
                tx.destinationAccountName.orEmpty(),
                tx.categoryName.orEmpty(),
                tx.title,
                tx.note,
            )
            sb.appendLine(cols.joinToString(",") { escapeCsvField(it) })
        }
        return sb.toString()
    }

    fun parseTransactions(
        csvContent: String,
        currencyCode: String,
        defaultAccountName: String = "Cash",
    ): List<CsvTransactionRow> {
        val sanitizedContent = csvContent.removePrefix("\uFEFF")
        val lines = parseCsvLines(sanitizedContent)
        if (lines.isEmpty()) return emptyList()

        val hasHeader = lines.first().firstOrNull()?.lowercase()?.contains("date") == true ||
            lines.first().firstOrNull()?.lowercase()?.contains("fecha") == true
        val dataLines = if (hasHeader) lines.drop(1) else lines
        val zone = ZoneId.systemDefault()
        val result = mutableListOf<CsvTransactionRow>()

        for (fields in dataLines.take(MAX_ROWS)) {
            if (fields.size < 4) continue
            // Support both 9-column format (with space) and legacy 8-column format (without space)
            val hasSpaceCol = fields.size >= 9 &&
                (fields[1].equals("PERSONAL", ignoreCase = true) ||
                    fields[1].equals("PROFESSIONAL", ignoreCase = true))

            val dateStr = fields[0].trim()
            val space = if (hasSpaceCol) {
                LedgerSpace.entries.firstOrNull { it.name.equals(fields[1].trim(), ignoreCase = true) }
                    ?: LedgerSpace.PERSONAL
            } else {
                LedgerSpace.PERSONAL
            }
            val offset = if (hasSpaceCol) 1 else 0
            val typeRaw = fields.getOrNull(1 + offset)?.trim().orEmpty()
            val amountRaw = fields.getOrNull(2 + offset)?.trim().orEmpty()
            val accountName = stripFormulaGuard(fields.getOrNull(3 + offset).orEmpty()).trim()
            val destAccountName = stripFormulaGuard(fields.getOrNull(4 + offset).orEmpty()).trim()
                .ifBlank { null }
            val categoryName = stripFormulaGuard(fields.getOrNull(5 + offset).orEmpty()).trim()
                .ifBlank { null }
            val title = stripFormulaGuard(fields.getOrNull(6 + offset).orEmpty()).trim()
            val note = stripFormulaGuard(fields.getOrNull(7 + offset).orEmpty()).trim()

            val amountMinor = MoneyFormatter.parseToMinor(amountRaw, currencyCode)?.let { kotlin.math.abs(it) }
                ?: continue
            if (amountMinor <= 0L) continue

            val type = when (typeRaw.uppercase()) {
                "INCOME", "INGRESO" -> TransactionType.INCOME
                "TRANSFER", "TRANSFERENCIA" -> TransactionType.TRANSFER
                else -> TransactionType.EXPENSE
            }
            val epochMillis = runCatching {
                LocalDate.parse(dateStr, dateFormatter)
                    .atTime(12, 0)
                    .atZone(zone)
                    .toInstant()
                    .toEpochMilli()
            }.getOrElse { System.currentTimeMillis() }

            result += CsvTransactionRow(
                dateEpochMillis = epochMillis,
                space = space,
                type = type,
                amountMinor = amountMinor,
                accountName = accountName.ifBlank { defaultAccountName },
                destinationAccountName = destAccountName,
                categoryName = categoryName,
                title = title,
                note = note,
            )
        }
        return result
    }

    /** Neutralize spreadsheet formula prefixes (=, +, -, @, tab, CR) and quote RFC-4180 fields. */
    private fun escapeCsvField(raw: String): String {
        val trimmedStart = raw.trimStart()
        val safe = if (
            trimmedStart.isNotEmpty() &&
            trimmedStart[0] in FORMULA_TRIGGER_CHARS
        ) {
            "'$raw"
        } else {
            raw
        }
        return if (safe.contains(',') || safe.contains('"') || safe.contains('\n') || safe.contains('\r')) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else {
            safe
        }
    }

    private fun stripFormulaGuard(value: String): String {
        if (value.startsWith("'")) {
            val rest = value.substring(1)
            val restTrimmed = rest.trimStart()
            if (restTrimmed.isNotEmpty() && restTrimmed[0] in FORMULA_TRIGGER_CHARS) {
                return rest
            }
        }
        return value
    }

    private val FORMULA_TRIGGER_CHARS = charArrayOf('=', '+', '-', '@', '\t', '\r')

    private fun parseCsvLines(content: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < content.length) {
            val c = content[i]
            when {
                inQuotes -> {
                    if (c == '"') {
                        if (i + 1 < content.length && content[i + 1] == '"') {
                            field.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        field.append(c)
                    }
                }
                c == '"' -> inQuotes = true
                c == ',' -> {
                    currentRow.add(field.toString())
                    field.clear()
                }
                c == '\n' -> {
                    currentRow.add(field.toString())
                    field.clear()
                    if (currentRow.any { it.isNotBlank() }) {
                        rows.add(currentRow.toList())
                    }
                    currentRow.clear()
                }
                c == '\r' -> Unit
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            if (currentRow.any { it.isNotBlank() }) {
                rows.add(currentRow.toList())
            }
        }
        return rows
    }
}

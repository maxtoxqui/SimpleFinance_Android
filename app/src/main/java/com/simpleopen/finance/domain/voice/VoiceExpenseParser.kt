package com.simpleopen.finance.domain.voice

import com.simpleopen.finance.data.local.AccountEntity
import com.simpleopen.finance.data.local.CategoryEntity
import com.simpleopen.finance.domain.model.CategoryType
import com.simpleopen.finance.domain.model.TransactionType
import java.text.Normalizer
import java.util.Locale

data class ParsedVoiceEntry(
    val rawText: String,
    val type: TransactionType,
    val amountDecimalText: String?,
    val matchedCategoryId: Long?,
    val matchedAccountId: Long?,
    val suggestedTitle: String,
)

/**
 * 100% offline, deterministic EN/ES voice dictation parser.
 * Takes recognized speech text from Android RecognizerIntent and extracts
 * transaction type, amount, matching category/account, and a clean title.
 */
object VoiceExpenseParser {
    private val incomeKeywords = listOf(
        "ingres", "cobre", "cobro", "gan", "sueldo", "salario", "recib", "pago de cliente",
        "income", "earned", "salary", "received", "paid me", "invoice", "freelance", "deposit",
    )
    private val transferKeywords = listOf(
        "transfer", "traspas", "movi", "envie a", "move to", "moved to",
    )
    private val amountRegex = Regex("""(?<!\d)(\d{1,3}(?:[,\s]\d{3})+|\d+)(?:[.,](\d{1,2}))?(?!\d)""")

    private val fillerWords = setOf(
        "gaste", "gasto", "pague", "pago", "compre", "compra", "ingrese", "ingreso", "cobre",
        "recibi", "transferi", "pesos", "dolares", "euros", "mxn", "usd", "eur",
        "en", "de", "por", "con", "para", "el", "la", "los", "las", "un", "una", "mi", "mis",
        "spent", "spend", "paid", "pay", "bought", "earned", "received", "transferred",
        "dollars", "bucks", "on", "for", "in", "with", "at", "from", "to", "a", "an", "the", "my",
    )

    private val categorySynonyms: Map<String, List<String>> = mapOf(
        "food" to listOf("comida", "restaurante", "cafe", "tacos", "cena", "desayuno", "almuerzo", "food", "lunch", "dinner", "coffee", "restaurant"),
        "groceries" to listOf("super", "supermercado", "despensa", "mercado", "groceries", "grocery", "market"),
        "transport" to listOf("uber", "taxi", "gasolina", "metro", "camion", "transporte", "bus", "gas", "fuel", "transport", "train"),
        "housing" to listOf("renta", "alquiler", "luz", "agua", "internet", "rent", "utilities", "electricity", "housing", "bill"),
        "health" to listOf("farmacia", "doctor", "medico", "salud", "dentista", "pharmacy", "health", "medical", "gym"),
        "leisure" to listOf("cine", "netflix", "spotify", "ocio", "juego", "concierto", "movie", "entertainment", "game", "leisure"),
        "shopping" to listOf("ropa", "amazon", "tienda", "compras", "shopping", "clothes", "shoes"),
        "office" to listOf("oficina", "software", "dominio", "hosting", "papeleria", "equipo", "office", "tools", "work"),
        "taxes" to listOf("impuesto", "sat", "comision", "contador", "tax", "taxes", "fee", "fees"),
        "salary" to listOf("nomina", "quincena", "salario", "sueldo", "salary", "paycheck"),
        "freelance" to listOf("cliente", "factura", "honorarios", "proyecto", "client", "invoice", "freelance"),
    )

    fun parse(
        spokenText: String,
        categories: List<CategoryEntity>,
        accounts: List<AccountEntity>,
    ): ParsedVoiceEntry {
        val cleaned = spokenText.trim()
        val normalized = normalize(cleaned)

        val type = when {
            transferKeywords.any { normalized.contains(it) } -> TransactionType.TRANSFER
            incomeKeywords.any { normalized.contains(it) } -> TransactionType.INCOME
            else -> TransactionType.EXPENSE
        }

        val amountMatch = amountRegex.find(cleaned)
        val amountDecimal = amountMatch?.let { match ->
            val intPart = match.groupValues[1].replace(",", "").replace(" ", "")
            val fracPart = match.groupValues[2]
            if (fracPart.isNotEmpty()) "$intPart.$fracPart" else intPart
        }

        val targetCatType = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        val eligibleCategories = categories.filter { it.type == targetCatType }

        val matchedCategory = if (type == TransactionType.TRANSFER) {
            null
        } else {
            eligibleCategories.firstOrNull { cat ->
                val catNorm = normalize(cat.name)
                catNorm.split(" ", "&", "/").filter { it.length >= 3 }.any { normalized.contains(it) }
            } ?: eligibleCategories.firstOrNull { cat ->
                val synonyms = categorySynonyms[cat.iconKey].orEmpty()
                synonyms.any { syn -> normalized.contains(syn) }
            }
        }

        val matchedAccount = accounts.firstOrNull { acc ->
            val accNorm = normalize(acc.name)
            accNorm.length >= 3 && normalized.contains(accNorm)
        }

        val withoutAmount = amountMatch?.let { cleaned.removeRange(it.range) } ?: cleaned
        val titleTokens = withoutAmount
            .split(Regex("""[\s,.;]+"""))
            .filter { token ->
                val normToken = normalize(token)
                normToken.isNotBlank() && normToken !in fillerWords && !normToken.all { it.isDigit() }
            }

        val suggestedTitle = titleTokens.joinToString(" ")
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            .ifBlank { matchedCategory?.name ?: cleaned }
            .take(60)

        return ParsedVoiceEntry(
            rawText = cleaned,
            type = type,
            amountDecimalText = amountDecimal,
            matchedCategoryId = matchedCategory?.id,
            matchedAccountId = matchedAccount?.id,
            suggestedTitle = suggestedTitle,
        )
    }

    private fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }
}

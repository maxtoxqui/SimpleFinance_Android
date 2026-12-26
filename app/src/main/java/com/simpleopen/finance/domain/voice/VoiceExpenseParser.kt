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
    private val incomeWordPrefixes = listOf(
        "ingres", "cobre", "cobro", "gan", "sueldo", "salario", "recib",
        "income", "earned", "salary", "received", "invoice", "freelance", "deposit",
    )
    private val incomePhrases = listOf(
        "pago de cliente", "paid me",
    )

    private val transferWordPrefixes = listOf(
        "transfer", "traspas",
    )
    private val transferExactWords = setOf(
        "movi", "movimiento",
    )
    private val transferPhrases = listOf(
        "envie a", "move to", "moved to",
    )

    private val amountRegex = Regex("""(?<!\d)(\d{1,3}(?:[,\s]\d{3})+|\d+)(?:[.,](\d{1,2}))?(?!\d)""")
    private val diacriticsRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val tokenSplitRegex = Regex("""[\s,.;:!?()]+""")

    private val fillerWords = setOf(
        "gaste", "gasto", "pague", "pago", "compre", "compra", "ingrese", "ingreso", "cobre",
        "recibi", "transferi", "pesos", "dolares", "euros", "mxn", "usd", "eur",
        "en", "de", "por", "con", "para", "el", "la", "los", "las", "un", "una", "mi", "mis",
        "spent", "spend", "paid", "pay", "bought", "earned", "received", "transferred",
        "dollars", "bucks", "on", "for", "in", "with", "at", "from", "to", "a", "an", "the", "my",
    )

    private val categorySynonyms: Map<String, Set<String>> = mapOf(
        "food" to setOf("comida", "restaurante", "cafe", "tacos", "cena", "desayuno", "almuerzo", "food", "lunch", "dinner", "coffee", "restaurant"),
        "groceries" to setOf("super", "supermercado", "despensa", "mercado", "groceries", "grocery", "market"),
        "transport" to setOf("uber", "taxi", "gasolina", "metro", "camion", "transporte", "bus", "gas", "fuel", "transport", "train"),
        "housing" to setOf("renta", "alquiler", "luz", "agua", "internet", "rent", "utilities", "electricity", "housing", "bill"),
        "health" to setOf("farmacia", "doctor", "medico", "salud", "dentista", "pharmacy", "health", "medical", "gym"),
        "leisure" to setOf("cine", "netflix", "spotify", "ocio", "juego", "concierto", "movie", "movies", "entertainment", "game", "leisure"),
        "shopping" to setOf("ropa", "amazon", "tienda", "compras", "shopping", "clothes", "shoes"),
        "office" to setOf("oficina", "software", "dominio", "hosting", "papeleria", "equipo", "office", "tools", "work"),
        "taxes" to setOf("impuesto", "impuestos", "sat", "comision", "contador", "tax", "taxes", "fee", "fees"),
        "salary" to setOf("nomina", "quincena", "salario", "sueldo", "salary", "paycheck"),
        "freelance" to setOf("cliente", "factura", "honorarios", "proyecto", "client", "invoice", "freelance"),
    )

    fun parse(
        spokenText: String,
        categories: List<CategoryEntity>,
        accounts: List<AccountEntity>,
    ): ParsedVoiceEntry {
        val cleaned = spokenText.trim()
        val normalized = normalize(cleaned)
        val tokens = normalized.split(tokenSplitRegex).filter { it.isNotBlank() }

        val type = detectTransactionType(normalized, tokens)
        val amountMatch = amountRegex.find(cleaned)
        val amountDecimal = amountMatch?.let { match ->
            val intPart = match.groupValues[1].replace(",", "").replace(" ", "")
            val fracPart = match.groupValues[2]
            if (fracPart.isNotEmpty()) "$intPart.$fracPart" else intPart
        }

        val matchedCategory = matchCategory(type, categories, tokens)
        val matchedAccount = matchAccount(accounts, normalized, tokens)
        val suggestedTitle = buildSuggestedTitle(
            cleaned = cleaned,
            amountMatch = amountMatch,
            fallbackCategoryName = matchedCategory?.name,
        )

        return ParsedVoiceEntry(
            rawText = cleaned,
            type = type,
            amountDecimalText = amountDecimal,
            matchedCategoryId = matchedCategory?.id,
            matchedAccountId = matchedAccount?.id,
            suggestedTitle = suggestedTitle,
        )
    }

    private fun detectTransactionType(normalized: String, tokens: List<String>): TransactionType = when {
        hasPhraseMatch(normalized, transferPhrases) ||
            tokens.any { token ->
                token in transferExactWords || transferWordPrefixes.any { token.startsWith(it) }
            } -> TransactionType.TRANSFER

        hasPhraseMatch(normalized, incomePhrases) ||
            tokens.any { token -> incomeWordPrefixes.any { token.startsWith(it) } } -> TransactionType.INCOME

        else -> TransactionType.EXPENSE
    }

    private fun matchCategory(
        type: TransactionType,
        categories: List<CategoryEntity>,
        tokens: List<String>,
    ): CategoryEntity? {
        if (type == TransactionType.TRANSFER) return null
        val targetCatType = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        val eligible = categories.filter { it.type == targetCatType }
        val tokenSet = tokens.toSet()

        return eligible.firstOrNull { cat ->
            val nameWords = normalize(cat.name)
                .split(" ", "&", "/")
                .filter { it.length >= 3 }
            nameWords.any { word -> word in tokenSet }
        } ?: eligible.firstOrNull { cat ->
            val synonyms = categorySynonyms[cat.iconKey].orEmpty()
            synonyms.any { syn -> syn in tokenSet }
        }
    }

    private fun matchAccount(
        accounts: List<AccountEntity>,
        normalized: String,
        tokens: List<String>,
    ): AccountEntity? = accounts.firstOrNull { acc ->
        val accNorm = normalize(acc.name)
        if (accNorm.length < 3) return@firstOrNull false
        if (' ' in accNorm) {
            hasPhraseMatch(normalized, listOf(accNorm))
        } else {
            accNorm in tokens
        }
    }

    private fun buildSuggestedTitle(
        cleaned: String,
        amountMatch: MatchResult?,
        fallbackCategoryName: String?,
    ): String {
        val withoutAmount = amountMatch?.let { cleaned.removeRange(it.range) } ?: cleaned
        val titleTokens = withoutAmount
            .split(tokenSplitRegex)
            .filter { token ->
                val normToken = normalize(token)
                normToken.isNotBlank() && normToken !in fillerWords && !normToken.all { it.isDigit() }
            }

        return titleTokens.joinToString(" ")
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            .ifBlank { fallbackCategoryName ?: cleaned }
            .take(60)
    }

    private fun hasPhraseMatch(normalized: String, phrases: List<String>): Boolean =
        phrases.any { phrase ->
            Regex("""(?<![a-z0-9])${Regex.escape(phrase)}(?![a-z0-9])""").containsMatchIn(normalized)
        }

    private fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return decomposed.replace(diacriticsRegex, "")
    }
}

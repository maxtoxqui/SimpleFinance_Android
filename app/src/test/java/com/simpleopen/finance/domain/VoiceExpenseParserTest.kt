package com.simpleopen.finance.domain

import com.simpleopen.finance.data.local.AccountEntity
import com.simpleopen.finance.data.local.CategoryEntity
import com.simpleopen.finance.domain.model.CategoryType
import com.simpleopen.finance.domain.model.TransactionType
import com.simpleopen.finance.domain.voice.VoiceExpenseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceExpenseParserTest {

    private val categories = listOf(
        CategoryEntity(id = 1, name = "Comida y Restaurantes", type = CategoryType.EXPENSE, iconKey = "food"),
        CategoryEntity(id = 2, name = "Transporte", type = CategoryType.EXPENSE, iconKey = "transport"),
        CategoryEntity(id = 3, name = "Entertainment", type = CategoryType.EXPENSE, iconKey = "leisure"),
        CategoryEntity(id = 4, name = "Salario", type = CategoryType.INCOME, iconKey = "salary"),
    )

    private val accounts = listOf(
        AccountEntity(id = 1, name = "Efectivo"),
        AccountEntity(id = 2, name = "Bank Account"),
    )

    @Test
    fun `parses Spanish expense with amount, category, and account`() {
        val parsed = VoiceExpenseParser.parse("Gasté 150.50 pesos en tacos con efectivo", categories, accounts)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("150.50", parsed.amountDecimalText)
        assertEquals(1L, parsed.matchedCategoryId)
        assertEquals(1L, parsed.matchedAccountId)
    }

    @Test
    fun `parses English income and transfer phrases`() {
        val income = VoiceExpenseParser.parse("Earned 2400 salary", categories, accounts)
        assertEquals(TransactionType.INCOME, income.type)
        assertEquals("2400", income.amountDecimalText)
        assertEquals(4L, income.matchedCategoryId)

        val transfer = VoiceExpenseParser.parse("Moved to Bank Account 500", categories, accounts)
        assertEquals(TransactionType.TRANSFER, transfer.type)
        assertEquals("500", transfer.amountDecimalText)
        assertEquals(2L, transfer.matchedAccountId)
        assertNull(transfer.matchedCategoryId)
    }

    @Test
    fun `avoids substring false positives on movie, gaste, organo, and business`() {
        val movie = VoiceExpenseParser.parse("Spent 15 on movie", categories, accounts)
        assertEquals(TransactionType.EXPENSE, movie.type)
        assertEquals(3L, movie.matchedCategoryId)

        val gift = VoiceExpenseParser.parse("Gasté 100 en regalo", categories, accounts)
        assertEquals(TransactionType.EXPENSE, gift.type)
        assertNull(gift.matchedCategoryId)

        val organo = VoiceExpenseParser.parse("Pagué 50 en órgano", categories, accounts)
        assertEquals(TransactionType.EXPENSE, organo.type)

        val bizLunch = VoiceExpenseParser.parse("Business lunch 40", categories, accounts)
        assertEquals(TransactionType.EXPENSE, bizLunch.type)
        assertEquals(1L, bizLunch.matchedCategoryId)
    }
}

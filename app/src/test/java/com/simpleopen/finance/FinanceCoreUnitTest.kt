package com.simpleopen.finance

import com.simpleopen.finance.data.csv.CsvManager
import com.simpleopen.finance.data.local.AccountEntity
import com.simpleopen.finance.data.local.CategoryEntity
import com.simpleopen.finance.data.local.SavingsGoalEntity
import com.simpleopen.finance.data.local.TransactionEntity
import com.simpleopen.finance.data.repository.FinanceRepository
import com.simpleopen.finance.data.security.PasscodeHasher
import com.simpleopen.finance.data.vault.VaultCryptoManager
import com.simpleopen.finance.data.vault.VaultSnapshot
import com.simpleopen.finance.domain.model.AccountType
import com.simpleopen.finance.domain.model.CategoryType
import com.simpleopen.finance.domain.model.LedgerSpace
import com.simpleopen.finance.domain.model.MoneyFormatter
import com.simpleopen.finance.domain.model.PlantStage
import com.simpleopen.finance.domain.model.RecurrenceFrequency
import com.simpleopen.finance.domain.model.TransactionDetail
import com.simpleopen.finance.domain.model.TransactionType
import com.simpleopen.finance.domain.voice.VoiceExpenseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FinanceCoreUnitTest {

    @Test
    fun `vault encrypt and decrypt round-trip preserves full snapshot`() {
        val snapshot = VaultSnapshot(
            mainCurrencyCode = "MXN",
            accounts = listOf(
                AccountEntity(id = 1, name = "Cash", space = LedgerSpace.PERSONAL, type = AccountType.CASH),
                AccountEntity(id = 2, name = "Studio", space = LedgerSpace.PROFESSIONAL, type = AccountType.CHECKING),
            ),
            categories = listOf(
                CategoryEntity(id = 1, name = "Food", type = CategoryType.EXPENSE, iconKey = "food"),
            ),
            transactions = listOf(
                TransactionEntity(
                    id = 10,
                    space = LedgerSpace.PERSONAL,
                    type = TransactionType.EXPENSE,
                    amountMinor = 35000,
                    originalCurrencyCode = "USD",
                    originalAmountMinor = 2000,
                    exchangeRateMicros = 17_500_000L,
                    accountId = 1,
                    categoryId = 1,
                    title = "Coffee beans",
                ),
            ),
            savingsGoals = listOf(
                SavingsGoalEntity(id = 5, space = LedgerSpace.PERSONAL, name = "Emergency", targetAmountMinor = 100000, savedAmountMinor = 45000),
            ),
        )

        val encrypted = VaultCryptoManager.encrypt(snapshot, "correct-horse-battery".toCharArray(), iterations = 50_000)
        val restored = VaultCryptoManager.decrypt(encrypted, "correct-horse-battery".toCharArray())

        assertEquals("MXN", restored.mainCurrencyCode)
        assertEquals(2, restored.accounts.size)
        assertEquals(LedgerSpace.PROFESSIONAL, restored.accounts[1].space)
        assertEquals(35000L, restored.transactions.first().amountMinor)
        assertEquals("USD", restored.transactions.first().originalCurrencyCode)
        assertEquals(45000L, restored.savingsGoals.first().savedAmountMinor)
    }

    @Test(expected = Exception::class)
    fun `vault decrypt fails on wrong passphrase`() {
        val encrypted = VaultCryptoManager.encrypt(VaultSnapshot(), "my-secret-pass".toCharArray(), iterations = 50_000)
        VaultCryptoManager.decrypt(encrypted, "wrong-passphrase".toCharArray())
    }

    @Test(expected = Exception::class)
    fun `vault decrypt fails when ciphertext is tampered`() {
        val encrypted = VaultCryptoManager.encrypt(VaultSnapshot(), "my-secret-pass".toCharArray(), iterations = 50_000)
        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex] = (tampered.last().toInt() xor 0xFF).toByte()
        VaultCryptoManager.decrypt(tampered, "my-secret-pass".toCharArray())
    }

    @Test
    fun `passcode hasher uses random salt and verifies accurately`() {
        val h1 = PasscodeHasher.hashPasscode("1234".toCharArray())
        val h2 = PasscodeHasher.hashPasscode("1234".toCharArray())
        assertNotEquals(h1, h2)
        assertTrue(PasscodeHasher.verifyPasscode("1234".toCharArray(), h1))
        assertFalse(PasscodeHasher.verifyPasscode("9999".toCharArray(), h1))
    }

    @Test
    fun `voice parser extracts Spanish expense amount and category offline`() {
        val categories = listOf(
            CategoryEntity(id = 1, name = "Comida y Restaurantes", type = CategoryType.EXPENSE, iconKey = "food"),
            CategoryEntity(id = 2, name = "Transporte", type = CategoryType.EXPENSE, iconKey = "transport"),
            CategoryEntity(id = 3, name = "Salario", type = CategoryType.INCOME, iconKey = "salary"),
        )
        val accounts = listOf(
            AccountEntity(id = 1, name = "Efectivo"),
        )

        val expense = VoiceExpenseParser.parse("Gasté 150.50 pesos en tacos con efectivo", categories, accounts)
        assertEquals(TransactionType.EXPENSE, expense.type)
        assertEquals("150.50", expense.amountDecimalText)
        assertEquals(1L, expense.matchedCategoryId)
        assertEquals(1L, expense.matchedAccountId)

        val income = VoiceExpenseParser.parse("Earned 2400 salary", categories, accounts)
        assertEquals(TransactionType.INCOME, income.type)
        assertEquals("2400", income.amountDecimalText)
        assertEquals(3L, income.matchedCategoryId)
    }

    @Test
    fun `csv manager neutralizes formula prefixes and round-trips`() {
        val detail = TransactionDetail(
            id = 1,
            space = LedgerSpace.PROFESSIONAL,
            type = TransactionType.EXPENSE,
            amountMinor = 12550,
            originalCurrencyCode = null,
            originalAmountMinor = null,
            exchangeRateMicros = null,
            accountId = 1,
            accountName = "Business",
            destinationAccountId = null,
            destinationAccountName = null,
            categoryId = 2,
            categoryName = "Office",
            categoryIconKey = "office",
            categoryColorArgb = 0xFF006A6AL,
            savingsGoalId = null,
            title = "=CMD() Invoice",
            note = "Safe, comma note",
            timestampEpochMillis = 1735689600000L,
            recurringRuleId = null,
        )

        val csv = CsvManager.exportTransactions(listOf(detail), "USD")
        assertTrue(csv.contains("'=CMD() Invoice"))
        val parsed = CsvManager.parseTransactions(csv, "USD")
        assertEquals(1, parsed.size)
        assertEquals(LedgerSpace.PROFESSIONAL, parsed.first().space)
        assertEquals(12550L, parsed.first().amountMinor)
        assertEquals("=CMD() Invoice", parsed.first().title)
        assertEquals("Safe, comma note", parsed.first().note)
    }

    @Test
    fun `foreign currency conversion and plant growth stages work accurately`() {
        val converted = MoneyFormatter.convertForeignToMainMinor(
            foreignAmountMinor = 2000L, // $20.00 USD
            foreignCurrencyCode = "USD",
            mainCurrencyCode = "MXN",
            rateToMainMicros = 17_500_000L, // 17.50 MXN/USD
        )
        assertEquals(35000L, converted)

        assertEquals(PlantStage.SEED, PlantStage.fromPercent(0))
        assertEquals(PlantStage.SPROUT, PlantStage.fromPercent(15))
        assertEquals(PlantStage.STEM, PlantStage.fromPercent(45))
        assertEquals(PlantStage.BUD, PlantStage.fromPercent(80))
        assertEquals(PlantStage.BLOOM, PlantStage.fromPercent(100))

        val start = LocalDate.of(2026, 1, 31).toEpochDay()
        val nextMonth = LocalDate.ofEpochDay(
            FinanceRepository.nextDueEpochDay(start, RecurrenceFrequency.MONTHLY),
        )
        assertEquals(LocalDate.of(2026, 2, 28), nextMonth)
    }
}

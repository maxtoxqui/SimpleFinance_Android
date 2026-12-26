package com.simpleopen.finance.data

import com.simpleopen.finance.data.local.AccountEntity
import com.simpleopen.finance.data.local.CategoryEntity
import com.simpleopen.finance.data.local.SavingsGoalEntity
import com.simpleopen.finance.data.local.TransactionEntity
import com.simpleopen.finance.data.vault.VaultCryptoManager
import com.simpleopen.finance.data.vault.VaultSnapshot
import com.simpleopen.finance.domain.model.AccountType
import com.simpleopen.finance.domain.model.CategoryType
import com.simpleopen.finance.domain.model.LedgerSpace
import com.simpleopen.finance.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test

class VaultCryptoManagerTest {

    @Test
    fun `encrypt and decrypt round-trip preserves full snapshot`() {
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
    fun `decrypt fails on wrong passphrase`() {
        val encrypted = VaultCryptoManager.encrypt(VaultSnapshot(), "my-secret-pass".toCharArray(), iterations = 50_000)
        VaultCryptoManager.decrypt(encrypted, "wrong-passphrase".toCharArray())
    }

    @Test(expected = Exception::class)
    fun `decrypt fails when ciphertext is tampered`() {
        val encrypted = VaultCryptoManager.encrypt(VaultSnapshot(), "my-secret-pass".toCharArray(), iterations = 50_000)
        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex] = (tampered.last().toInt() xor 0xFF).toByte()
        VaultCryptoManager.decrypt(tampered, "my-secret-pass".toCharArray())
    }

    @Test(expected = Exception::class)
    fun `decrypt fails when AAD header salt is tampered`() {
        val encrypted = VaultCryptoManager.encrypt(VaultSnapshot(), "my-secret-pass".toCharArray(), iterations = 50_000)
        val tampered = encrypted.copyOf()
        tampered[6] = (tampered[6].toInt() xor 0x01).toByte()
        VaultCryptoManager.decrypt(tampered, "my-secret-pass".toCharArray())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `encrypt rejects passphrase shorter than 6 characters`() {
        VaultCryptoManager.encrypt(VaultSnapshot(), "12345".toCharArray(), iterations = 50_000)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `decrypt rejects invalid magic header`() {
        VaultCryptoManager.decrypt(ByteArray(128), "my-secret-pass".toCharArray())
    }
}

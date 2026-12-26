package com.simpleopen.finance.domain

import com.simpleopen.finance.data.local.AccountEntity
import com.simpleopen.finance.data.local.BudgetEntity
import com.simpleopen.finance.data.local.CategoryEntity
import com.simpleopen.finance.data.local.TransactionEntity
import com.simpleopen.finance.domain.model.AccountType
import com.simpleopen.finance.domain.model.CategoryType
import com.simpleopen.finance.domain.model.LedgerSpace
import com.simpleopen.finance.domain.model.SpaceFilter
import com.simpleopen.finance.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

class FinanceAnalyticsTest {

    private val cash = AccountEntity(
        id = 1,
        name = "Cash",
        space = LedgerSpace.PERSONAL,
        type = AccountType.CASH,
        initialBalanceMinor = 10_000L,
    )
    private val business = AccountEntity(
        id = 2,
        name = "Studio",
        space = LedgerSpace.PROFESSIONAL,
        type = AccountType.CHECKING,
        initialBalanceMinor = 50_000L,
    )
    private val foodCat = CategoryEntity(
        id = 10,
        name = "Food",
        type = CategoryType.EXPENSE,
        iconKey = "food",
    )
    private val archivedCat = CategoryEntity(
        id = 11,
        name = "Legacy Travel",
        type = CategoryType.EXPENSE,
        iconKey = "transport",
        isArchived = true,
    )

    @Test
    fun `computeAccountBalances applies income, expense, and transfer deltas accurately`() {
        val txs = listOf(
            TransactionEntity(id = 1, space = LedgerSpace.PERSONAL, type = TransactionType.EXPENSE, amountMinor = 2_500L, accountId = 1, categoryId = 10),
            TransactionEntity(id = 2, space = LedgerSpace.PROFESSIONAL, type = TransactionType.INCOME, amountMinor = 20_000L, accountId = 2),
            TransactionEntity(id = 3, space = LedgerSpace.PROFESSIONAL, type = TransactionType.TRANSFER, amountMinor = 5_000L, accountId = 2, destinationAccountId = 1),
        )

        val balances = FinanceAnalytics.computeAccountBalances(listOf(cash, business), txs)
            .associateBy { it.id }

        assertEquals(12_500L, balances[1L]?.currentBalanceMinor) // 10_000 - 2_500 + 5_000
        assertEquals(65_000L, balances[2L]?.currentBalanceMinor) // 50_000 + 20_000 - 5_000
        assertEquals(12_500L, FinanceAnalytics.balanceForSpace(balances.values.toList(), LedgerSpace.PERSONAL))
        assertEquals(65_000L, FinanceAnalytics.balanceForSpace(balances.values.toList(), LedgerSpace.PROFESSIONAL))
    }

    @Test
    fun `enrichTransactions retains archived category metadata`() {
        val tx = TransactionEntity(
            id = 1,
            space = LedgerSpace.PERSONAL,
            type = TransactionType.EXPENSE,
            amountMinor = 3_000L,
            accountId = 1,
            categoryId = 11,
            title = "Old trip",
        )
        val details = FinanceAnalytics.enrichTransactions(listOf(tx), listOf(cash), listOf(foodCat, archivedCat))
        assertEquals("Legacy Travel", details.single().categoryName)
        assertEquals("transport", details.single().categoryIconKey)
    }

    @Test
    fun `month filtering, search, category spendings, and budget statuses compute cleanly`() {
        val zone = ZoneOffset.UTC
        val jan15 = LocalDate.of(2026, 1, 15).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val feb01 = LocalDate.of(2026, 2, 1).atTime(0, 0).atZone(zone).toInstant().toEpochMilli()

        val rawTxs = listOf(
            TransactionEntity(id = 1, space = LedgerSpace.PERSONAL, type = TransactionType.EXPENSE, amountMinor = 8_500L, accountId = 1, categoryId = 10, title = "Sushi dinner", timestampEpochMillis = jan15),
            TransactionEntity(id = 2, space = LedgerSpace.PROFESSIONAL, type = TransactionType.EXPENSE, amountMinor = 4_000L, accountId = 2, categoryId = 10, title = "Client lunch", timestampEpochMillis = jan15),
            TransactionEntity(id = 3, space = LedgerSpace.PERSONAL, type = TransactionType.EXPENSE, amountMinor = 9_000L, accountId = 1, categoryId = 10, title = "Next month", timestampEpochMillis = feb01),
        )
        val details = FinanceAnalytics.enrichTransactions(rawTxs, listOf(cash, business), listOf(foodCat))

        val janPersonal = FinanceAnalytics.transactionsForMonth(details, SpaceFilter.PERSONAL, YearMonth.of(2026, 1), zone)
        assertEquals(1, janPersonal.size)
        assertEquals("Sushi dinner", janPersonal.first().title)

        val searched = FinanceAnalytics.filterTransactions(janPersonal, "sushi", TransactionType.EXPENSE)
        assertEquals(1, searched.size)
        assertTrue(FinanceAnalytics.filterTransactions(janPersonal, "sushi", TransactionType.INCOME).isEmpty())

        val spendings = FinanceAnalytics.computeCategorySpendings(janPersonal, 8_500L)
        assertEquals(1, spendings.size)
        assertEquals(1.0f, spendings.first().share, 0.001f)

        val budgets = listOf(
            BudgetEntity(id = 1, space = LedgerSpace.PERSONAL, categoryId = 10, yearMonth = "2026-01", limitMinor = 10_000L),
            BudgetEntity(id = 2, space = LedgerSpace.PROFESSIONAL, categoryId = 10, yearMonth = "2026-01", limitMinor = 3_000L),
        )
        val janAll = FinanceAnalytics.transactionsForMonth(details, SpaceFilter.ALL, YearMonth.of(2026, 1), zone)
        val statuses = FinanceAnalytics.computeBudgetStatuses(budgets, listOf(foodCat), janAll, "2026-01", SpaceFilter.ALL)

        assertEquals(2, statuses.size)
        // Sorted by ratio descending: Professional exceeded (4000/3000) comes first
        assertTrue(statuses[0].isExceeded)
        assertFalse(statuses[0].isWarning)
        assertEquals(LedgerSpace.PROFESSIONAL, statuses[0].space)
        // Personal warning (8500/10000 = 85%)
        assertTrue(statuses[1].isWarning)
        assertFalse(statuses[1].isExceeded)
    }
}

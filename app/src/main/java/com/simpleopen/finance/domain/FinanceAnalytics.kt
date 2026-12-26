package com.simpleopen.finance.domain

import com.simpleopen.finance.data.local.AccountEntity
import com.simpleopen.finance.data.local.BudgetEntity
import com.simpleopen.finance.data.local.CategoryEntity
import com.simpleopen.finance.data.local.TransactionEntity
import com.simpleopen.finance.domain.model.AccountWithBalance
import com.simpleopen.finance.domain.model.BudgetStatus
import com.simpleopen.finance.domain.model.CategorySpending
import com.simpleopen.finance.domain.model.LedgerSpace
import com.simpleopen.finance.domain.model.SpaceFilter
import com.simpleopen.finance.domain.model.TransactionDetail
import com.simpleopen.finance.domain.model.TransactionType
import java.time.YearMonth
import java.time.ZoneId

/**
 * Pure, stateless financial calculations shared between repository and ViewModel.
 * Keeping these computations decoupled from Android/Compose makes them easy to read and unit-test.
 */
object FinanceAnalytics {

    fun computeAccountBalances(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
    ): List<AccountWithBalance> {
        val deltaByAccount = mutableMapOf<Long, Long>()
        for (tx in transactions) {
            when (tx.type) {
                TransactionType.EXPENSE -> {
                    deltaByAccount[tx.accountId] = (deltaByAccount[tx.accountId] ?: 0L) - tx.amountMinor
                }
                TransactionType.INCOME -> {
                    deltaByAccount[tx.accountId] = (deltaByAccount[tx.accountId] ?: 0L) + tx.amountMinor
                }
                TransactionType.TRANSFER -> {
                    deltaByAccount[tx.accountId] = (deltaByAccount[tx.accountId] ?: 0L) - tx.amountMinor
                    val destId = tx.destinationAccountId
                    if (destId != null) {
                        deltaByAccount[destId] = (deltaByAccount[destId] ?: 0L) + tx.amountMinor
                    }
                }
            }
        }
        return accounts.map { acc ->
            AccountWithBalance(
                id = acc.id,
                name = acc.name,
                space = acc.space,
                type = acc.type,
                initialBalanceMinor = acc.initialBalanceMinor,
                currentBalanceMinor = acc.initialBalanceMinor + (deltaByAccount[acc.id] ?: 0L),
                iconKey = acc.iconKey,
                colorArgb = acc.colorArgb,
                isArchived = acc.isArchived,
            )
        }
    }

    fun enrichTransactions(
        transactions: List<TransactionEntity>,
        accounts: List<AccountEntity>,
        categories: List<CategoryEntity>,
    ): List<TransactionDetail> {
        val accountMap = accounts.associateBy { it.id }
        val categoryMap = categories.associateBy { it.id }
        return transactions.map { tx ->
            val account = accountMap[tx.accountId]
            val destAccount = tx.destinationAccountId?.let { accountMap[it] }
            val category = tx.categoryId?.let { categoryMap[it] }
            TransactionDetail(
                id = tx.id,
                space = tx.space,
                type = tx.type,
                amountMinor = tx.amountMinor,
                originalCurrencyCode = tx.originalCurrencyCode,
                originalAmountMinor = tx.originalAmountMinor,
                exchangeRateMicros = tx.exchangeRateMicros,
                accountId = tx.accountId,
                accountName = account?.name.orEmpty(),
                destinationAccountId = tx.destinationAccountId,
                destinationAccountName = destAccount?.name,
                categoryId = tx.categoryId,
                categoryName = category?.name,
                categoryIconKey = category?.iconKey,
                categoryColorArgb = category?.colorArgb,
                savingsGoalId = tx.savingsGoalId,
                title = tx.title,
                note = tx.note,
                timestampEpochMillis = tx.timestampEpochMillis,
                recurringRuleId = tx.recurringRuleId,
            )
        }
    }

    fun transactionsForMonth(
        transactions: List<TransactionDetail>,
        spaceFilter: SpaceFilter,
        month: YearMonth,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<TransactionDetail> {
        val monthStart = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val monthEnd = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return transactions.filter { tx ->
            spaceFilter.matches(tx.space) &&
                tx.timestampEpochMillis >= monthStart &&
                tx.timestampEpochMillis < monthEnd
        }
    }

    fun filterTransactions(
        monthTransactions: List<TransactionDetail>,
        searchQuery: String,
        typeFilter: TransactionType?,
    ): List<TransactionDetail> {
        val queryLower = searchQuery.trim().lowercase()
        return monthTransactions.filter { tx ->
            val typeOk = typeFilter == null || tx.type == typeFilter
            val queryOk = queryLower.isEmpty() ||
                tx.title.lowercase().contains(queryLower) ||
                tx.note.lowercase().contains(queryLower) ||
                (tx.categoryName?.lowercase()?.contains(queryLower) == true) ||
                tx.accountName.lowercase().contains(queryLower)
            typeOk && queryOk
        }
    }

    fun computeCategorySpendings(
        monthTransactions: List<TransactionDetail>,
        monthlyExpenseMinor: Long,
    ): List<CategorySpending> = monthTransactions
        .filter { it.type == TransactionType.EXPENSE && it.categoryId != null }
        .groupBy { it.categoryId!! }
        .map { (catId, list) ->
            val sample = list.first()
            val sum = list.sumOf { it.amountMinor }
            CategorySpending(
                categoryId = catId,
                categoryName = sample.categoryName.orEmpty(),
                iconKey = sample.categoryIconKey ?: "category",
                colorArgb = sample.categoryColorArgb ?: 0xFF3F51B5L,
                totalMinor = sum,
                share = if (monthlyExpenseMinor > 0L) sum.toFloat() / monthlyExpenseMinor.toFloat() else 0f,
            )
        }
        .sortedByDescending { it.totalMinor }

    fun computeBudgetStatuses(
        budgets: List<BudgetEntity>,
        categories: List<CategoryEntity>,
        monthTransactions: List<TransactionDetail>,
        yearMonthKey: String,
        spaceFilter: SpaceFilter,
    ): List<BudgetStatus> {
        val categoryMap = categories.associateBy { it.id }
        return budgets
            .filter { it.yearMonth == yearMonthKey && spaceFilter.matches(it.space) }
            .mapNotNull { budget ->
                val cat = categoryMap[budget.categoryId] ?: return@mapNotNull null
                val spent = monthTransactions
                    .filter {
                        it.type == TransactionType.EXPENSE &&
                            it.categoryId == budget.categoryId &&
                            it.space == budget.space
                    }
                    .sumOf { it.amountMinor }
                BudgetStatus(
                    budgetId = budget.id,
                    space = budget.space,
                    categoryId = budget.categoryId,
                    categoryName = cat.name,
                    categoryIconKey = cat.iconKey,
                    categoryColorArgb = cat.colorArgb,
                    yearMonth = budget.yearMonth,
                    limitMinor = budget.limitMinor,
                    spentMinor = spent,
                )
            }
            .sortedByDescending { it.ratio }
    }

    fun balanceForSpace(accounts: List<AccountWithBalance>, space: LedgerSpace): Long =
        accounts.filter { it.space == space }.sumOf { it.currentBalanceMinor }
}

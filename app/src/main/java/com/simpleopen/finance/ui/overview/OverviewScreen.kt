package com.simpleopen.finance.ui.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.simpleopen.finance.R
import com.simpleopen.finance.domain.model.MoneyFormatter
import com.simpleopen.finance.domain.model.SpaceFilter
import com.simpleopen.finance.domain.model.TransactionDetail
import com.simpleopen.finance.ui.FinanceUiState
import com.simpleopen.finance.ui.components.MonthSelectorRow
import com.simpleopen.finance.ui.components.SpaceSegmentedFilter

@Composable
fun OverviewScreen(
    uiState: FinanceUiState,
    onSpaceFilterChange: (SpaceFilter) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenTransaction: (TransactionDetail) -> Unit,
    onSeeAllTransactions: () -> Unit,
    onSeeGoals: () -> Unit,
    onReviewRecurring: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currency = uiState.preferences.currencyCode
    val monthlyNet = uiState.monthlyIncomeMinor - uiState.monthlyExpenseMinor

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("overview_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            SpaceSegmentedFilter(
                selected = uiState.spaceFilter,
                onSelected = onSpaceFilterChange,
            )
        }

        if (uiState.dueManualRecurringRules.isNotEmpty()) {
            item {
                RecurringDueBanner(
                    dueCount = uiState.dueManualRecurringRules.size,
                    onReview = onReviewRecurring,
                )
            }
        }

        item {
            HeroBalanceCard(
                spaceFilter = uiState.spaceFilter,
                totalBalanceMinor = uiState.totalBalanceMinor,
                monthlyNetMinor = monthlyNet,
                personalBalanceMinor = uiState.personalBalanceMinor,
                professionalBalanceMinor = uiState.professionalBalanceMinor,
                currencyCode = currency,
            )
        }

        item {
            MonthSelectorRow(
                selectedMonth = uiState.selectedMonth,
                onPrevious = onPreviousMonth,
                onNext = onNextMonth,
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SummaryStatCard(
                    label = stringResource(R.string.overview_income),
                    amountText = MoneyFormatter.formatMinor(uiState.monthlyIncomeMinor, currency),
                    accentColor = MaterialTheme.colorScheme.secondary,
                    isIncome = true,
                    modifier = Modifier.weight(1f),
                )
                SummaryStatCard(
                    label = stringResource(R.string.overview_expense),
                    amountText = MoneyFormatter.formatMinor(uiState.monthlyExpenseMinor, currency),
                    accentColor = MaterialTheme.colorScheme.error,
                    isIncome = false,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            SpendingByCategoryCard(
                categorySpendings = uiState.categorySpendings,
                monthlyExpenseMinor = uiState.monthlyExpenseMinor,
                currencyCode = currency,
            )
        }

        item {
            IncomeVsExpenseCard(
                incomeMinor = uiState.monthlyIncomeMinor,
                expenseMinor = uiState.monthlyExpenseMinor,
                currencyCode = currency,
            )
        }

        if (uiState.filteredSavingsGoals.isNotEmpty()) {
            item {
                SavingsSnapshotSection(
                    goals = uiState.filteredSavingsGoals,
                    currencyCode = currency,
                    onSeeGoals = onSeeGoals,
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.overview_recent_transactions),
                    style = MaterialTheme.typography.titleMedium,
                )
                TextButton(
                    onClick = onSeeAllTransactions,
                    modifier = Modifier.testTag("overview_see_all_transactions"),
                ) {
                    Text(stringResource(R.string.overview_see_all))
                }
            }
        }

        item {
            RecentTransactionsCard(
                transactions = uiState.monthTransactions,
                currencyCode = currency,
                onOpenTransaction = onOpenTransaction,
            )
        }
    }
}

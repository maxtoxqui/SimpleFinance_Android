package com.simpleopen.finance.ui.planning

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.simpleopen.finance.R
import com.simpleopen.finance.data.local.AccountEntity
import com.simpleopen.finance.data.local.BudgetEntity
import com.simpleopen.finance.data.local.SavingsGoalEntity
import com.simpleopen.finance.domain.model.AccountWithBalance
import com.simpleopen.finance.domain.model.BudgetStatus
import com.simpleopen.finance.domain.model.SavingsGoalProgress
import com.simpleopen.finance.domain.model.SpaceFilter
import com.simpleopen.finance.ui.FinanceUiState
import com.simpleopen.finance.ui.components.MonthSelectorRow
import com.simpleopen.finance.ui.components.SpaceSegmentedFilter

enum class PlanningTab {
    ACCOUNTS,
    BUDGETS,
    GOALS,
}

@Composable
fun PlanningScreen(
    uiState: FinanceUiState,
    selectedTab: PlanningTab,
    onSelectTab: (PlanningTab) -> Unit,
    onSpaceFilterChange: (SpaceFilter) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSaveAccount: (AccountEntity) -> Unit,
    onDeleteAccount: (AccountWithBalance) -> Unit,
    onUpsertBudget: (BudgetEntity) -> Unit,
    onDeleteBudget: (BudgetStatus) -> Unit,
    onSaveGoal: (SavingsGoalEntity) -> Unit,
    onDeleteGoal: (SavingsGoalProgress) -> Unit,
    onContributeToGoal: (Long, Long, Long?, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currency = uiState.preferences.currencyCode

    var showAccountSheet by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<AccountWithBalance?>(null) }

    var showBudgetSheet by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<BudgetStatus?>(null) }

    var showGoalSheet by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoalProgress?>(null) }
    var contributingGoal by remember { mutableStateOf<SavingsGoalProgress?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("planning_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SpaceSegmentedFilter(
                selected = uiState.spaceFilter,
                onSelected = onSpaceFilterChange,
            )
        }

        item {
            val tabs = listOf(
                PlanningTab.ACCOUNTS to stringResource(R.string.planning_tab_accounts),
                PlanningTab.BUDGETS to stringResource(R.string.planning_tab_budgets),
                PlanningTab.GOALS to stringResource(R.string.planning_tab_goals),
            )
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("planning_tab_row"),
            ) {
                tabs.forEachIndexed { idx, (tab, label) ->
                    SegmentedButton(
                        selected = selectedTab == tab,
                        onClick = { onSelectTab(tab) },
                        shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
                        modifier = Modifier.testTag("planning_tab_${tab.name.lowercase()}"),
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        when (selectedTab) {
            PlanningTab.ACCOUNTS -> {
                item {
                    SectionActionHeader(
                        title = stringResource(R.string.planning_tab_accounts),
                        onAdd = {
                            editingAccount = null
                            showAccountSheet = true
                        },
                        addTag = "add_account_button",
                    )
                }
                if (uiState.filteredAccounts.isEmpty()) {
                    item { EmptyPlanningCard(stringResource(R.string.accounts_empty)) }
                } else {
                    items(uiState.filteredAccounts, key = { it.id }) { acc ->
                        AccountCard(
                            account = acc,
                            currencyCode = currency,
                            onClick = {
                                editingAccount = acc
                                showAccountSheet = true
                            },
                        )
                    }
                }
            }

            PlanningTab.BUDGETS -> {
                item {
                    MonthSelectorRow(
                        selectedMonth = uiState.selectedMonth,
                        onPrevious = onPreviousMonth,
                        onNext = onNextMonth,
                    )
                }
                item {
                    SectionActionHeader(
                        title = stringResource(R.string.planning_tab_budgets),
                        onAdd = {
                            editingBudget = null
                            showBudgetSheet = true
                        },
                        addTag = "add_budget_button",
                    )
                }
                if (uiState.budgets.isEmpty()) {
                    item { EmptyPlanningCard(stringResource(R.string.budgets_empty)) }
                } else {
                    items(uiState.budgets, key = { it.budgetId }) { status ->
                        BudgetCard(
                            status = status,
                            currencyCode = currency,
                            onEdit = {
                                editingBudget = status
                                showBudgetSheet = true
                            },
                            onDelete = { onDeleteBudget(status) },
                        )
                    }
                }
            }

            PlanningTab.GOALS -> {
                item {
                    SectionActionHeader(
                        title = stringResource(R.string.planning_tab_goals),
                        onAdd = {
                            editingGoal = null
                            showGoalSheet = true
                        },
                        addTag = "add_goal_button",
                    )
                }
                if (uiState.filteredSavingsGoals.isEmpty()) {
                    item { EmptyPlanningCard(stringResource(R.string.goals_empty)) }
                } else {
                    items(uiState.filteredSavingsGoals, key = { it.id }) { goal ->
                        SavingsGoalCard(
                            goal = goal,
                            currencyCode = currency,
                            onEdit = {
                                editingGoal = goal
                                showGoalSheet = true
                            },
                            onContribute = { contributingGoal = goal },
                            onDelete = { onDeleteGoal(goal) },
                        )
                    }
                }
            }
        }
    }

    if (showAccountSheet) {
        AccountEditorSheet(
            editing = editingAccount,
            defaultSpace = uiState.spaceFilter.defaultSpace(),
            currencyCode = currency,
            onDismiss = { showAccountSheet = false },
            onSave = onSaveAccount,
            onDelete = editingAccount?.let { acc -> { onDeleteAccount(acc) } },
        )
    }

    if (showBudgetSheet) {
        BudgetEditorSheet(
            editing = editingBudget,
            defaultSpace = uiState.spaceFilter.defaultSpace(),
            yearMonth = uiState.selectedMonth.toString(),
            categories = uiState.categories,
            currencyCode = currency,
            onDismiss = { showBudgetSheet = false },
            onSave = onUpsertBudget,
        )
    }

    if (showGoalSheet) {
        SavingsGoalEditorSheet(
            editing = editingGoal,
            defaultSpace = uiState.spaceFilter.defaultSpace(),
            currencyCode = currency,
            onDismiss = { showGoalSheet = false },
            onSave = onSaveGoal,
        )
    }

    contributingGoal?.let { goal ->
        ContributeGoalSheet(
            goal = goal,
            accounts = uiState.accounts,
            currencyCode = currency,
            onDismiss = { contributingGoal = null },
            onContribute = { amountMinor, accountId ->
                onContributeToGoal(goal.id, amountMinor, accountId, goal.name)
                contributingGoal = null
            },
        )
    }
}

package com.simpleopen.finance.ui.planning

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.simpleopen.finance.R
import com.simpleopen.finance.data.local.AccountEntity
import com.simpleopen.finance.data.local.BudgetEntity
import com.simpleopen.finance.data.local.SavingsGoalEntity
import com.simpleopen.finance.domain.model.AccountType
import com.simpleopen.finance.domain.model.AccountWithBalance
import com.simpleopen.finance.domain.model.BudgetStatus
import com.simpleopen.finance.domain.model.MoneyFormatter
import com.simpleopen.finance.domain.model.PlantStage
import com.simpleopen.finance.domain.model.SavingsGoalProgress
import com.simpleopen.finance.domain.model.SpaceFilter
import com.simpleopen.finance.ui.FinanceUiState
import com.simpleopen.finance.ui.components.CategoryIconCircle
import com.simpleopen.finance.ui.components.FinanceIconCatalog
import com.simpleopen.finance.ui.components.GrowingPlantCanvas
import com.simpleopen.finance.ui.components.MonthSelectorRow
import com.simpleopen.finance.ui.components.SpacePillBadge
import com.simpleopen.finance.ui.components.SpaceSegmentedFilter
import com.simpleopen.finance.ui.components.TabularAmountText

enum class PlanningTab {
    ACCOUNTS,
    BUDGETS,
    GOALS,
}

@Composable
fun PlanningScreen(
    uiState: FinanceUiState,
    initialTab: PlanningTab = PlanningTab.ACCOUNTS,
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
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }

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
                        onClick = { selectedTab = tab },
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
                    item { EmptyCard(stringResource(R.string.accounts_empty)) }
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
                    item { EmptyCard(stringResource(R.string.budgets_empty)) }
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
                    item { EmptyCard(stringResource(R.string.goals_empty)) }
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

@Composable
private fun SectionActionHeader(
    title: String,
    onAdd: () -> Unit,
    addTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, style = MaterialTheme.typography.titleLarge)
        FilledTonalButton(
            onClick = onAdd,
            modifier = Modifier.testTag(addTag),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.action_add), modifier = Modifier.padding(start = 4.dp))
        }
    }
}

@Composable
private fun EmptyCard(message: String) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp),
        )
    }
}

@Composable
private fun AccountCard(
    account: AccountWithBalance,
    currencyCode: String,
    onClick: () -> Unit,
) {
    val typeLabel = when (account.type) {
        AccountType.CASH -> stringResource(R.string.accounts_type_cash)
        AccountType.CHECKING -> stringResource(R.string.accounts_type_checking)
        AccountType.SAVINGS -> stringResource(R.string.accounts_type_savings)
        AccountType.CREDIT -> stringResource(R.string.accounts_type_credit)
        AccountType.INVESTMENT -> stringResource(R.string.accounts_type_investment)
        AccountType.OTHER -> stringResource(R.string.accounts_type_other)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(account.colorArgb).copy(alpha = 0.16f),
                modifier = Modifier.size(44.dp),
            ) {
                Icon(
                    imageVector = FinanceIconCatalog.iconForAccountType(account.type),
                    contentDescription = null,
                    tint = Color(account.colorArgb),
                    modifier = Modifier.padding(10.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = account.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    SpacePillBadge(space = account.space)
                }
                Text(
                    text = typeLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TabularAmountText(
                text = MoneyFormatter.formatMinor(account.currentBalanceMinor, currencyCode),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (account.currentBalanceMinor < 0L) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
}

@Composable
private fun BudgetCard(
    status: BudgetStatus,
    currencyCode: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = status.ratio.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 260f),
        label = "budget_progress",
    )
    val barColor = when {
        status.isExceeded -> MaterialTheme.colorScheme.error
        status.isWarning -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.secondary
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CategoryIconCircle(
                    iconKey = status.categoryIconKey,
                    colorArgb = status.categoryColorArgb,
                    size = 38.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(status.categoryName, style = MaterialTheme.typography.titleMedium)
                        SpacePillBadge(space = status.space)
                    }
                    Text(
                        text = stringResource(
                            R.string.budgets_spent_of,
                            MoneyFormatter.formatMinor(status.spentMinor, currencyCode),
                            MoneyFormatter.formatMinor(status.limitMinor, currencyCode),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val statusText = if (status.isExceeded) {
                    stringResource(
                        R.string.budgets_exceeded,
                        MoneyFormatter.formatMinor(-status.remainingMinor, currencyCode),
                    )
                } else {
                    stringResource(
                        R.string.budgets_remaining,
                        MoneyFormatter.formatMinor(status.remainingMinor, currencyCode),
                    )
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = barColor,
                )
                Text(
                    text = "${(status.ratio * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SavingsGoalCard(
    goal: SavingsGoalProgress,
    currencyCode: String,
    onEdit: () -> Unit,
    onContribute: () -> Unit,
    onDelete: () -> Unit,
) {
    val stageLabel = when (goal.stage) {
        PlantStage.SEED -> stringResource(R.string.goals_stage_seed)
        PlantStage.SPROUT -> stringResource(R.string.goals_stage_sprout)
        PlantStage.STEM -> stringResource(R.string.goals_stage_stem)
        PlantStage.BUD -> stringResource(R.string.goals_stage_bud)
        PlantStage.BLOOM -> stringResource(R.string.goals_stage_bloom)
    }
    val progressAnim by animateFloatAsState(
        targetValue = goal.ratio,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 240f),
        label = "goal_progress",
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    GrowingPlantCanvas(
                        stage = goal.stage,
                        percent = goal.percent,
                        modifier = Modifier.padding(6.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = goal.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        SpacePillBadge(space = goal.space)
                    }
                    Text(
                        text = stageLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (goal.stage == PlantStage.BLOOM) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.secondary
                        },
                    )
                    TabularAmountText(
                        text = stringResource(
                            R.string.goals_progress_label,
                            MoneyFormatter.formatMinor(goal.savedAmountMinor, currencyCode),
                            MoneyFormatter.formatMinor(goal.targetAmountMinor, currencyCode),
                            goal.percent,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progressAnim },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (goal.stage == PlantStage.BLOOM) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.secondary
                },
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                FilledTonalButton(
                    onClick = onContribute,
                    modifier = Modifier.testTag("contribute_goal_${goal.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Savings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.action_contribute))
                }
            }
        }
    }
}

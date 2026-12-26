package com.simpleopen.finance.ui.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.simpleopen.finance.R
import com.simpleopen.finance.domain.model.MoneyFormatter
import com.simpleopen.finance.domain.model.SpaceFilter
import com.simpleopen.finance.domain.model.TransactionDetail
import com.simpleopen.finance.domain.model.TransactionType
import com.simpleopen.finance.ui.FinanceUiState
import com.simpleopen.finance.ui.components.CategoryIconCircle
import com.simpleopen.finance.ui.components.DonutSpendingChart
import com.simpleopen.finance.ui.components.GrowingPlantCanvas
import com.simpleopen.finance.ui.components.IncomeExpenseBarChart
import com.simpleopen.finance.ui.components.MonthSelectorRow
import com.simpleopen.finance.ui.components.SpacePillBadge
import com.simpleopen.finance.ui.components.SpaceSegmentedFilter
import com.simpleopen.finance.ui.components.TabularAmountText
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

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
        // Space Filter (All | Personal | Professional)
        item {
            SpaceSegmentedFilter(
                selected = uiState.spaceFilter,
                onSelected = onSpaceFilterChange,
            )
        }

        // Due manual recurring banner
        if (uiState.dueManualRecurringRules.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.overview_recurring_pending_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.recurring_due_count,
                                        uiState.dueManualRecurringRules.size,
                                        uiState.dueManualRecurringRules.size,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = onReviewRecurring,
                            modifier = Modifier.testTag("review_recurring_button"),
                        ) {
                            Text(stringResource(R.string.overview_recurring_pending_action))
                        }
                    }
                }
            }
        }

        // Hero Net Balance Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hero_balance_card"),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.overview_net_worth),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                    TabularAmountText(
                        text = MoneyFormatter.formatMinor(uiState.totalBalanceMinor, currency),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = stringResource(
                            R.string.overview_monthly_net,
                            MoneyFormatter.formatMinor(monthlyNet, currency, showPlusSign = true),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
                    )
                    if (uiState.spaceFilter == SpaceFilter.ALL) {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.overview_personal_share,
                                        MoneyFormatter.formatMinor(uiState.personalBalanceMinor, currency),
                                    ),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.overview_professional_share,
                                        MoneyFormatter.formatMinor(uiState.professionalBalanceMinor, currency),
                                    ),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Month selector
        item {
            MonthSelectorRow(
                selectedMonth = uiState.selectedMonth,
                onPrevious = onPreviousMonth,
                onNext = onNextMonth,
            )
        }

        // Income / Expense summary tiles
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

        // Spending by category donut chart
        item {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.overview_spending_by_category),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (uiState.categorySpendings.isEmpty()) {
                        Text(
                            text = stringResource(R.string.overview_empty_chart),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            DonutSpendingChart(
                                items = uiState.categorySpendings,
                                totalFormatted = MoneyFormatter.formatMinor(uiState.monthlyExpenseMinor, currency),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                uiState.categorySpendings.take(5).forEach { cat ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(Color(cat.colorArgb)),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = cat.categoryName,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            TabularAmountText(
                                                text = "${MoneyFormatter.formatMinor(cat.totalMinor, currency)} · ${(cat.share * 100).toInt()}%",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Income vs Expense bar chart
        item {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.overview_income_vs_expense),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    IncomeExpenseBarChart(
                        incomeMinor = uiState.monthlyIncomeMinor,
                        expenseMinor = uiState.monthlyExpenseMinor,
                        incomeLabel = MoneyFormatter.formatMinor(uiState.monthlyIncomeMinor, currency),
                        expenseLabel = MoneyFormatter.formatMinor(uiState.monthlyExpenseMinor, currency),
                    )
                }
            }
        }

        // Savings Goals horizontal strip (if any exist)
        if (uiState.filteredSavingsGoals.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.overview_savings_snapshot),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        TextButton(onClick = onSeeGoals) {
                            Text(stringResource(R.string.overview_see_all))
                        }
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(uiState.filteredSavingsGoals.take(5), key = { it.id }) { goal ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .width(200.dp)
                                    .clickable { onSeeGoals() },
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    GrowingPlantCanvas(
                                        stage = goal.stage,
                                        percent = goal.percent,
                                        modifier = Modifier.size(54.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = goal.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        TabularAmountText(
                                            text = "${goal.percent}%",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                        TabularAmountText(
                                            text = MoneyFormatter.formatMinor(goal.savedAmountMinor, currency),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions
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

        if (uiState.monthTransactions.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.overview_empty_transactions),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
        } else {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        val recent = uiState.monthTransactions.take(5)
                        recent.forEachIndexed { index, tx ->
                            TransactionListItem(
                                tx = tx,
                                currencyCode = currency,
                                onClick = { onOpenTransaction(tx) },
                            )
                            if (index < recent.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStatCard(
    label: String,
    amountText: String,
    accentColor: Color,
    isIncome: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isIncome) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TabularAmountText(
                text = amountText,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun TransactionListItem(
    tx: TransactionDetail,
    currencyCode: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val zone = ZoneId.systemDefault()
    val dateLabel = Instant.ofEpochMilli(tx.timestampEpochMillis)
        .atZone(zone)
        .toLocalDate()
        .format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))

    val iconKey = if (tx.type == TransactionType.TRANSFER) "transfer" else tx.categoryIconKey
    val iconColor = when (tx.type) {
        TransactionType.TRANSFER -> 0xFF7D4E7DL
        else -> tx.categoryColorArgb ?: 0xFF3F51B5L
    }

    val amountColor = when (tx.type) {
        TransactionType.INCOME -> MaterialTheme.colorScheme.secondary
        TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
        TransactionType.TRANSFER -> MaterialTheme.colorScheme.tertiary
    }
    val signedAmount = when (tx.type) {
        TransactionType.INCOME -> MoneyFormatter.formatMinor(tx.amountMinor, currencyCode, showPlusSign = true)
        TransactionType.EXPENSE -> "-${MoneyFormatter.formatMinor(tx.amountMinor, currencyCode)}"
        TransactionType.TRANSFER -> MoneyFormatter.formatMinor(tx.amountMinor, currencyCode)
    }

    val subtitle = when (tx.type) {
        TransactionType.TRANSFER -> "${tx.accountName} → ${tx.destinationAccountName.orEmpty()} · $dateLabel"
        else -> "${tx.accountName} · $dateLabel"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryIconCircle(iconKey = iconKey, colorArgb = iconColor)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = tx.title.ifBlank { tx.categoryName ?: stringResource(R.string.transactions_type_transfer) },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                SpacePillBadge(space = tx.space)
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!tx.originalCurrencyCode.isNullOrBlank() && tx.originalAmountMinor != null) {
                Text(
                    text = stringResource(
                        R.string.transactions_original_currency_badge,
                        MoneyFormatter.formatMinor(tx.originalAmountMinor, tx.originalCurrencyCode),
                        tx.originalCurrencyCode,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        TabularAmountText(
            text = signedAmount,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = amountColor,
        )
    }
}

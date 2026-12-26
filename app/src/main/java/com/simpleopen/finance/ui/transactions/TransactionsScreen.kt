package com.simpleopen.finance.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.simpleopen.finance.R
import com.simpleopen.finance.domain.model.SpaceFilter
import com.simpleopen.finance.domain.model.TransactionDetail
import com.simpleopen.finance.domain.model.TransactionType
import com.simpleopen.finance.ui.FinanceUiState
import com.simpleopen.finance.ui.components.MonthSelectorRow
import com.simpleopen.finance.ui.components.SpaceSegmentedFilter
import com.simpleopen.finance.ui.components.TransactionListItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TransactionsScreen(
    uiState: FinanceUiState,
    onSpaceFilterChange: (SpaceFilter) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onTypeFilterChange: (TransactionType?) -> Unit,
    onOpenTransaction: (TransactionDetail) -> Unit,
    onOpenRecurring: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currencyCode = uiState.preferences.currencyCode
    val timeZone = ZoneId.systemDefault()
    val currentDay = remember { LocalDate.now() }
    val previousDay = remember { currentDay.minusDays(1) }

    val dailyBuckets = remember(uiState.filteredMonthTransactions) {
        uiState.filteredMonthTransactions.groupBy { entry ->
            Instant.ofEpochMilli(entry.timestampEpochMillis).atZone(timeZone).toLocalDate()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("transactions_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.transactions_title),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = pluralStringResource(
                            R.plurals.transactions_count,
                            uiState.filteredMonthTransactions.size,
                            uiState.filteredMonthTransactions.size,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = onOpenRecurring,
                    modifier = Modifier.testTag("open_recurring_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Repeat,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                    Text(stringResource(R.string.transactions_recurring_button))
                }
            }
        }

        item {
            SpaceSegmentedFilter(
                selected = uiState.spaceFilter,
                onSelected = onSpaceFilterChange,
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
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("transactions_search_input"),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                placeholder = { Text(stringResource(R.string.transactions_search_hint)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.action_search),
                    )
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_clear),
                            )
                        }
                    }
                },
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = uiState.typeFilter == null,
                        onClick = { onTypeFilterChange(null) },
                        label = { Text(stringResource(R.string.transactions_filter_all_types)) },
                    )
                }
                item {
                    FilterChip(
                        selected = uiState.typeFilter == TransactionType.EXPENSE,
                        onClick = { onTypeFilterChange(TransactionType.EXPENSE) },
                        label = { Text(stringResource(R.string.transactions_type_expense)) },
                    )
                }
                item {
                    FilterChip(
                        selected = uiState.typeFilter == TransactionType.INCOME,
                        onClick = { onTypeFilterChange(TransactionType.INCOME) },
                        label = { Text(stringResource(R.string.transactions_type_income)) },
                    )
                }
                item {
                    FilterChip(
                        selected = uiState.typeFilter == TransactionType.TRANSFER,
                        onClick = { onTypeFilterChange(TransactionType.TRANSFER) },
                        label = { Text(stringResource(R.string.transactions_type_transfer)) },
                    )
                }
            }
        }

        if (dailyBuckets.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.transactions_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
        } else {
            dailyBuckets.forEach { (localDate, entries) ->
                item(key = "day_label_$localDate") {
                    val dateTitle = when (localDate) {
                        currentDay -> stringResource(R.string.label_today)
                        previousDay -> stringResource(R.string.label_yesterday)
                        else -> localDate.format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.getDefault()))
                            .replaceFirstChar { it.titlecase(Locale.getDefault()) }
                    }
                    Text(
                        text = dateTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                    )
                }
                item(key = "day_group_$localDate") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            entries.forEachIndexed { index, entry ->
                                TransactionListItem(
                                    tx = entry,
                                    currencyCode = currencyCode,
                                    onClick = { onOpenTransaction(entry) },
                                )
                                if (index < entries.lastIndex) {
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
}

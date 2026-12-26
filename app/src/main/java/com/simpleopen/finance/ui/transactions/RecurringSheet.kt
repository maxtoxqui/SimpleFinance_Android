package com.simpleopen.finance.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.simpleopen.finance.R
import com.simpleopen.finance.data.local.CategoryEntity
import com.simpleopen.finance.data.local.RecurringRuleEntity
import com.simpleopen.finance.domain.model.AccountWithBalance
import com.simpleopen.finance.domain.model.CategoryType
import com.simpleopen.finance.domain.model.MoneyFormatter
import com.simpleopen.finance.domain.model.RecurrenceFrequency
import com.simpleopen.finance.domain.model.TransactionType
import com.simpleopen.finance.ui.components.SpacePillBadge
import com.simpleopen.finance.ui.components.TabularAmountText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecurringRulesSheet(
    rules: List<RecurringRuleEntity>,
    accounts: List<AccountWithBalance>,
    categories: List<CategoryEntity>,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSaveRule: (RecurringRuleEntity) -> Unit,
    onDeleteRule: (RecurringRuleEntity) -> Unit,
    onPostNow: (RecurringRuleEntity) -> Unit,
    onSkip: (RecurringRuleEntity) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showCreateForm by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.recurring_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                FilledTonalButton(
                    onClick = { showCreateForm = !showCreateForm },
                    modifier = Modifier.testTag("toggle_new_recurring_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text(stringResource(R.string.action_add))
                }
            }

            if (showCreateForm) {
                NewRecurringRuleForm(
                    accounts = accounts,
                    categories = categories,
                    currencyCode = currencyCode,
                    onSave = {
                        onSaveRule(it)
                        showCreateForm = false
                    },
                    onCancel = { showCreateForm = false },
                )
                HorizontalDivider()
            }

            if (rules.isEmpty() && !showCreateForm) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.recurring_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            } else {
                val todayEpoch = LocalDate.now().toEpochDay()
                val fmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
                rules.forEach { rule ->
                    val dueDate = LocalDate.ofEpochDay(rule.nextDueEpochDay)
                    val isDue = rule.isActive && rule.nextDueEpochDay <= todayEpoch
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDue) {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(rule.title, style = MaterialTheme.typography.titleSmall)
                                        SpacePillBadge(space = rule.space)
                                    }
                                    Text(
                                        text = "${frequencyLabel(rule.frequency)} · ${stringResource(R.string.recurring_next_due, dueDate.format(fmt))}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TabularAmountText(
                                    text = MoneyFormatter.formatMinor(rule.amountMinor, currencyCode),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                IconButton(onClick = { onDeleteRule(rule) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.action_delete),
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                            if (rule.isActive) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilledTonalButton(onClick = { onPostNow(rule) }) {
                                        Text(stringResource(R.string.action_post_now))
                                    }
                                    OutlinedButton(onClick = { onSkip(rule) }) {
                                        Text(stringResource(R.string.action_skip))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewRecurringRuleForm(
    accounts: List<AccountWithBalance>,
    categories: List<CategoryEntity>,
    currencyCode: String,
    onSave: (RecurringRuleEntity) -> Unit,
    onCancel: () -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var txType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var frequency by remember { mutableStateOf(RecurrenceFrequency.MONTHLY) }
    var selectedAccountId by remember { mutableLongStateOf(accounts.firstOrNull()?.id ?: 0L) }
    var selectedCategoryId by remember {
        mutableStateOf(categories.firstOrNull { it.type == CategoryType.EXPENSE }?.id)
    }
    var autoPost by remember { mutableStateOf(true) }

    val eligibleCats = remember(categories, txType) {
        val t = if (txType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        categories.filter { it.type == t }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.recurring_add_title), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(stringResource(R.string.transactions_field_title)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text(stringResource(R.string.transactions_field_amount, currencyCode)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                TransactionType.EXPENSE to R.string.transactions_type_expense,
                TransactionType.INCOME to R.string.transactions_type_income,
            ).forEach { (type, resId) ->
                FilterChip(
                    selected = txType == type,
                    onClick = {
                        txType = type
                        val expected = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
                        selectedCategoryId = categories.firstOrNull { it.type == expected }?.id
                    },
                    label = { Text(stringResource(resId)) },
                )
            }
        }
        Text(stringResource(R.string.recurring_frequency_label), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RecurrenceFrequency.entries.forEach { freq ->
                FilterChip(
                    selected = frequency == freq,
                    onClick = { frequency = freq },
                    label = { Text(frequencyLabel(freq)) },
                )
            }
        }
        Text(stringResource(R.string.transactions_field_account), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            accounts.forEach { acc ->
                FilterChip(
                    selected = selectedAccountId == acc.id,
                    onClick = { selectedAccountId = acc.id },
                    label = { Text(acc.name) },
                )
            }
        }
        Text(stringResource(R.string.transactions_field_category), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            eligibleCats.forEach { cat ->
                FilterChip(
                    selected = selectedCategoryId == cat.id,
                    onClick = { selectedCategoryId = cat.id },
                    label = { Text(cat.name) },
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.recurring_auto_post), style = MaterialTheme.typography.bodyMedium)
            Switch(checked = autoPost, onCheckedChange = { autoPost = it })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.action_cancel))
            }
            val parsedMinor = MoneyFormatter.parseToMinor(amountText, currencyCode)
            val selectedAccount = accounts.firstOrNull { it.id == selectedAccountId }
            val canSave = title.isNotBlank() && parsedMinor != null && parsedMinor > 0L && selectedAccount != null
            Button(
                enabled = canSave,
                onClick = {
                    val minor = parsedMinor ?: return@Button
                    val account = selectedAccount ?: return@Button
                    if (minor <= 0L || title.isBlank()) return@Button
                    onSave(
                        RecurringRuleEntity(
                            space = account.space,
                            type = txType,
                            amountMinor = minor,
                            accountId = account.id,
                            categoryId = selectedCategoryId,
                            title = title.trim(),
                            frequency = frequency,
                            nextDueEpochDay = LocalDate.now().toEpochDay(),
                            autoPost = autoPost,
                            isActive = true,
                        ),
                    )
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.action_save))
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun frequencyLabel(frequency: RecurrenceFrequency): String = when (frequency) {
    RecurrenceFrequency.DAILY -> stringResource(R.string.recurring_freq_daily)
    RecurrenceFrequency.WEEKLY -> stringResource(R.string.recurring_freq_weekly)
    RecurrenceFrequency.BIWEEKLY -> stringResource(R.string.recurring_freq_biweekly)
    RecurrenceFrequency.MONTHLY -> stringResource(R.string.recurring_freq_monthly)
    RecurrenceFrequency.YEARLY -> stringResource(R.string.recurring_freq_yearly)
}

package com.simpleopen.finance.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.simpleopen.finance.R
import com.simpleopen.finance.data.local.CategoryEntity
import com.simpleopen.finance.domain.model.AccountWithBalance
import com.simpleopen.finance.domain.model.LedgerSpace
import com.simpleopen.finance.domain.model.MoneyFormatter
import com.simpleopen.finance.domain.model.TransactionType
import com.simpleopen.finance.ui.components.FinanceIconCatalog
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@Composable
internal fun TransactionEditorHeader(
    isEditing: Boolean,
    voiceAvailable: Boolean,
    canDelete: Boolean,
    onStartVoice: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(
                if (isEditing) R.string.transactions_edit_title else R.string.transactions_add_title,
            ),
            style = MaterialTheme.typography.titleLarge,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (voiceAvailable) {
                IconButton(
                    onClick = onStartVoice,
                    modifier = Modifier.testTag("voice_input_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = stringResource(R.string.action_voice_input),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (canDelete) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_transaction_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
internal fun TransactionTypeSelector(
    selected: TransactionType,
    onSelect: (TransactionType) -> Unit,
) {
    val types = listOf(
        TransactionType.EXPENSE to stringResource(R.string.transactions_type_expense),
        TransactionType.INCOME to stringResource(R.string.transactions_type_income),
        TransactionType.TRANSFER to stringResource(R.string.transactions_type_transfer),
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        types.forEachIndexed { idx, (type, label) ->
            SegmentedButton(
                selected = selected == type,
                onClick = { onSelect(type) },
                shape = SegmentedButtonDefaults.itemShape(idx, types.size),
            ) {
                Text(label, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun ForeignCurrencyToggleRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CurrencyExchange,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = stringResource(R.string.transactions_foreign_currency_toggle),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag("foreign_currency_switch"),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ForeignCurrencyCard(
    mainCurrencyCode: String,
    foreignOptions: List<String>,
    selectedCurrency: String,
    foreignAmountText: String,
    rateText: String,
    rememberRate: Boolean,
    convertedMinor: Long?,
    onCurrencySelect: (String) -> Unit,
    onForeignAmountChange: (String) -> Unit,
    onRateChange: (String) -> Unit,
    onRememberRateChange: (Boolean) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                foreignOptions.take(6).forEach { code ->
                    FilterChip(
                        selected = selectedCurrency == code,
                        onClick = { onCurrencySelect(code) },
                        label = { Text(code) },
                    )
                }
            }
            OutlinedTextField(
                value = foreignAmountText,
                onValueChange = onForeignAmountChange,
                label = { Text("${stringResource(R.string.transactions_foreign_amount)} ($selectedCurrency)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = rateText,
                onValueChange = onRateChange,
                label = {
                    Text(stringResource(R.string.transactions_exchange_rate, selectedCurrency, mainCurrencyCode))
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = rememberRate, onCheckedChange = onRememberRateChange)
                Text(
                    text = stringResource(R.string.transactions_remember_rate),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (convertedMinor != null) {
                Text(
                    text = stringResource(
                        R.string.transactions_converted_preview,
                        MoneyFormatter.formatMinor(convertedMinor, mainCurrencyCode),
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccountChipSection(
    label: String,
    accounts: List<AccountWithBalance>,
    selectedAccountId: Long,
    showSpaceTag: Boolean,
    onSelect: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            accounts.forEach { acc ->
                val chipLabel = if (showSpaceTag) {
                    val spaceTag = stringResource(
                        if (acc.space == LedgerSpace.PROFESSIONAL) {
                            R.string.space_professional
                        } else {
                            R.string.space_personal
                        },
                    )
                    "${acc.name} · $spaceTag"
                } else {
                    acc.name
                }
                FilterChip(
                    selected = selectedAccountId == acc.id,
                    onClick = { onSelect(acc.id) },
                    label = { Text(chipLabel) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategoryChipSection(
    categories: List<CategoryEntity>,
    selectedCategoryId: Long?,
    onSelect: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.transactions_field_category),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCategoryId == cat.id,
                    onClick = { onSelect(cat.id) },
                    leadingIcon = {
                        Icon(
                            imageVector = FinanceIconCatalog.resolveIcon(cat.iconKey),
                            contentDescription = null,
                            tint = Color(cat.colorArgb),
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    label = { Text(cat.name) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TransactionDatePickerDialog(
    initialTimestampMillis: Long,
    onDateSelected: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialTimestampMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    datePickerState.selectedDateMillis?.let { utcMillis ->
                        val pickedDate = Instant.ofEpochMilli(utcMillis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                        val localNoonMillis = pickedDate
                            .atTime(12, 0)
                            .atZone(ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli()
                        onDateSelected(localNoonMillis)
                    } ?: onDismiss()
                },
            ) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    ) {
        DatePicker(state = datePickerState)
    }
}

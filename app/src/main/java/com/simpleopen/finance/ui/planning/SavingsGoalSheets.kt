package com.simpleopen.finance.ui.planning

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.simpleopen.finance.R
import com.simpleopen.finance.data.local.SavingsGoalEntity
import com.simpleopen.finance.domain.model.AccountWithBalance
import com.simpleopen.finance.domain.model.LedgerSpace
import com.simpleopen.finance.domain.model.MoneyFormatter
import com.simpleopen.finance.domain.model.SavingsGoalProgress

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavingsGoalEditorSheet(
    editing: SavingsGoalProgress?,
    defaultSpace: LedgerSpace,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (SavingsGoalEntity) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(editing) { mutableStateOf(editing?.name.orEmpty()) }
    var space by remember(editing) { mutableStateOf(editing?.space ?: defaultSpace) }
    var targetText by remember(editing) {
        mutableStateOf(
            editing?.let { MoneyFormatter.minorToEditableString(it.targetAmountMinor, currencyCode) }.orEmpty(),
        )
    }
    var savedText by remember(editing) {
        mutableStateOf(
            editing?.let { MoneyFormatter.minorToEditableString(it.savedAmountMinor, currencyCode) } ?: "0",
        )
    }

    val targetMinor = MoneyFormatter.parseToMinor(targetText, currencyCode)
    val canSave = name.isNotBlank() && targetMinor != null && targetMinor > 0L

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(
                    if (editing == null) R.string.goals_add_title else R.string.goals_edit_title,
                ),
                style = MaterialTheme.typography.titleLarge,
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.goals_field_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = space == LedgerSpace.PERSONAL,
                    onClick = { space = LedgerSpace.PERSONAL },
                    label = { Text(stringResource(R.string.space_personal)) },
                )
                FilterChip(
                    selected = space == LedgerSpace.PROFESSIONAL,
                    onClick = { space = LedgerSpace.PROFESSIONAL },
                    label = { Text(stringResource(R.string.space_professional)) },
                )
            }
            OutlinedTextField(
                value = targetText,
                onValueChange = { targetText = it },
                label = { Text(stringResource(R.string.goals_field_target, currencyCode)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = savedText,
                onValueChange = { savedText = it },
                label = { Text(stringResource(R.string.goals_field_saved, currencyCode)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    val target = targetMinor ?: return@Button
                    val saved = MoneyFormatter.parseToMinor(savedText, currencyCode) ?: 0L
                    if (name.isBlank() || target <= 0L) return@Button
                    onSave(
                        SavingsGoalEntity(
                            id = editing?.id ?: 0L,
                            space = space,
                            name = name.trim(),
                            targetAmountMinor = target,
                            savedAmountMinor = saved.coerceAtLeast(0L),
                        ),
                    )
                    onDismiss()
                },
                enabled = canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(stringResource(R.string.action_save))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ContributeGoalSheet(
    goal: SavingsGoalProgress,
    accounts: List<AccountWithBalance>,
    currencyCode: String,
    onDismiss: () -> Unit,
    onContribute: (Long, Long?) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountText by remember { mutableStateOf("") }
    var deductFromAccount by remember { mutableStateOf(false) }
    var selectedAccountId by remember {
        mutableLongStateOf(
            accounts.firstOrNull { it.space == goal.space }?.id ?: accounts.firstOrNull()?.id ?: 0L,
        )
    }

    val amountMinor = MoneyFormatter.parseToMinor(amountText, currencyCode)
    val canContribute = amountMinor != null && amountMinor > 0L

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.goals_contribute_title, goal.name),
                style = MaterialTheme.typography.titleLarge,
            )
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text(stringResource(R.string.goals_contribute_amount, currencyCode)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (accounts.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = deductFromAccount,
                        onCheckedChange = { deductFromAccount = it },
                    )
                    Text(
                        text = stringResource(R.string.goals_contribute_deduct_account),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (deductFromAccount) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        accounts.forEach { acc ->
                            FilterChip(
                                selected = selectedAccountId == acc.id,
                                onClick = { selectedAccountId = acc.id },
                                label = { Text(acc.name) },
                            )
                        }
                    }
                }
            }
            Button(
                onClick = {
                    val minor = amountMinor ?: return@Button
                    if (minor <= 0L) return@Button
                    val accountId = if (deductFromAccount && selectedAccountId > 0L) selectedAccountId else null
                    onContribute(minor, accountId)
                },
                enabled = canContribute,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(stringResource(R.string.action_contribute))
            }
        }
    }
}

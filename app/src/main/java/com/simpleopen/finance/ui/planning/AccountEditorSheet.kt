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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.simpleopen.finance.data.local.AccountEntity
import com.simpleopen.finance.domain.model.AccountType
import com.simpleopen.finance.domain.model.AccountWithBalance
import com.simpleopen.finance.domain.model.LedgerSpace
import com.simpleopen.finance.domain.model.MoneyFormatter
import com.simpleopen.finance.ui.components.ColorPickerRow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccountEditorSheet(
    editing: AccountWithBalance?,
    defaultSpace: LedgerSpace,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (AccountEntity) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(editing) { mutableStateOf(editing?.name.orEmpty()) }
    var space by remember(editing) { mutableStateOf(editing?.space ?: defaultSpace) }
    var type by remember(editing) { mutableStateOf(editing?.type ?: AccountType.CHECKING) }
    var initialBalanceText by remember(editing) {
        mutableStateOf(
            editing?.let { MoneyFormatter.minorToEditableString(it.initialBalanceMinor, currencyCode) } ?: "0",
        )
    }
    var colorArgb by remember(editing) { mutableLongStateOf(editing?.colorArgb ?: 0xFF3F51B5L) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        if (editing == null) R.string.accounts_add_title else R.string.accounts_edit_title,
                    ),
                    style = MaterialTheme.typography.titleLarge,
                )
                if (editing != null && onDelete != null) {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.accounts_field_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(stringResource(R.string.space_label), style = MaterialTheme.typography.labelLarge)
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

            Text(stringResource(R.string.accounts_field_type), style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val typeLabels = listOf(
                    AccountType.CASH to R.string.accounts_type_cash,
                    AccountType.CHECKING to R.string.accounts_type_checking,
                    AccountType.SAVINGS to R.string.accounts_type_savings,
                    AccountType.CREDIT to R.string.accounts_type_credit,
                    AccountType.INVESTMENT to R.string.accounts_type_investment,
                    AccountType.OTHER to R.string.accounts_type_other,
                )
                typeLabels.forEach { (accType, resId) ->
                    FilterChip(
                        selected = type == accType,
                        onClick = { type = accType },
                        label = { Text(stringResource(resId)) },
                    )
                }
            }

            OutlinedTextField(
                value = initialBalanceText,
                onValueChange = { initialBalanceText = it },
                label = { Text("${stringResource(R.string.accounts_field_initial_balance)} ($currencyCode)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            ColorPickerRow(selectedArgb = colorArgb, onSelect = { colorArgb = it })

            Button(
                onClick = {
                    if (name.isBlank()) return@Button
                    val initMinor = MoneyFormatter.parseToMinor(initialBalanceText, currencyCode) ?: 0L
                    onSave(
                        AccountEntity(
                            id = editing?.id ?: 0L,
                            name = name.trim(),
                            space = space,
                            type = type,
                            initialBalanceMinor = initMinor,
                            iconKey = type.name.lowercase(),
                            colorArgb = colorArgb,
                        ),
                    )
                    onDismiss()
                },
                enabled = name.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(stringResource(R.string.action_save))
            }
        }
    }

    if (showDeleteConfirm && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.action_delete)) },
            text = { Text(stringResource(R.string.accounts_delete_confirm)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                        onDismiss()
                    },
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

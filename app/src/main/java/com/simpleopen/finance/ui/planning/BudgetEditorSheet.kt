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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.simpleopen.finance.R
import com.simpleopen.finance.data.local.BudgetEntity
import com.simpleopen.finance.data.local.CategoryEntity
import com.simpleopen.finance.domain.model.BudgetStatus
import com.simpleopen.finance.domain.model.CategoryType
import com.simpleopen.finance.domain.model.LedgerSpace
import com.simpleopen.finance.domain.model.MoneyFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BudgetEditorSheet(
    editing: BudgetStatus?,
    defaultSpace: LedgerSpace,
    yearMonth: String,
    categories: List<CategoryEntity>,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (BudgetEntity) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val expenseCategories = remember(categories) { categories.filter { it.type == CategoryType.EXPENSE } }
    var space by remember(editing) { mutableStateOf(editing?.space ?: defaultSpace) }
    var selectedCategoryId by remember(editing) {
        mutableStateOf(editing?.categoryId ?: expenseCategories.firstOrNull()?.id)
    }
    var limitText by remember(editing) {
        mutableStateOf(
            editing?.let { MoneyFormatter.minorToEditableString(it.limitMinor, currencyCode) }.orEmpty(),
        )
    }

    val parsedLimitMinor = MoneyFormatter.parseToMinor(limitText, currencyCode)
    val canSave = selectedCategoryId != null && parsedLimitMinor != null && parsedLimitMinor > 0L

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
                    if (editing == null) R.string.budgets_add_title else R.string.budgets_edit_title,
                ),
                style = MaterialTheme.typography.titleLarge,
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

            Text(stringResource(R.string.transactions_field_category), style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                expenseCategories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id },
                        label = { Text(cat.name) },
                    )
                }
            }

            OutlinedTextField(
                value = limitText,
                onValueChange = { limitText = it },
                label = { Text(stringResource(R.string.budgets_field_limit, currencyCode)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = {
                    val catId = selectedCategoryId ?: return@Button
                    val limitMinor = parsedLimitMinor ?: return@Button
                    if (limitMinor <= 0L) return@Button
                    onSave(
                        BudgetEntity(
                            id = editing?.budgetId ?: 0L,
                            space = space,
                            categoryId = catId,
                            yearMonth = yearMonth,
                            limitMinor = limitMinor,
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

package com.simpleopen.finance.ui.planning

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.simpleopen.finance.R
import com.simpleopen.finance.data.local.AccountEntity
import com.simpleopen.finance.data.local.BudgetEntity
import com.simpleopen.finance.data.local.CategoryEntity
import com.simpleopen.finance.data.local.SavingsGoalEntity
import com.simpleopen.finance.domain.model.AccountType
import com.simpleopen.finance.domain.model.AccountWithBalance
import com.simpleopen.finance.domain.model.BudgetStatus
import com.simpleopen.finance.domain.model.CategoryType
import com.simpleopen.finance.domain.model.LedgerSpace
import com.simpleopen.finance.domain.model.MoneyFormatter
import com.simpleopen.finance.domain.model.SavingsGoalProgress
import com.simpleopen.finance.ui.components.CategoryIconCircle
import com.simpleopen.finance.ui.components.FinanceIconCatalog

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
                    text = stringResource(if (editing == null) R.string.accounts_add_title else R.string.accounts_edit_title),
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
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
    val expenseCats = remember(categories) { categories.filter { it.type == CategoryType.EXPENSE } }
    var space by remember(editing) { mutableStateOf(editing?.space ?: defaultSpace) }
    var selectedCategoryId by remember(editing) {
        mutableStateOf(editing?.categoryId ?: expenseCats.firstOrNull()?.id)
    }
    var limitText by remember(editing) {
        mutableStateOf(
            editing?.let { MoneyFormatter.minorToEditableString(it.limitMinor, currencyCode) }.orEmpty(),
        )
    }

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
                text = stringResource(if (editing == null) R.string.budgets_add_title else R.string.budgets_edit_title),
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
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                expenseCats.forEach { cat ->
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
                    val limitMinor = MoneyFormatter.parseToMinor(limitText, currencyCode) ?: return@Button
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
                text = stringResource(if (editing == null) R.string.goals_add_title else R.string.goals_edit_title),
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
                    val targetMinor = MoneyFormatter.parseToMinor(targetText, currencyCode) ?: return@Button
                    val savedMinor = MoneyFormatter.parseToMinor(savedText, currencyCode) ?: 0L
                    if (name.isBlank() || targetMinor <= 0L) return@Button
                    onSave(
                        SavingsGoalEntity(
                            id = editing?.id ?: 0L,
                            space = space,
                            name = name.trim(),
                            targetAmountMinor = targetMinor,
                            savedAmountMinor = savedMinor.coerceAtLeast(0L),
                        ),
                    )
                    onDismiss()
                },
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
        mutableLongStateOf(accounts.firstOrNull { it.space == goal.space }?.id ?: accounts.firstOrNull()?.id ?: 0L)
    }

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
                    val minor = MoneyFormatter.parseToMinor(amountText, currencyCode) ?: return@Button
                    if (minor <= 0L) return@Button
                    onContribute(minor, if (deductFromAccount && selectedAccountId > 0L) selectedAccountId else null)
                },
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoriesManagerSheet(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSaveCategory: (CategoryEntity) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showForm by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(CategoryType.EXPENSE) }
    var iconKey by remember { mutableStateOf("category") }
    var colorArgb by remember { mutableLongStateOf(0xFF3F51B5L) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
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
                Text(stringResource(R.string.categories_title), style = MaterialTheme.typography.titleLarge)
                FilledTonalButton(onClick = { showForm = !showForm }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.action_add), modifier = Modifier.padding(start = 4.dp))
                }
            }

            if (showForm) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.categories_field_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == CategoryType.EXPENSE,
                        onClick = { type = CategoryType.EXPENSE },
                        label = { Text(stringResource(R.string.transactions_type_expense)) },
                    )
                    FilterChip(
                        selected = type == CategoryType.INCOME,
                        onClick = { type = CategoryType.INCOME },
                        label = { Text(stringResource(R.string.transactions_type_income)) },
                    )
                }
                Text(stringResource(R.string.categories_field_icon), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FinanceIconCatalog.categoryIcons.forEach { (key, vec) ->
                        FilterChip(
                            selected = iconKey == key,
                            onClick = { iconKey = key },
                            label = { Icon(vec, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        )
                    }
                }
                ColorPickerRow(selectedArgb = colorArgb, onSelect = { colorArgb = it })
                Button(
                    onClick = {
                        if (name.isBlank()) return@Button
                        onSaveCategory(
                            CategoryEntity(
                                name = name.trim(),
                                type = type,
                                iconKey = iconKey,
                                colorArgb = colorArgb,
                            ),
                        )
                        name = ""
                        showForm = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.action_save))
                }
                HorizontalDivider()
            }

            categories.forEach { cat ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CategoryIconCircle(iconKey = cat.iconKey, colorArgb = cat.colorArgb, size = 36.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = stringResource(
                                    if (cat.type == CategoryType.INCOME) {
                                        R.string.transactions_type_income
                                    } else {
                                        R.string.transactions_type_expense
                                    },
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!cat.isDefault) {
                            IconButton(onClick = { onDeleteCategory(cat) }) {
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
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPickerRow(
    selectedArgb: Long,
    onSelect: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.categories_field_color), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FinanceIconCatalog.paletteColors.forEach { argb ->
                val isSelected = selectedArgb == argb
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .then(
                            if (isSelected) {
                                Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            } else {
                                Modifier
                            },
                        )
                        .clickable { onSelect(argb) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

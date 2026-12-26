package com.simpleopen.finance.ui.transactions

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.simpleopen.finance.R
import com.simpleopen.finance.data.local.AccountEntity
import com.simpleopen.finance.data.local.CategoryEntity
import com.simpleopen.finance.data.local.ExchangeRateEntity
import com.simpleopen.finance.data.local.TransactionEntity
import com.simpleopen.finance.domain.model.AccountWithBalance
import com.simpleopen.finance.domain.model.CategoryType
import com.simpleopen.finance.domain.model.LedgerSpace
import com.simpleopen.finance.domain.model.MoneyFormatter
import com.simpleopen.finance.domain.model.SpaceFilter
import com.simpleopen.finance.domain.model.TransactionDetail
import com.simpleopen.finance.domain.model.TransactionType
import com.simpleopen.finance.domain.voice.VoiceExpenseParser
import com.simpleopen.finance.ui.components.FinanceIconCatalog
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditorSheet(
    editing: TransactionDetail?,
    defaultSpaceFilter: SpaceFilter,
    mainCurrencyCode: String,
    accounts: List<AccountWithBalance>,
    categories: List<CategoryEntity>,
    savedRates: List<ExchangeRateEntity>,
    onDismiss: () -> Unit,
    onSave: (TransactionEntity, Boolean) -> Unit,
    onDelete: ((TransactionDetail) -> Unit)? = null,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var txType by remember(editing) { mutableStateOf(editing?.type ?: TransactionType.EXPENSE) }
    var amountText by remember(editing) {
        mutableStateOf(
            editing?.let { MoneyFormatter.minorToEditableString(it.amountMinor, mainCurrencyCode) }.orEmpty(),
        )
    }
    var title by remember(editing) { mutableStateOf(editing?.title.orEmpty()) }
    var note by remember(editing) { mutableStateOf(editing?.note.orEmpty()) }

    val preferredAccountId = remember(editing, accounts, defaultSpaceFilter) {
        editing?.accountId
            ?: accounts.firstOrNull { defaultSpaceFilter.matches(it.space) }?.id
            ?: accounts.firstOrNull()?.id
            ?: 0L
    }
    var selectedAccountId by remember(editing) { mutableLongStateOf(preferredAccountId) }
    var destAccountId by remember(editing) {
        mutableLongStateOf(
            editing?.destinationAccountId
                ?: accounts.firstOrNull { it.id != preferredAccountId }?.id
                ?: 0L,
        )
    }

    val initialCatType = if (txType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
    var selectedCategoryId by remember(editing) {
        mutableStateOf(
            editing?.categoryId ?: categories.firstOrNull { it.type == initialCatType }?.id,
        )
    }
    var timestampMillis by remember(editing) {
        mutableLongStateOf(editing?.timestampEpochMillis ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }

    // Offline foreign currency conversion state
    var useForeignCurrency by remember(editing) {
        mutableStateOf(!editing?.originalCurrencyCode.isNullOrBlank())
    }
    val foreignOptions = remember(mainCurrencyCode) {
        MoneyFormatter.commonCurrencies.filter { !it.equals(mainCurrencyCode, ignoreCase = true) }
    }
    var foreignCurrency by remember(editing) {
        mutableStateOf(editing?.originalCurrencyCode ?: foreignOptions.firstOrNull() ?: "USD")
    }
    var foreignAmountText by remember(editing) {
        mutableStateOf(
            if (editing?.originalAmountMinor != null && !editing.originalCurrencyCode.isNullOrBlank()) {
                MoneyFormatter.minorToEditableString(editing.originalAmountMinor, editing.originalCurrencyCode)
            } else {
                ""
            },
        )
    }
    val rateMap = remember(savedRates) { savedRates.associateBy { it.currencyCode.uppercase() } }
    var rateText by remember(editing) {
        mutableStateOf(
            editing?.exchangeRateMicros?.let { MoneyFormatter.formatRateMicros(it) }
                ?: rateMap[foreignCurrency.uppercase()]?.let { MoneyFormatter.formatRateMicros(it.rateToMainMicros) }
                ?: "",
        )
    }
    var rememberRate by remember { mutableStateOf(true) }
    var voiceFeedback by remember { mutableStateOf<String?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val voicePromptText = stringResource(R.string.transactions_voice_prompt)
    val voiceAvailable = remember(context) {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).resolveActivity(context.packageManager) != null
    }
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val transcript = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            .orEmpty()
        if (transcript.isBlank()) return@rememberLauncherForActivityResult

        val parsed = VoiceExpenseParser.parse(
            spokenText = transcript,
            categories = categories,
            accounts = accounts.map {
                AccountEntity(id = it.id, name = it.name, space = it.space, type = it.type)
            },
        )
        txType = parsed.type
        if (parsed.amountDecimalText != null) {
            useForeignCurrency = false
            amountText = parsed.amountDecimalText
        }
        parsed.matchedCategoryId?.let { selectedCategoryId = it }
        parsed.matchedAccountId?.let { selectedAccountId = it }
        title = parsed.suggestedTitle
        voiceFeedback = context.getString(R.string.transactions_voice_filled, transcript)
        validationError = null
    }

    val convertedForeignMinor: Long? = remember(
        useForeignCurrency,
        foreignAmountText,
        rateText,
        foreignCurrency,
        mainCurrencyCode,
    ) {
        if (!useForeignCurrency) return@remember null
        val fMinor = MoneyFormatter.parseToMinor(foreignAmountText, foreignCurrency)
        val rateMicros = MoneyFormatter.parseRateToMicros(rateText)
        if (fMinor != null && fMinor > 0L && rateMicros != null && rateMicros > 0L) {
            MoneyFormatter.convertForeignToMainMinor(fMinor, foreignCurrency, mainCurrencyCode, rateMicros)
        } else {
            null
        }
    }

    val eligibleCategories = remember(categories, txType) {
        val catType = if (txType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        categories.filter { it.type == catType }
    }

    val errInvalidAmount = stringResource(R.string.transactions_error_invalid_amount)
    val errMissingAccount = stringResource(R.string.transactions_error_missing_account)
    val errSameAccount = stringResource(R.string.transactions_error_same_account)
    val errMissingCategory = stringResource(R.string.transactions_error_missing_category)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TransactionEditorHeader(
                isEditing = editing != null,
                voiceAvailable = voiceAvailable,
                canDelete = editing != null && onDelete != null,
                onStartVoice = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                        )
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                        putExtra(RecognizerIntent.EXTRA_PROMPT, voicePromptText)
                    }
                    speechLauncher.launch(intent)
                },
                onDelete = {
                    if (editing != null && onDelete != null) {
                        onDelete(editing)
                        onDismiss()
                    }
                },
            )

            if (voiceFeedback != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = voiceFeedback!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            TransactionTypeSelector(
                selected = txType,
                onSelect = { type ->
                    txType = type
                    if (type != TransactionType.TRANSFER) {
                        val expected = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
                        if (categories.none { it.id == selectedCategoryId && it.type == expected }) {
                            selectedCategoryId = categories.firstOrNull { it.type == expected }?.id
                        }
                    }
                },
            )

            ForeignCurrencyToggleRow(
                checked = useForeignCurrency,
                onCheckedChange = { enabled ->
                    useForeignCurrency = enabled
                    if (enabled && rateText.isBlank()) {
                        rateMap[foreignCurrency.uppercase()]?.let {
                            rateText = MoneyFormatter.formatRateMicros(it.rateToMainMicros)
                        }
                    }
                },
            )

            if (!useForeignCurrency) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        validationError = null
                    },
                    label = { Text(stringResource(R.string.transactions_field_amount, mainCurrencyCode)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transaction_amount_input"),
                )
            } else {
                ForeignCurrencyCard(
                    mainCurrencyCode = mainCurrencyCode,
                    foreignOptions = foreignOptions,
                    selectedCurrency = foreignCurrency,
                    foreignAmountText = foreignAmountText,
                    rateText = rateText,
                    rememberRate = rememberRate,
                    convertedMinor = convertedForeignMinor,
                    onCurrencySelect = { code ->
                        foreignCurrency = code
                        rateText = rateMap[code]?.let {
                            MoneyFormatter.formatRateMicros(it.rateToMainMicros)
                        }.orEmpty()
                    },
                    onForeignAmountChange = {
                        foreignAmountText = it
                        validationError = null
                    },
                    onRateChange = {
                        rateText = it
                        validationError = null
                    },
                    onRememberRateChange = { rememberRate = it },
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.transactions_field_title)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("transaction_title_input"),
            )

            AccountChipSection(
                label = stringResource(
                    if (txType == TransactionType.TRANSFER) {
                        R.string.transactions_field_from_account
                    } else {
                        R.string.transactions_field_account
                    },
                ),
                accounts = accounts,
                selectedAccountId = selectedAccountId,
                showSpaceTag = true,
                onSelect = { selectedAccountId = it },
            )

            AnimatedVisibility(visible = txType == TransactionType.TRANSFER) {
                AccountChipSection(
                    label = stringResource(R.string.transactions_field_to_account),
                    accounts = accounts,
                    selectedAccountId = destAccountId,
                    showSpaceTag = false,
                    onSelect = { destAccountId = it },
                )
            }

            AnimatedVisibility(visible = txType != TransactionType.TRANSFER) {
                CategoryChipSection(
                    categories = eligibleCategories,
                    selectedCategoryId = selectedCategoryId,
                    onSelect = { selectedCategoryId = it },
                )
            }

            val formattedDate = Instant.ofEpochMilli(timestampMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("${stringResource(R.string.transactions_field_date)}: $formattedDate")
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.transactions_field_note)) },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            if (validationError != null) {
                Text(
                    text = validationError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Button(
                onClick = {
                    val amountMinor = if (useForeignCurrency) {
                        convertedForeignMinor
                    } else {
                        MoneyFormatter.parseToMinor(amountText, mainCurrencyCode)
                    }
                    if (amountMinor == null || amountMinor <= 0L) {
                        validationError = errInvalidAmount
                        return@Button
                    }
                    val account = accounts.firstOrNull { it.id == selectedAccountId }
                    if (account == null) {
                        validationError = errMissingAccount
                        return@Button
                    }
                    if (txType == TransactionType.TRANSFER &&
                        (destAccountId == 0L || destAccountId == selectedAccountId)
                    ) {
                        validationError = errSameAccount
                        return@Button
                    }
                    if (txType != TransactionType.TRANSFER && selectedCategoryId == null) {
                        validationError = errMissingCategory
                        return@Button
                    }

                    val entity = TransactionEntity(
                        id = editing?.id ?: 0L,
                        space = account.space,
                        type = txType,
                        amountMinor = amountMinor,
                        originalCurrencyCode = if (useForeignCurrency) foreignCurrency else null,
                        originalAmountMinor = if (useForeignCurrency) {
                            MoneyFormatter.parseToMinor(foreignAmountText, foreignCurrency)
                        } else null,
                        exchangeRateMicros = if (useForeignCurrency) {
                            MoneyFormatter.parseRateToMicros(rateText)
                        } else null,
                        accountId = account.id,
                        destinationAccountId = if (txType == TransactionType.TRANSFER) destAccountId else null,
                        categoryId = if (txType == TransactionType.TRANSFER) null else selectedCategoryId,
                        savingsGoalId = editing?.savingsGoalId,
                        title = title.trim(),
                        note = note.trim(),
                        timestampEpochMillis = timestampMillis,
                        recurringRuleId = editing?.recurringRuleId,
                    )
                    onSave(entity, useForeignCurrency && rememberRate)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_transaction_button"),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(stringResource(R.string.action_save))
            }
        }
    }

    if (showDatePicker) {
        TransactionDatePickerDialog(
            initialTimestampMillis = timestampMillis,
            onDateSelected = {
                timestampMillis = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }
}

@Composable
private fun TransactionEditorHeader(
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
private fun TransactionTypeSelector(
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
private fun ForeignCurrencyToggleRow(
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
private fun ForeignCurrencyCard(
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
private fun AccountChipSection(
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
private fun CategoryChipSection(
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
private fun TransactionDatePickerDialog(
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

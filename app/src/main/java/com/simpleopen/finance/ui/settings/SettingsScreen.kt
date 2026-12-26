package com.simpleopen.finance.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.simpleopen.finance.BuildConfig
import com.simpleopen.finance.R
import com.simpleopen.finance.data.local.ExchangeRateEntity
import com.simpleopen.finance.data.preferences.LockTimeoutOption
import com.simpleopen.finance.data.repository.VaultRestoreSummary
import com.simpleopen.finance.domain.model.MoneyFormatter
import com.simpleopen.finance.simpleopen.i18n.AppLanguage
import com.simpleopen.finance.simpleopen.theme.ThemeMode
import com.simpleopen.finance.ui.FinanceUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: FinanceUiState,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onCurrencyChange: (String) -> Unit,
    onSaveExchangeRate: (String, Long) -> Unit,
    onDeleteExchangeRate: (String) -> Unit,
    onOpenCategories: () -> Unit,
    onOpenRecurring: () -> Unit,
    onEnableAppLock: (String) -> Unit,
    onVerifyAndDisableAppLock: suspend (String) -> Boolean,
    onBiometricChange: (Boolean) -> Unit,
    onLockTimeoutChange: (LockTimeoutOption) -> Unit,
    onHideInRecentsChange: (Boolean) -> Unit,
    onExportEncryptedVault: suspend (String) -> ByteArray,
    onRestoreEncryptedVault: suspend (ByteArray, String) -> VaultRestoreSummary,
    onExportCsv: suspend () -> String,
    onImportCsv: suspend (String) -> Int,
    onShowSnackbar: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = uiState.preferences

    var showCurrencyDialog by remember { mutableStateOf(false) }
    var showRatesDialog by remember { mutableStateOf(false) }
    var showLockSetupDialog by remember { mutableStateOf(false) }
    var showLockDisableDialog by remember { mutableStateOf(false) }
    var showTimeoutDialog by remember { mutableStateOf(false) }
    var showVaultExportDialog by remember { mutableStateOf(false) }
    var pendingVaultExportPassphrase by remember { mutableStateOf<String?>(null) }
    var pendingVaultImportBytes by remember { mutableStateOf<ByteArray?>(null) }

    val vaultExportSuccess = stringResource(R.string.vault_export_success)
    val vaultImportError = stringResource(R.string.vault_import_error)
    val csvExportSuccess = stringResource(R.string.csv_export_success)
    val csvImportError = stringResource(R.string.csv_import_error)

    val createVaultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri: Uri? ->
        val passphrase = pendingVaultExportPassphrase
        pendingVaultExportPassphrase = null
        if (uri != null && !passphrase.isNullOrEmpty()) {
            scope.launch {
                runCatching {
                    val encrypted = onExportEncryptedVault(passphrase)
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(encrypted)
                        } ?: error("Cannot open output stream")
                    }
                }.onSuccess {
                    onShowSnackbar(vaultExportSuccess)
                }.onFailure {
                    onShowSnackbar(vaultImportError)
                }
            }
        }
    }

    val openVaultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: error("Cannot read file")
                    }
                }.onSuccess { bytes ->
                    pendingVaultImportBytes = bytes
                }.onFailure {
                    onShowSnackbar(vaultImportError)
                }
            }
        }
    }

    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val csv = onExportCsv()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(csv.toByteArray(Charsets.UTF_8))
                        } ?: error("Cannot write CSV")
                    }
                }.onSuccess {
                    onShowSnackbar(csvExportSuccess)
                }.onFailure {
                    onShowSnackbar(csvImportError)
                }
            }
        }
    }

    val openCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val text = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                            ?.use { it.readText() } ?: error("Cannot read CSV")
                    }
                    onImportCsv(text)
                }.onSuccess { count ->
                    onShowSnackbar(context.getString(R.string.csv_import_success, count))
                }.onFailure {
                    onShowSnackbar(csvImportError)
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        }

        // 1. APPEARANCE (Mandatory Simple Open Section)
        item {
            SettingsSectionCard(title = stringResource(R.string.settings_section_appearance)) {
                Text(
                    text = stringResource(R.string.settings_theme_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                FlowRow(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val modes = listOf(
                        ThemeMode.SYSTEM to R.string.settings_theme_system,
                        ThemeMode.LIGHT to R.string.settings_theme_light,
                        ThemeMode.DARK to R.string.settings_theme_dark,
                        ThemeMode.AMOLED to R.string.settings_theme_amoled,
                    )
                    modes.forEach { (mode, labelRes) ->
                        FilterChip(
                            selected = prefs.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text(stringResource(labelRes)) },
                            modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}"),
                        )
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_dynamic_color),
                        subtitle = stringResource(R.string.settings_dynamic_color_subtitle),
                        checked = prefs.dynamicColor,
                        onCheckedChange = onDynamicColorChange,
                    )
                }
            }
        }

        // 2. LANGUAGE (Mandatory Simple Open Section)
        item {
            SettingsSectionCard(title = stringResource(R.string.settings_section_language)) {
                FlowRow(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val languages = listOf(
                        AppLanguage.SYSTEM to R.string.settings_language_system,
                        AppLanguage.ENGLISH to R.string.settings_language_english,
                        AppLanguage.SPANISH to R.string.settings_language_spanish,
                    )
                    languages.forEach { (lang, labelRes) ->
                        FilterChip(
                            selected = prefs.language == lang,
                            onClick = { onLanguageChange(lang) },
                            label = { Text(stringResource(labelRes)) },
                            modifier = Modifier.testTag("language_${lang.name.lowercase()}"),
                        )
                    }
                }
            }
        }

        // 3. APP-SPECIFIC SETTINGS (Simple Finance)
        item {
            SettingsSectionCard(title = stringResource(R.string.settings_section_finance)) {
                SettingsActionRow(
                    icon = Icons.Rounded.Payments,
                    title = stringResource(R.string.settings_currency_label),
                    subtitle = prefs.currencyCode,
                    onClick = { showCurrencyDialog = true },
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsActionRow(
                    icon = Icons.Rounded.CurrencyExchange,
                    title = stringResource(R.string.settings_exchange_rates_label),
                    subtitle = stringResource(R.string.settings_exchange_rates_subtitle),
                    onClick = { showRatesDialog = true },
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsActionRow(
                    icon = Icons.Rounded.Category,
                    title = stringResource(R.string.settings_categories_label),
                    subtitle = stringResource(R.string.settings_categories_subtitle),
                    onClick = onOpenCategories,
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsActionRow(
                    icon = Icons.Rounded.Repeat,
                    title = stringResource(R.string.settings_recurring_label),
                    subtitle = stringResource(R.string.settings_recurring_subtitle),
                    onClick = onOpenRecurring,
                )
            }
        }

        // Security & Independent App Lock
        item {
            SettingsSectionCard(title = stringResource(R.string.settings_security_label)) {
                SettingsActionRow(
                    icon = Icons.Rounded.Lock,
                    title = stringResource(R.string.settings_security_label),
                    subtitle = stringResource(
                        if (prefs.appLockEnabled) R.string.settings_security_enabled else R.string.settings_security_disabled,
                    ),
                    onClick = {
                        if (prefs.appLockEnabled) {
                            showLockDisableDialog = true
                        } else {
                            showLockSetupDialog = true
                        }
                    },
                    testTag = "toggle_app_lock_row",
                )
                if (prefs.appLockEnabled) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Fingerprint,
                        title = stringResource(R.string.settings_biometric_label),
                        subtitle = stringResource(R.string.settings_biometric_subtitle),
                        checked = prefs.biometricEnabled,
                        onCheckedChange = onBiometricChange,
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsActionRow(
                        icon = Icons.Rounded.Timer,
                        title = stringResource(R.string.settings_lock_timeout_label),
                        subtitle = timeoutOptionLabel(prefs.lockTimeout),
                        onClick = { showTimeoutDialog = true },
                        testTag = "lock_timeout_row",
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsSwitchRow(
                    icon = Icons.Rounded.VisibilityOff,
                    title = stringResource(R.string.settings_hide_recents_label),
                    subtitle = stringResource(R.string.settings_hide_recents_subtitle),
                    checked = prefs.hideInRecents,
                    onCheckedChange = onHideInRecentsChange,
                )
            }
        }

        // Encrypted Vault (.sfvault) & CSV via SAF
        item {
            SettingsSectionCard(title = stringResource(R.string.settings_vault_section)) {
                SettingsActionRow(
                    icon = Icons.Rounded.EnhancedEncryption,
                    title = stringResource(R.string.settings_vault_export),
                    subtitle = stringResource(R.string.settings_vault_export_subtitle),
                    onClick = { showVaultExportDialog = true },
                    testTag = "export_vault_row",
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsActionRow(
                    icon = Icons.Rounded.Upload,
                    title = stringResource(R.string.settings_vault_import),
                    subtitle = stringResource(R.string.settings_vault_import_subtitle),
                    onClick = { openVaultLauncher.launch(arrayOf("*/*")) },
                    testTag = "import_vault_row",
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsActionRow(
                    icon = Icons.Rounded.Download,
                    title = stringResource(R.string.settings_csv_export),
                    subtitle = null,
                    onClick = {
                        createCsvLauncher.launch("simple_finance_${LocalDate.now()}.csv")
                    },
                    testTag = "export_csv_row",
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsActionRow(
                    icon = Icons.Rounded.TableChart,
                    title = stringResource(R.string.settings_csv_import),
                    subtitle = null,
                    onClick = {
                        openCsvLauncher.launch(arrayOf("text/*", "application/csv", "*/*"))
                    },
                    testTag = "import_csv_row",
                )
            }
        }

        // 4. ABOUT (Mandatory Simple Open Section)
        item {
            val githubUrl = stringResource(R.string.settings_about_github_url)
            SettingsSectionCard(title = stringResource(R.string.settings_section_about)) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = stringResource(R.string.settings_about_license),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.settings_about_foss_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsActionRow(
                    icon = Icons.Rounded.Code,
                    title = stringResource(R.string.settings_about_github),
                    subtitle = githubUrl,
                    trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(githubUrl)))
                        }
                    },
                )
            }
        }
    }

    // Dialogs
    if (showCurrencyDialog) {
        AlertDialog(
            onDismissRequest = { showCurrencyDialog = false },
            title = { Text(stringResource(R.string.settings_currency_label)) },
            text = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MoneyFormatter.commonCurrencies.forEach { code ->
                        FilterChip(
                            selected = prefs.currencyCode == code,
                            onClick = {
                                onCurrencyChange(code)
                                showCurrencyDialog = false
                            },
                            label = { Text(code) },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCurrencyDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }

    if (showRatesDialog) {
        ExchangeRatesDialog(
            mainCurrency = prefs.currencyCode,
            rates = uiState.exchangeRates,
            onSaveRate = onSaveExchangeRate,
            onDeleteRate = onDeleteExchangeRate,
            onDismiss = { showRatesDialog = false },
        )
    }

    if (showLockSetupDialog) {
        SetupAppLockDialog(
            onConfirm = { passcode ->
                onEnableAppLock(passcode)
                showLockSetupDialog = false
            },
            onDismiss = { showLockSetupDialog = false },
        )
    }

    if (showLockDisableDialog) {
        VerifyDisableLockDialog(
            onVerifyAndDisable = { passcode ->
                val ok = onVerifyAndDisableAppLock(passcode)
                if (ok) {
                    showLockDisableDialog = false
                }
                ok
            },
            onDismiss = { showLockDisableDialog = false },
        )
    }

    if (showTimeoutDialog) {
        AlertDialog(
            onDismissRequest = { showTimeoutDialog = false },
            title = { Text(stringResource(R.string.settings_lock_timeout_label)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LockTimeoutOption.entries.forEach { option ->
                        FilterChip(
                            selected = prefs.lockTimeout == option,
                            onClick = {
                                onLockTimeoutChange(option)
                                showTimeoutDialog = false
                            },
                            label = { Text(timeoutOptionLabel(option)) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTimeoutDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }

    if (showVaultExportDialog) {
        VaultPassphraseDialog(
            isExport = true,
            onConfirm = { passphrase ->
                showVaultExportDialog = false
                pendingVaultExportPassphrase = passphrase
                createVaultLauncher.launch("simple_finance_${LocalDate.now()}.sfvault")
            },
            onDismiss = { showVaultExportDialog = false },
        )
    }

    pendingVaultImportBytes?.let { bytes ->
        VaultPassphraseDialog(
            isExport = false,
            onConfirm = { passphrase ->
                pendingVaultImportBytes = null
                scope.launch {
                    runCatching {
                        onRestoreEncryptedVault(bytes, passphrase)
                    }.onSuccess { summary ->
                        onShowSnackbar(
                            context.getString(
                                R.string.vault_import_success,
                                summary.accountsCount,
                                summary.transactionsCount,
                            ),
                        )
                    }.onFailure {
                        onShowSnackbar(vaultImportError)
                    }
                }
            },
            onDismiss = { pendingVaultImportBytes = null },
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp),
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    trailingIcon: ImageVector? = null,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun timeoutOptionLabel(option: LockTimeoutOption): String = when (option) {
    LockTimeoutOption.IMMEDIATE -> stringResource(R.string.settings_timeout_immediate)
    LockTimeoutOption.THIRTY_SECONDS -> stringResource(R.string.settings_timeout_30s)
    LockTimeoutOption.ONE_MINUTE -> stringResource(R.string.settings_timeout_1m)
    LockTimeoutOption.FIVE_MINUTES -> stringResource(R.string.settings_timeout_5m)
    LockTimeoutOption.FIFTEEN_MINUTES -> stringResource(R.string.settings_timeout_15m)
}

@Composable
private fun SetupAppLockDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var passcode by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val errShort = stringResource(R.string.lock_error_too_short)
    val errMismatch = stringResource(R.string.lock_error_mismatch)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.lock_setup_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.lock_setup_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = passcode,
                    onValueChange = {
                        passcode = it
                        error = null
                    },
                    label = { Text(stringResource(R.string.lock_field_passcode)) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = {
                        confirm = it
                        error = null
                    },
                    label = { Text(stringResource(R.string.lock_field_confirm)) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        passcode.length < 4 -> error = errShort
                        passcode != confirm -> error = errMismatch
                        else -> onConfirm(passcode)
                    }
                },
            ) {
                Text(stringResource(R.string.action_enable))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun VerifyDisableLockDialog(
    onVerifyAndDisable: suspend (String) -> Boolean,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var passcode by remember { mutableStateOf("") }
    var wrongError by remember { mutableStateOf(false) }
    var isVerifying by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isVerifying) onDismiss() },
        title = { Text(stringResource(R.string.lock_disable_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.lock_disable_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = passcode,
                    onValueChange = {
                        passcode = it
                        wrongError = false
                    },
                    label = { Text(stringResource(R.string.lock_field_passcode)) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    enabled = !isVerifying,
                    isError = wrongError,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (wrongError) {
                    Text(
                        text = stringResource(R.string.lock_error_wrong),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isVerifying && passcode.isNotEmpty(),
                onClick = {
                    val attempt = passcode
                    isVerifying = true
                    scope.launch {
                        val disabled = onVerifyAndDisable(attempt)
                        isVerifying = false
                        if (!disabled) {
                            wrongError = true
                        }
                    }
                },
            ) {
                Text(stringResource(R.string.action_disable))
            }
        },
        dismissButton = {
            TextButton(enabled = !isVerifying, onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun VaultPassphraseDialog(
    isExport: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var passphrase by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val errShort = stringResource(R.string.vault_error_short_passphrase)
    val errMismatch = stringResource(R.string.lock_error_mismatch)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (isExport) R.string.vault_export_dialog_title else R.string.vault_import_dialog_title,
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(
                        if (isExport) R.string.vault_export_dialog_hint else R.string.vault_import_dialog_hint,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = {
                        passphrase = it
                        error = null
                    },
                    label = { Text(stringResource(R.string.vault_field_passphrase)) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isExport) {
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = {
                            confirm = it
                            error = null
                        },
                        label = { Text(stringResource(R.string.vault_field_confirm_passphrase)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        passphrase.length < 6 -> error = errShort
                        isExport && passphrase != confirm -> error = errMismatch
                        else -> onConfirm(passphrase)
                    }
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
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExchangeRatesDialog(
    mainCurrency: String,
    rates: List<ExchangeRateEntity>,
    onSaveRate: (String, Long) -> Unit,
    onDeleteRate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val foreignOptions = remember(mainCurrency) {
        MoneyFormatter.commonCurrencies.filter { !it.equals(mainCurrency, ignoreCase = true) }
    }
    var selectedCode by remember { mutableStateOf(foreignOptions.firstOrNull() ?: "USD") }
    var rateText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rates_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.rates_add_hint, mainCurrency),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    foreignOptions.take(6).forEach { code ->
                        FilterChip(
                            selected = selectedCode == code,
                            onClick = { selectedCode = code },
                            label = { Text(code) },
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text("1 $selectedCode = $mainCurrency") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val micros = MoneyFormatter.parseRateToMicros(rateText) ?: return@Button
                            onSaveRate(selectedCode, micros)
                            rateText = ""
                        },
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
                HorizontalDivider()
                if (rates.isEmpty()) {
                    Text(
                        text = stringResource(R.string.rates_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    rates.forEach { r ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "1 ${r.currencyCode} = ${MoneyFormatter.formatRateMicros(r.rateToMainMicros)} $mainCurrency",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            IconButton(onClick = { onDeleteRate(r.currencyCode) }) {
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
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

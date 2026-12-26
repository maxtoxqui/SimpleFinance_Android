package com.simpleopen.finance.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.simpleopen.finance.simpleopen.i18n.AppLanguage
import com.simpleopen.finance.simpleopen.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.Currency
import java.util.Locale

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "simple_finance_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

enum class LockTimeoutOption(val seconds: Int) {
    IMMEDIATE(0),
    THIRTY_SECONDS(30),
    ONE_MINUTE(60),
    FIVE_MINUTES(300),
    FIFTEEN_MINUTES(900),
    ;

    companion object {
        fun fromSeconds(value: Int): LockTimeoutOption =
            entries.firstOrNull { it.seconds == value } ?: IMMEDIATE
    }
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val currencyCode: String = defaultCurrencyCode(),
    val appLockEnabled: Boolean = false,
    val appLockHash: String = "",
    val biometricEnabled: Boolean = false,
    val lockTimeout: LockTimeoutOption = LockTimeoutOption.IMMEDIATE,
    val hideInRecents: Boolean = false,
    val lastBackupEpochMillis: Long = 0L,
) {
    companion object {
        fun defaultCurrencyCode(): String = try {
            Currency.getInstance(Locale.getDefault()).currencyCode
        } catch (_: Exception) {
            "USD"
        }
    }
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val LANGUAGE_TAG = stringPreferencesKey("language_tag")
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_HASH = stringPreferencesKey("app_lock_hash")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val LOCK_TIMEOUT_SECONDS = intPreferencesKey("lock_timeout_seconds")
        val HIDE_IN_RECENTS = booleanPreferencesKey("hide_in_recents")
        val LAST_BACKUP_EPOCH = longPreferencesKey("last_backup_epoch")
    }

    val preferencesFlow: Flow<UserPreferences> = context.userPreferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UserPreferences(
                themeMode = prefs[Keys.THEME_MODE]?.let { raw ->
                    ThemeMode.entries.firstOrNull { it.name == raw }
                } ?: ThemeMode.SYSTEM,
                dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
                language = AppLanguage.fromLanguageTag(prefs[Keys.LANGUAGE_TAG]),
                currencyCode = prefs[Keys.CURRENCY_CODE] ?: UserPreferences.defaultCurrencyCode(),
                appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
                appLockHash = prefs[Keys.APP_LOCK_HASH] ?: "",
                biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
                lockTimeout = LockTimeoutOption.fromSeconds(
                    prefs[Keys.LOCK_TIMEOUT_SECONDS] ?: LockTimeoutOption.IMMEDIATE.seconds,
                ),
                hideInRecents = prefs[Keys.HIDE_IN_RECENTS] ?: false,
                lastBackupEpochMillis = prefs[Keys.LAST_BACKUP_EPOCH] ?: 0L,
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.userPreferencesDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.userPreferencesDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.userPreferencesDataStore.edit { it[Keys.LANGUAGE_TAG] = language.languageTag }
    }

    suspend fun setCurrencyCode(code: String) {
        context.userPreferencesDataStore.edit { it[Keys.CURRENCY_CODE] = code.uppercase(Locale.ROOT) }
    }

    suspend fun setAppLock(enabled: Boolean, passcodeHash: String) {
        context.userPreferencesDataStore.edit {
            it[Keys.APP_LOCK_ENABLED] = enabled
            it[Keys.APP_LOCK_HASH] = passcodeHash
            if (!enabled) {
                it[Keys.BIOMETRIC_ENABLED] = false
            }
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.userPreferencesDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setLockTimeout(option: LockTimeoutOption) {
        context.userPreferencesDataStore.edit { it[Keys.LOCK_TIMEOUT_SECONDS] = option.seconds }
    }

    suspend fun setHideInRecents(enabled: Boolean) {
        context.userPreferencesDataStore.edit { it[Keys.HIDE_IN_RECENTS] = enabled }
    }

    suspend fun setLastBackupEpochMillis(epochMillis: Long) {
        context.userPreferencesDataStore.edit { it[Keys.LAST_BACKUP_EPOCH] = epochMillis }
    }
}

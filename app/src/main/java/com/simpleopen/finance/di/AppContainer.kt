package com.simpleopen.finance.di

import android.content.Context
import android.os.SystemClock
import com.simpleopen.finance.data.local.SimpleFinanceDatabase
import com.simpleopen.finance.data.preferences.UserPreferencesRepository
import com.simpleopen.finance.data.repository.FinanceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks app lock state across foreground/background lifecycle transitions
 * using monotonic elapsedRealtime so system clock changes cannot bypass re-lock.
 */
class AppLockSessionManager {
    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private var lastBackgroundElapsedMs: Long = 0L
    private var hasUnlockedOnce: Boolean = false

    fun onAppLaunched(appLockEnabled: Boolean) {
        if (appLockEnabled && !hasUnlockedOnce) {
            _isLocked.value = true
        }
    }

    fun onAppBackgrounded(appLockEnabled: Boolean) {
        if (appLockEnabled) {
            lastBackgroundElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    fun onAppForegrounded(appLockEnabled: Boolean, timeoutSeconds: Int) {
        if (!appLockEnabled) {
            _isLocked.value = false
            return
        }
        if (!hasUnlockedOnce) {
            _isLocked.value = true
            return
        }
        if (lastBackgroundElapsedMs > 0L) {
            val elapsedMs = SystemClock.elapsedRealtime() - lastBackgroundElapsedMs
            val thresholdMs = timeoutSeconds * 1000L
            if (elapsedMs >= thresholdMs) {
                _isLocked.value = true
            }
            lastBackgroundElapsedMs = 0L
        }
    }

    fun markUnlocked() {
        hasUnlockedOnce = true
        lastBackgroundElapsedMs = 0L
        _isLocked.value = false
    }

    fun lockNow() {
        _isLocked.value = true
    }

    fun disableLock() {
        _isLocked.value = false
        hasUnlockedOnce = false
        lastBackgroundElapsedMs = 0L
    }
}

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: SimpleFinanceDatabase = SimpleFinanceDatabase.build(appContext)
    val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(appContext)
    val financeRepository: FinanceRepository = FinanceRepository(appContext, database)
    val lockSessionManager: AppLockSessionManager = AppLockSessionManager()
}

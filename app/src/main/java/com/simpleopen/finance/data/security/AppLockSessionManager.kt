package com.simpleopen.finance.data.security

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks app lock state across foreground/background lifecycle transitions
 * using a monotonic clock so wall-clock edits cannot bypass re-lock.
 */
class AppLockSessionManager(
    private val elapsedRealtimeMs: () -> Long = SystemClock::elapsedRealtime,
) {
    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _hasUnlockedInSession = MutableStateFlow(false)
    val hasUnlockedInSession: StateFlow<Boolean> = _hasUnlockedInSession.asStateFlow()

    private var lastBackgroundElapsedMs: Long = 0L

    @Synchronized
    fun onAppLaunched(appLockEnabled: Boolean) {
        if (appLockEnabled && !_hasUnlockedInSession.value) {
            _isLocked.value = true
        }
    }

    @Synchronized
    fun onAppBackgrounded(appLockEnabled: Boolean) {
        if (appLockEnabled) {
            lastBackgroundElapsedMs = elapsedRealtimeMs()
        }
    }

    @Synchronized
    fun onAppForegrounded(appLockEnabled: Boolean, timeoutSeconds: Int) {
        if (!appLockEnabled) {
            _isLocked.value = false
            return
        }
        if (!_hasUnlockedInSession.value) {
            _isLocked.value = true
            return
        }
        if (lastBackgroundElapsedMs > 0L) {
            val elapsedMs = (elapsedRealtimeMs() - lastBackgroundElapsedMs).coerceAtLeast(0L)
            val thresholdMs = timeoutSeconds.coerceAtLeast(0) * 1000L
            if (elapsedMs >= thresholdMs) {
                _isLocked.value = true
            }
            lastBackgroundElapsedMs = 0L
        }
    }

    @Synchronized
    fun markUnlocked() {
        _hasUnlockedInSession.value = true
        lastBackgroundElapsedMs = 0L
        _isLocked.value = false
    }

    @Synchronized
    fun lockNow() {
        _isLocked.value = true
    }

    @Synchronized
    fun disableLock() {
        _isLocked.value = false
        _hasUnlockedInSession.value = false
        lastBackgroundElapsedMs = 0L
    }
}

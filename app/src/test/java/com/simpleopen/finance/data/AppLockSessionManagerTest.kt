package com.simpleopen.finance.data

import com.simpleopen.finance.data.security.AppLockSessionManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockSessionManagerTest {

    @Test
    fun `cold launch locks when enabled and tracks session unlock`() {
        var nowMs = 1_000L
        val manager = AppLockSessionManager(elapsedRealtimeMs = { nowMs })

        manager.onAppLaunched(appLockEnabled = true)
        assertTrue(manager.isLocked.value)
        assertFalse(manager.hasUnlockedInSession.value)

        manager.markUnlocked()
        assertFalse(manager.isLocked.value)
        assertTrue(manager.hasUnlockedInSession.value)
    }

    @Test
    fun `re-lock timeout respects monotonic elapsed time`() {
        var nowMs = 10_000L
        val manager = AppLockSessionManager(elapsedRealtimeMs = { nowMs })
        manager.onAppLaunched(appLockEnabled = true)
        manager.markUnlocked()

        // Backgrounded for 20s with 30s timeout -> stays unlocked
        manager.onAppBackgrounded(appLockEnabled = true)
        nowMs += 20_000L
        manager.onAppForegrounded(appLockEnabled = true, timeoutSeconds = 30)
        assertFalse(manager.isLocked.value)

        // Backgrounded for 30s with 30s timeout -> locks
        manager.onAppBackgrounded(appLockEnabled = true)
        nowMs += 30_000L
        manager.onAppForegrounded(appLockEnabled = true, timeoutSeconds = 30)
        assertTrue(manager.isLocked.value)
    }

    @Test
    fun `immediate timeout locks immediately on foreground and disableLock resets state`() {
        var nowMs = 5_000L
        val manager = AppLockSessionManager(elapsedRealtimeMs = { nowMs })
        manager.onAppLaunched(appLockEnabled = true)
        manager.markUnlocked()

        manager.onAppBackgrounded(appLockEnabled = true)
        manager.onAppForegrounded(appLockEnabled = true, timeoutSeconds = 0)
        assertTrue(manager.isLocked.value)

        manager.disableLock()
        assertFalse(manager.isLocked.value)
        assertFalse(manager.hasUnlockedInSession.value)
    }
}

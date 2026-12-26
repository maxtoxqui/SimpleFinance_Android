package com.simpleopen.finance

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.simpleopen.finance.data.preferences.UserPreferences
import com.simpleopen.finance.di.AppContainer
import com.simpleopen.finance.simpleopen.i18n.LocaleManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SimpleFinanceApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var latestPrefs: UserPreferences = UserPreferences()

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        appScope.launch {
            val initial = container.preferencesRepository.preferencesFlow.first()
            latestPrefs = initial
            LocaleManager.applyLanguage(initial.language)
            container.lockSessionManager.onAppLaunched(initial.appLockEnabled)

            // Keep latestPrefs up to date concurrently before running DB startup work.
            launch {
                container.preferencesRepository.preferencesFlow.collect { prefs ->
                    latestPrefs = prefs
                }
            }

            container.financeRepository.ensureInitialDataSeeded()
            container.financeRepository.processAutoRecurringRules()
        }

        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStop(owner: LifecycleOwner) {
                    container.lockSessionManager.onAppBackgrounded(latestPrefs.appLockEnabled)
                }

                override fun onStart(owner: LifecycleOwner) {
                    container.lockSessionManager.onAppForegrounded(
                        appLockEnabled = latestPrefs.appLockEnabled,
                        timeoutSeconds = latestPrefs.lockTimeout.seconds,
                    )
                    appScope.launch {
                        container.financeRepository.processAutoRecurringRules()
                    }
                }
            },
        )
    }
}

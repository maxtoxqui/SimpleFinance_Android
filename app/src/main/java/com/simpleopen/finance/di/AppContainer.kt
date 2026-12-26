package com.simpleopen.finance.di

import android.content.Context
import com.simpleopen.finance.data.local.SimpleFinanceDatabase
import com.simpleopen.finance.data.preferences.UserPreferencesRepository
import com.simpleopen.finance.data.repository.FinanceRepository
import com.simpleopen.finance.data.security.AppLockSessionManager

/** Application-scoped dependency container (manual DI, zero reflection or codegen overhead). */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: SimpleFinanceDatabase = SimpleFinanceDatabase.build(appContext)
    val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(appContext)
    val financeRepository: FinanceRepository = FinanceRepository(appContext, database)
    val lockSessionManager: AppLockSessionManager = AppLockSessionManager()
}

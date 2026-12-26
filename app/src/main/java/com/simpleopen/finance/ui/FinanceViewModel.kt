package com.simpleopen.finance.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.simpleopen.finance.data.local.AccountEntity
import com.simpleopen.finance.data.local.BudgetEntity
import com.simpleopen.finance.data.local.CategoryEntity
import com.simpleopen.finance.data.local.ExchangeRateEntity
import com.simpleopen.finance.data.local.RecurringRuleEntity
import com.simpleopen.finance.data.local.SavingsGoalEntity
import com.simpleopen.finance.data.local.TransactionEntity
import com.simpleopen.finance.data.preferences.LockTimeoutOption
import com.simpleopen.finance.data.preferences.UserPreferences
import com.simpleopen.finance.data.preferences.UserPreferencesRepository
import com.simpleopen.finance.data.repository.FinanceRepository
import com.simpleopen.finance.data.repository.VaultRestoreSummary
import com.simpleopen.finance.data.security.AppLockSessionManager
import com.simpleopen.finance.data.security.PasscodeHasher
import com.simpleopen.finance.domain.FinanceAnalytics
import com.simpleopen.finance.domain.model.AccountWithBalance
import com.simpleopen.finance.domain.model.BudgetStatus
import com.simpleopen.finance.domain.model.CategorySpending
import com.simpleopen.finance.domain.model.LedgerSpace
import com.simpleopen.finance.domain.model.SavingsGoalProgress
import com.simpleopen.finance.domain.model.SpaceFilter
import com.simpleopen.finance.domain.model.TransactionDetail
import com.simpleopen.finance.domain.model.TransactionType
import com.simpleopen.finance.simpleopen.i18n.AppLanguage
import com.simpleopen.finance.simpleopen.i18n.LocaleManager
import com.simpleopen.finance.simpleopen.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

data class FinanceUiState(
    val isPreferencesLoaded: Boolean = false,
    val preferences: UserPreferences = UserPreferences(),
    val spaceFilter: SpaceFilter = SpaceFilter.ALL,
    val selectedMonth: YearMonth = YearMonth.now(),
    val searchQuery: String = "",
    val typeFilter: TransactionType? = null,
    val accounts: List<AccountWithBalance> = emptyList(),
    val filteredAccounts: List<AccountWithBalance> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val allTransactions: List<TransactionDetail> = emptyList(),
    val monthTransactions: List<TransactionDetail> = emptyList(),
    val filteredMonthTransactions: List<TransactionDetail> = emptyList(),
    val totalBalanceMinor: Long = 0L,
    val personalBalanceMinor: Long = 0L,
    val professionalBalanceMinor: Long = 0L,
    val monthlyIncomeMinor: Long = 0L,
    val monthlyExpenseMinor: Long = 0L,
    val categorySpendings: List<CategorySpending> = emptyList(),
    val budgets: List<BudgetStatus> = emptyList(),
    val rawBudgets: List<BudgetEntity> = emptyList(),
    val savingsGoals: List<SavingsGoalProgress> = emptyList(),
    val filteredSavingsGoals: List<SavingsGoalProgress> = emptyList(),
    val recurringRules: List<RecurringRuleEntity> = emptyList(),
    val dueManualRecurringRules: List<RecurringRuleEntity> = emptyList(),
    val exchangeRates: List<ExchangeRateEntity> = emptyList(),
)

private data class CoreDataBundle(
    val preferences: UserPreferences,
    val accounts: List<AccountWithBalance>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionDetail>,
    val budgets: List<BudgetEntity>,
)

private data class SecondaryDataBundle(
    val goals: List<SavingsGoalProgress>,
    val recurringRules: List<RecurringRuleEntity>,
    val exchangeRates: List<ExchangeRateEntity>,
)

private data class FilterBundle(
    val spaceFilter: SpaceFilter,
    val selectedMonth: YearMonth,
    val searchQuery: String,
    val typeFilter: TransactionType?,
)

class FinanceViewModel(
    private val repository: FinanceRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val lockSessionManager: AppLockSessionManager,
) : ViewModel() {

    private val _spaceFilter = MutableStateFlow(SpaceFilter.ALL)
    private val _selectedMonth = MutableStateFlow(YearMonth.now())
    private val _searchQuery = MutableStateFlow("")
    private val _typeFilter = MutableStateFlow<TransactionType?>(null)

    private val _lastDeletedTransaction = MutableStateFlow<TransactionEntity?>(null)
    val isLocked: StateFlow<Boolean> = lockSessionManager.isLocked
    val hasUnlockedInSession: StateFlow<Boolean> = lockSessionManager.hasUnlockedInSession

    private val coreDataFlow = combine(
        preferencesRepository.preferencesFlow,
        repository.accountsWithBalanceFlow,
        repository.categoriesFlow,
        repository.transactionDetailsFlow,
        repository.budgetsFlow,
    ) { prefs, accounts, categories, transactions, budgets ->
        CoreDataBundle(prefs, accounts, categories, transactions, budgets)
    }

    private val secondaryDataFlow = combine(
        repository.savingsGoalsFlow,
        repository.recurringRulesFlow,
        repository.exchangeRatesFlow,
    ) { goals, recurring, rates ->
        SecondaryDataBundle(goals, recurring, rates)
    }

    private val filterFlow = combine(
        _spaceFilter,
        _selectedMonth,
        _searchQuery,
        _typeFilter,
    ) { space, month, query, type ->
        FilterBundle(space, month, query, type)
    }

    val uiState: StateFlow<FinanceUiState> = combine(
        coreDataFlow,
        secondaryDataFlow,
        filterFlow,
    ) { core, secondary, filter ->
        val activeAccounts = core.accounts.filterNot { it.isArchived }
        val filteredAccounts = activeAccounts.filter { filter.spaceFilter.matches(it.space) }

        val monthTxs = FinanceAnalytics.transactionsForMonth(
            transactions = core.transactions,
            spaceFilter = filter.spaceFilter,
            month = filter.selectedMonth,
        )
        val filteredMonthTxs = FinanceAnalytics.filterTransactions(
            monthTransactions = monthTxs,
            searchQuery = filter.searchQuery,
            typeFilter = filter.typeFilter,
        )

        val monthlyIncome = monthTxs
            .filter { it.type == TransactionType.INCOME }
            .sumOf { it.amountMinor }
        val monthlyExpense = monthTxs
            .filter { it.type == TransactionType.EXPENSE }
            .sumOf { it.amountMinor }

        val categorySpendings = FinanceAnalytics.computeCategorySpendings(
            monthTransactions = monthTxs,
            monthlyExpenseMinor = monthlyExpense,
        )
        val budgetStatuses = FinanceAnalytics.computeBudgetStatuses(
            budgets = core.budgets,
            categories = core.categories,
            monthTransactions = monthTxs,
            yearMonthKey = filter.selectedMonth.toString(),
            spaceFilter = filter.spaceFilter,
        )

        val todayEpochDay = LocalDate.now().toEpochDay()
        val dueManualRules = secondary.recurringRules.filter {
            it.isActive && !it.autoPost && it.nextDueEpochDay <= todayEpochDay
        }

        FinanceUiState(
            isPreferencesLoaded = true,
            preferences = core.preferences,
            spaceFilter = filter.spaceFilter,
            selectedMonth = filter.selectedMonth,
            searchQuery = filter.searchQuery,
            typeFilter = filter.typeFilter,
            accounts = activeAccounts,
            filteredAccounts = filteredAccounts,
            categories = core.categories,
            allTransactions = core.transactions,
            monthTransactions = monthTxs,
            filteredMonthTransactions = filteredMonthTxs,
            totalBalanceMinor = filteredAccounts.sumOf { it.currentBalanceMinor },
            personalBalanceMinor = FinanceAnalytics.balanceForSpace(activeAccounts, LedgerSpace.PERSONAL),
            professionalBalanceMinor = FinanceAnalytics.balanceForSpace(activeAccounts, LedgerSpace.PROFESSIONAL),
            monthlyIncomeMinor = monthlyIncome,
            monthlyExpenseMinor = monthlyExpense,
            categorySpendings = categorySpendings,
            budgets = budgetStatuses,
            rawBudgets = core.budgets,
            savingsGoals = secondary.goals,
            filteredSavingsGoals = secondary.goals.filter { filter.spaceFilter.matches(it.space) },
            recurringRules = secondary.recurringRules,
            dueManualRecurringRules = dueManualRules,
            exchangeRates = secondary.exchangeRates,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = FinanceUiState(),
    )

    // --- Filters & Navigation State ---
    fun setSpaceFilter(filter: SpaceFilter) {
        _spaceFilter.value = filter
    }

    fun previousMonth() {
        _selectedMonth.value = _selectedMonth.value.minusMonths(1)
    }

    fun nextMonth() {
        _selectedMonth.value = _selectedMonth.value.plusMonths(1)
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setTypeFilter(type: TransactionType?) {
        _typeFilter.value = type
    }

    // --- Transactions ---
    fun saveTransaction(
        transaction: TransactionEntity,
        saveExchangeRate: Boolean = false,
    ) {
        viewModelScope.launch {
            repository.saveTransaction(transaction)
            if (saveExchangeRate &&
                !transaction.originalCurrencyCode.isNullOrBlank() &&
                transaction.exchangeRateMicros != null &&
                transaction.exchangeRateMicros > 0L
            ) {
                repository.saveExchangeRate(
                    transaction.originalCurrencyCode,
                    transaction.exchangeRateMicros,
                )
            }
        }
    }

    fun deleteTransaction(detail: TransactionDetail) {
        viewModelScope.launch {
            _lastDeletedTransaction.value = TransactionEntity(
                id = 0L,
                space = detail.space,
                type = detail.type,
                amountMinor = detail.amountMinor,
                originalCurrencyCode = detail.originalCurrencyCode,
                originalAmountMinor = detail.originalAmountMinor,
                exchangeRateMicros = detail.exchangeRateMicros,
                accountId = detail.accountId,
                destinationAccountId = detail.destinationAccountId,
                categoryId = detail.categoryId,
                savingsGoalId = detail.savingsGoalId,
                title = detail.title,
                note = detail.note,
                timestampEpochMillis = detail.timestampEpochMillis,
                recurringRuleId = detail.recurringRuleId,
            )
            repository.deleteTransaction(detail.id)
        }
    }

    fun undoDeleteTransaction() {
        val last = _lastDeletedTransaction.value ?: return
        _lastDeletedTransaction.value = null
        viewModelScope.launch {
            repository.saveTransaction(last)
        }
    }

    // --- Accounts ---
    fun saveAccount(account: AccountEntity) {
        viewModelScope.launch { repository.saveAccount(account) }
    }

    fun deleteAccount(account: AccountWithBalance) {
        viewModelScope.launch {
            repository.deleteAccountById(account.id)
        }
    }

    // --- Categories ---
    fun saveCategory(category: CategoryEntity) {
        viewModelScope.launch { repository.saveCategory(category) }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch { repository.deleteCategory(category) }
    }

    // --- Budgets ---
    fun upsertBudget(budget: BudgetEntity) {
        viewModelScope.launch { repository.upsertBudget(budget) }
    }

    fun deleteBudget(budgetStatus: BudgetStatus) {
        viewModelScope.launch {
            repository.deleteBudgetById(budgetStatus.budgetId)
        }
    }

    // --- Savings Goals ---
    fun saveGoal(goal: SavingsGoalEntity) {
        viewModelScope.launch { repository.saveGoal(goal) }
    }

    fun deleteGoal(goal: SavingsGoalProgress) {
        viewModelScope.launch {
            repository.deleteGoalById(goal.id)
        }
    }

    fun contributeToGoal(
        goalId: Long,
        amountMinor: Long,
        deductFromAccountId: Long?,
        title: String,
    ) {
        viewModelScope.launch {
            repository.contributeToGoal(goalId, amountMinor, deductFromAccountId, title)
        }
    }

    // --- Recurring Rules ---
    fun saveRecurringRule(rule: RecurringRuleEntity) {
        viewModelScope.launch {
            repository.saveRecurringRule(rule)
            if (rule.autoPost) {
                repository.processAutoRecurringRules()
            }
        }
    }

    fun deleteRecurringRule(rule: RecurringRuleEntity) {
        viewModelScope.launch { repository.deleteRecurringRule(rule) }
    }

    fun postRecurringRuleNow(rule: RecurringRuleEntity) {
        viewModelScope.launch { repository.postRecurringRuleNow(rule) }
    }

    fun skipRecurringRule(rule: RecurringRuleEntity) {
        viewModelScope.launch { repository.skipRecurringRuleOccurrence(rule) }
    }

    // --- Exchange Rates ---
    fun saveExchangeRate(currencyCode: String, rateMicros: Long) {
        viewModelScope.launch { repository.saveExchangeRate(currencyCode, rateMicros) }
    }

    fun deleteExchangeRate(currencyCode: String) {
        viewModelScope.launch { repository.deleteExchangeRate(currencyCode) }
    }

    // --- Preferences & Simple Open Settings ---
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDynamicColor(enabled) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferencesRepository.setLanguage(language)
            LocaleManager.applyLanguage(language)
        }
    }

    fun setCurrencyCode(code: String) {
        viewModelScope.launch { preferencesRepository.setCurrencyCode(code) }
    }

    // --- App Lock & Privacy ---
    fun enableAppLock(passcode: String) {
        viewModelScope.launch {
            val hash = withContext(Dispatchers.Default) {
                val chars = passcode.toCharArray()
                try {
                    PasscodeHasher.hashPasscode(chars)
                } finally {
                    chars.fill('\u0000')
                }
            }
            preferencesRepository.setAppLock(enabled = true, passcodeHash = hash)
            lockSessionManager.markUnlocked()
        }
    }

    suspend fun verifyAndDisableAppLock(passcode: String): Boolean {
        val verified = verifyPasscodeOffMain(passcode)
        if (verified) {
            preferencesRepository.setAppLock(enabled = false, passcodeHash = "")
            lockSessionManager.disableLock()
        }
        return verified
    }

    suspend fun verifyAndUnlock(passcode: String): Boolean {
        val verified = verifyPasscodeOffMain(passcode)
        if (verified) {
            lockSessionManager.markUnlocked()
        }
        return verified
    }

    private suspend fun verifyPasscodeOffMain(passcode: String): Boolean {
        val storedHash = uiState.value.preferences.appLockHash
        return withContext(Dispatchers.Default) {
            val chars = passcode.toCharArray()
            try {
                PasscodeHasher.verifyPasscode(chars, storedHash)
            } finally {
                chars.fill('\u0000')
            }
        }
    }

    fun unlockWithBiometric() {
        lockSessionManager.markUnlocked()
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setBiometricEnabled(enabled) }
    }

    fun setLockTimeout(option: LockTimeoutOption) {
        viewModelScope.launch { preferencesRepository.setLockTimeout(option) }
    }

    fun setHideInRecents(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHideInRecents(enabled) }
    }

    // --- Vault & CSV ---
    suspend fun buildEncryptedVault(passphrase: String): ByteArray {
        val chars = passphrase.toCharArray()
        return try {
            val bytes = repository.exportEncryptedVault(
                passphrase = chars,
                mainCurrencyCode = uiState.value.preferences.currencyCode,
            )
            preferencesRepository.setLastBackupEpochMillis(Instant.now().toEpochMilli())
            bytes
        } finally {
            chars.fill('\u0000')
        }
    }

    suspend fun restoreEncryptedVault(vaultBytes: ByteArray, passphrase: String): VaultRestoreSummary {
        val chars = passphrase.toCharArray()
        return try {
            val summary = repository.restoreEncryptedVault(vaultBytes, chars)
            if (summary.mainCurrencyCode.isNotBlank()) {
                preferencesRepository.setCurrencyCode(summary.mainCurrencyCode)
            }
            summary
        } finally {
            chars.fill('\u0000')
        }
    }

    suspend fun buildCsvExport(): String =
        repository.exportCsv(uiState.value.preferences.currencyCode)

    suspend fun importCsvContent(csv: String): Int =
        repository.importCsv(csv, uiState.value.preferences.currencyCode)

    companion object {
        fun factory(
            repository: FinanceRepository,
            preferencesRepository: UserPreferencesRepository,
            lockSessionManager: AppLockSessionManager,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return FinanceViewModel(repository, preferencesRepository, lockSessionManager) as T
            }
        }
    }
}

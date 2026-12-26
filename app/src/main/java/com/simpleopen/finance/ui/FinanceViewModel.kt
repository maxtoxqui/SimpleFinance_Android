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
import com.simpleopen.finance.data.security.PasscodeHasher
import com.simpleopen.finance.di.AppLockSessionManager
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class FinanceUiState(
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
        val zone = ZoneId.systemDefault()
        val activeAccounts = core.accounts.filter { !it.isArchived }
        val filteredAccounts = activeAccounts.filter { filter.spaceFilter.matches(it.space) }

        val personalBalance = activeAccounts
            .filter { it.space == LedgerSpace.PERSONAL }
            .sumOf { it.currentBalanceMinor }
        val professionalBalance = activeAccounts
            .filter { it.space == LedgerSpace.PROFESSIONAL }
            .sumOf { it.currentBalanceMinor }
        val totalBalance = filteredAccounts.sumOf { it.currentBalanceMinor }

        val monthStart = filter.selectedMonth.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val monthEnd = filter.selectedMonth.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()

        val monthTxs = core.transactions.filter { tx ->
            filter.spaceFilter.matches(tx.space) &&
                tx.timestampEpochMillis >= monthStart &&
                tx.timestampEpochMillis < monthEnd
        }

        val queryLower = filter.searchQuery.trim().lowercase()
        val filteredMonthTxs = monthTxs.filter { tx ->
            val typeOk = filter.typeFilter == null || tx.type == filter.typeFilter
            val queryOk = queryLower.isEmpty() ||
                tx.title.lowercase().contains(queryLower) ||
                tx.note.lowercase().contains(queryLower) ||
                (tx.categoryName?.lowercase()?.contains(queryLower) == true) ||
                tx.accountName.lowercase().contains(queryLower)
            typeOk && queryOk
        }

        val monthlyIncome = monthTxs
            .filter { it.type == TransactionType.INCOME }
            .sumOf { it.amountMinor }
        val monthlyExpense = monthTxs
            .filter { it.type == TransactionType.EXPENSE }
            .sumOf { it.amountMinor }

        val expenseByCat = monthTxs
            .filter { it.type == TransactionType.EXPENSE && it.categoryId != null }
            .groupBy { it.categoryId!! }
            .map { (catId, list) ->
                val sample = list.first()
                val sum = list.sumOf { it.amountMinor }
                CategorySpending(
                    categoryId = catId,
                    categoryName = sample.categoryName.orEmpty(),
                    iconKey = sample.categoryIconKey ?: "category",
                    colorArgb = sample.categoryColorArgb ?: 0xFF3F51B5L,
                    totalMinor = sum,
                    share = if (monthlyExpense > 0L) sum.toFloat() / monthlyExpense.toFloat() else 0f,
                )
            }
            .sortedByDescending { it.totalMinor }

        val yearMonthKey = filter.selectedMonth.toString()
        val catMap = core.categories.associateBy { it.id }
        val budgetStatuses = core.budgets
            .filter { it.yearMonth == yearMonthKey && filter.spaceFilter.matches(it.space) }
            .mapNotNull { budget ->
                val cat = catMap[budget.categoryId] ?: return@mapNotNull null
                val spent = monthTxs
                    .filter {
                        it.type == TransactionType.EXPENSE &&
                            it.categoryId == budget.categoryId &&
                            it.space == budget.space
                    }
                    .sumOf { it.amountMinor }
                BudgetStatus(
                    budgetId = budget.id,
                    space = budget.space,
                    categoryId = budget.categoryId,
                    categoryName = cat.name,
                    categoryIconKey = cat.iconKey,
                    categoryColorArgb = cat.colorArgb,
                    yearMonth = budget.yearMonth,
                    limitMinor = budget.limitMinor,
                    spentMinor = spent,
                )
            }
            .sortedByDescending { it.ratio }

        val filteredGoals = secondary.goals.filter { filter.spaceFilter.matches(it.space) }
        val todayEpochDay = LocalDate.now().toEpochDay()
        val dueManual = secondary.recurringRules.filter {
            it.isActive && !it.autoPost && it.nextDueEpochDay <= todayEpochDay
        }

        FinanceUiState(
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
            totalBalanceMinor = totalBalance,
            personalBalanceMinor = personalBalance,
            professionalBalanceMinor = professionalBalance,
            monthlyIncomeMinor = monthlyIncome,
            monthlyExpenseMinor = monthlyExpense,
            categorySpendings = expenseByCat,
            budgets = budgetStatuses,
            rawBudgets = core.budgets,
            savingsGoals = secondary.goals,
            filteredSavingsGoals = filteredGoals,
            recurringRules = secondary.recurringRules,
            dueManualRecurringRules = dueManual,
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
            repository.deleteAccount(
                AccountEntity(
                    id = account.id,
                    name = account.name,
                    space = account.space,
                    type = account.type,
                    initialBalanceMinor = account.initialBalanceMinor,
                    iconKey = account.iconKey,
                    colorArgb = account.colorArgb,
                    isArchived = account.isArchived,
                ),
            )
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
            repository.deleteBudget(
                BudgetEntity(
                    id = budgetStatus.budgetId,
                    space = budgetStatus.space,
                    categoryId = budgetStatus.categoryId,
                    yearMonth = budgetStatus.yearMonth,
                    limitMinor = budgetStatus.limitMinor,
                ),
            )
        }
    }

    // --- Savings Goals ---
    fun saveGoal(goal: SavingsGoalEntity) {
        viewModelScope.launch { repository.saveGoal(goal) }
    }

    fun deleteGoal(goal: SavingsGoalProgress) {
        viewModelScope.launch {
            repository.deleteGoal(
                SavingsGoalEntity(
                    id = goal.id,
                    space = goal.space,
                    name = goal.name,
                    targetAmountMinor = goal.targetAmountMinor,
                    savedAmountMinor = goal.savedAmountMinor,
                    linkedAccountId = goal.linkedAccountId,
                    targetEpochDay = goal.targetEpochDay,
                    colorArgb = goal.colorArgb,
                    isCompleted = goal.isCompleted,
                ),
            )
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
            val chars = passcode.toCharArray()
            val hash = PasscodeHasher.hashPasscode(chars)
            chars.fill('\u0000')
            preferencesRepository.setAppLock(enabled = true, passcodeHash = hash)
            lockSessionManager.markUnlocked()
        }
    }

    fun disableAppLock() {
        viewModelScope.launch {
            preferencesRepository.setAppLock(enabled = false, passcodeHash = "")
            lockSessionManager.disableLock()
        }
    }

    fun verifyAndUnlock(passcode: String): Boolean {
        val storedHash = uiState.value.preferences.appLockHash
        val chars = passcode.toCharArray()
        val ok = PasscodeHasher.verifyPasscode(chars, storedHash)
        chars.fill('\u0000')
        if (ok) {
            lockSessionManager.markUnlocked()
        }
        return ok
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

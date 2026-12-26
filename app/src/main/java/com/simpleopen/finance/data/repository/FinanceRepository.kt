package com.simpleopen.finance.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.simpleopen.finance.R
import com.simpleopen.finance.data.csv.CsvManager
import com.simpleopen.finance.data.local.AccountEntity
import com.simpleopen.finance.data.local.BudgetEntity
import com.simpleopen.finance.data.local.CategoryEntity
import com.simpleopen.finance.data.local.ExchangeRateEntity
import com.simpleopen.finance.data.local.RecurringRuleEntity
import com.simpleopen.finance.data.local.SavingsGoalEntity
import com.simpleopen.finance.data.local.SimpleFinanceDatabase
import com.simpleopen.finance.data.local.TransactionEntity
import com.simpleopen.finance.data.vault.VaultCryptoManager
import com.simpleopen.finance.data.vault.VaultSnapshot
import com.simpleopen.finance.domain.model.AccountType
import com.simpleopen.finance.domain.model.AccountWithBalance
import com.simpleopen.finance.domain.model.CategoryType
import com.simpleopen.finance.domain.model.LedgerSpace
import com.simpleopen.finance.domain.model.RecurrenceFrequency
import com.simpleopen.finance.domain.model.SavingsGoalProgress
import com.simpleopen.finance.domain.model.TransactionDetail
import com.simpleopen.finance.domain.model.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

data class VaultRestoreSummary(
    val accountsCount: Int,
    val transactionsCount: Int,
    val mainCurrencyCode: String,
)

class FinanceRepository(
    private val context: Context,
    private val database: SimpleFinanceDatabase,
) {
    private val accountDao = database.accountDao()
    private val categoryDao = database.categoryDao()
    private val transactionDao = database.transactionDao()
    private val budgetDao = database.budgetDao()
    private val recurringDao = database.recurringRuleDao()
    private val goalDao = database.savingsGoalDao()
    private val rateDao = database.exchangeRateDao()

    val accountsFlow: Flow<List<AccountEntity>> = accountDao.observeAll()
    val categoriesFlow: Flow<List<CategoryEntity>> = categoryDao.observeActive()
    private val allCategoriesFlow: Flow<List<CategoryEntity>> = categoryDao.observeAll()
    val transactionsFlow: Flow<List<TransactionEntity>> = transactionDao.observeAll()
    val budgetsFlow: Flow<List<BudgetEntity>> = budgetDao.observeAll()
    val recurringRulesFlow: Flow<List<RecurringRuleEntity>> = recurringDao.observeAll()
    val exchangeRatesFlow: Flow<List<ExchangeRateEntity>> = rateDao.observeAll()

    val accountsWithBalanceFlow: Flow<List<AccountWithBalance>> = combine(
        accountsFlow,
        transactionsFlow,
    ) { accounts, transactions ->
        val deltaByAccount = mutableMapOf<Long, Long>()
        for (tx in transactions) {
            when (tx.type) {
                TransactionType.EXPENSE -> {
                    deltaByAccount[tx.accountId] = (deltaByAccount[tx.accountId] ?: 0L) - tx.amountMinor
                }
                TransactionType.INCOME -> {
                    deltaByAccount[tx.accountId] = (deltaByAccount[tx.accountId] ?: 0L) + tx.amountMinor
                }
                TransactionType.TRANSFER -> {
                    deltaByAccount[tx.accountId] = (deltaByAccount[tx.accountId] ?: 0L) - tx.amountMinor
                    val destId = tx.destinationAccountId
                    if (destId != null) {
                        deltaByAccount[destId] = (deltaByAccount[destId] ?: 0L) + tx.amountMinor
                    }
                }
            }
        }
        accounts.map { acc ->
            AccountWithBalance(
                id = acc.id,
                name = acc.name,
                space = acc.space,
                type = acc.type,
                initialBalanceMinor = acc.initialBalanceMinor,
                currentBalanceMinor = acc.initialBalanceMinor + (deltaByAccount[acc.id] ?: 0L),
                iconKey = acc.iconKey,
                colorArgb = acc.colorArgb,
                isArchived = acc.isArchived,
            )
        }
    }

    val transactionDetailsFlow: Flow<List<TransactionDetail>> = combine(
        transactionsFlow,
        accountsFlow,
        allCategoriesFlow,
    ) { transactions, accounts, categories ->
        val accountMap = accounts.associateBy { it.id }
        val categoryMap = categories.associateBy { it.id }
        transactions.map { tx ->
            val account = accountMap[tx.accountId]
            val destAccount = tx.destinationAccountId?.let { accountMap[it] }
            val category = tx.categoryId?.let { categoryMap[it] }
            TransactionDetail(
                id = tx.id,
                space = tx.space,
                type = tx.type,
                amountMinor = tx.amountMinor,
                originalCurrencyCode = tx.originalCurrencyCode,
                originalAmountMinor = tx.originalAmountMinor,
                exchangeRateMicros = tx.exchangeRateMicros,
                accountId = tx.accountId,
                accountName = account?.name ?: "",
                destinationAccountId = tx.destinationAccountId,
                destinationAccountName = destAccount?.name,
                categoryId = tx.categoryId,
                categoryName = category?.name,
                categoryIconKey = category?.iconKey,
                categoryColorArgb = category?.colorArgb,
                savingsGoalId = tx.savingsGoalId,
                title = tx.title,
                note = tx.note,
                timestampEpochMillis = tx.timestampEpochMillis,
                recurringRuleId = tx.recurringRuleId,
            )
        }
    }

    val savingsGoalsFlow: Flow<List<SavingsGoalProgress>> = goalDao.observeAll().map { goals ->
        goals.map { g ->
            SavingsGoalProgress(
                id = g.id,
                space = g.space,
                name = g.name,
                targetAmountMinor = g.targetAmountMinor,
                savedAmountMinor = g.savedAmountMinor,
                linkedAccountId = g.linkedAccountId,
                targetEpochDay = g.targetEpochDay,
                colorArgb = g.colorArgb,
                isCompleted = g.isCompleted || (g.targetAmountMinor > 0L && g.savedAmountMinor >= g.targetAmountMinor),
            )
        }
    }

    suspend fun ensureInitialDataSeeded() = withContext(Dispatchers.IO) {
        database.withTransaction {
            if (accountDao.count() == 0) {
                accountDao.insertAll(
                    listOf(
                        AccountEntity(
                            name = context.getString(R.string.default_account_cash),
                            space = LedgerSpace.PERSONAL,
                            type = AccountType.CASH,
                            iconKey = "cash",
                            colorArgb = 0xFF006A6AL,
                            sortOrder = 0,
                        ),
                        AccountEntity(
                            name = context.getString(R.string.default_account_bank),
                            space = LedgerSpace.PERSONAL,
                            type = AccountType.CHECKING,
                            iconKey = "bank",
                            colorArgb = 0xFF3F51B5L,
                            sortOrder = 1,
                        ),
                        AccountEntity(
                            name = context.getString(R.string.default_account_business),
                            space = LedgerSpace.PROFESSIONAL,
                            type = AccountType.CHECKING,
                            iconKey = "work",
                            colorArgb = 0xFF7D4E7DL,
                            sortOrder = 2,
                        ),
                    ),
                )
            }
            if (categoryDao.count() == 0) {
                categoryDao.insertAll(
                    listOf(
                        CategoryEntity(name = context.getString(R.string.default_cat_food), type = CategoryType.EXPENSE, iconKey = "food", colorArgb = 0xFFE65100L, isDefault = true, sortOrder = 0),
                        CategoryEntity(name = context.getString(R.string.default_cat_groceries), type = CategoryType.EXPENSE, iconKey = "groceries", colorArgb = 0xFF2E7D32L, isDefault = true, sortOrder = 1),
                        CategoryEntity(name = context.getString(R.string.default_cat_transport), type = CategoryType.EXPENSE, iconKey = "transport", colorArgb = 0xFF0277BDL, isDefault = true, sortOrder = 2),
                        CategoryEntity(name = context.getString(R.string.default_cat_housing), type = CategoryType.EXPENSE, iconKey = "housing", colorArgb = 0xFF3F51B5L, isDefault = true, sortOrder = 3),
                        CategoryEntity(name = context.getString(R.string.default_cat_health), type = CategoryType.EXPENSE, iconKey = "health", colorArgb = 0xFFC62828L, isDefault = true, sortOrder = 4),
                        CategoryEntity(name = context.getString(R.string.default_cat_leisure), type = CategoryType.EXPENSE, iconKey = "leisure", colorArgb = 0xFF7D4E7DL, isDefault = true, sortOrder = 5),
                        CategoryEntity(name = context.getString(R.string.default_cat_shopping), type = CategoryType.EXPENSE, iconKey = "shopping", colorArgb = 0xFFAD1457L, isDefault = true, sortOrder = 6),
                        CategoryEntity(name = context.getString(R.string.default_cat_office), type = CategoryType.EXPENSE, iconKey = "office", colorArgb = 0xFF006A6AL, isDefault = true, sortOrder = 7),
                        CategoryEntity(name = context.getString(R.string.default_cat_taxes), type = CategoryType.EXPENSE, iconKey = "taxes", colorArgb = 0xFF5D4037L, isDefault = true, sortOrder = 8),
                        CategoryEntity(name = context.getString(R.string.default_cat_salary), type = CategoryType.INCOME, iconKey = "salary", colorArgb = 0xFF006A6AL, isDefault = true, sortOrder = 9),
                        CategoryEntity(name = context.getString(R.string.default_cat_freelance), type = CategoryType.INCOME, iconKey = "freelance", colorArgb = 0xFF3F51B5L, isDefault = true, sortOrder = 10),
                        CategoryEntity(name = context.getString(R.string.default_cat_other_income), type = CategoryType.INCOME, iconKey = "other_income", colorArgb = 0xFF7D4E7DL, isDefault = true, sortOrder = 11),
                    ),
                )
            }
        }
    }

    // --- Accounts ---
    suspend fun saveAccount(account: AccountEntity): Long = withContext(Dispatchers.IO) {
        if (account.id == 0L) accountDao.insert(account) else {
            accountDao.update(account)
            account.id
        }
    }

    suspend fun deleteAccountById(id: Long) = withContext(Dispatchers.IO) {
        accountDao.deleteById(id)
    }

    // --- Categories ---
    suspend fun saveCategory(category: CategoryEntity): Long = withContext(Dispatchers.IO) {
        if (category.id == 0L) categoryDao.insert(category) else {
            categoryDao.update(category)
            category.id
        }
    }

    suspend fun deleteCategory(category: CategoryEntity) = withContext(Dispatchers.IO) {
        categoryDao.delete(category)
    }

    // --- Transactions ---
    suspend fun saveTransaction(transaction: TransactionEntity): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (transaction.id == 0L) {
            transactionDao.insert(transaction.copy(createdAt = now, updatedAt = now))
        } else {
            val existingCreatedAt = transactionDao.getById(transaction.id)?.createdAt ?: transaction.createdAt
            transactionDao.update(transaction.copy(createdAt = existingCreatedAt, updatedAt = now))
            transaction.id
        }
    }

    suspend fun deleteTransaction(id: Long) = withContext(Dispatchers.IO) {
        transactionDao.deleteById(id)
    }

    // --- Budgets ---
    suspend fun upsertBudget(budget: BudgetEntity): Long = withContext(Dispatchers.IO) {
        budgetDao.upsert(budget)
    }

    suspend fun deleteBudgetById(id: Long) = withContext(Dispatchers.IO) {
        budgetDao.deleteById(id)
    }

    // --- Savings Goals ---
    suspend fun saveGoal(goal: SavingsGoalEntity): Long = withContext(Dispatchers.IO) {
        val completed = goal.targetAmountMinor > 0L && goal.savedAmountMinor >= goal.targetAmountMinor
        val normalized = goal.copy(isCompleted = completed)
        if (normalized.id == 0L) goalDao.insert(normalized) else {
            goalDao.update(normalized)
            normalized.id
        }
    }

    suspend fun deleteGoalById(id: Long) = withContext(Dispatchers.IO) {
        goalDao.deleteById(id)
    }

    suspend fun contributeToGoal(
        goalId: Long,
        amountMinor: Long,
        deductFromAccountId: Long?,
        title: String,
    ) = withContext(Dispatchers.IO) {
        if (amountMinor <= 0L) return@withContext
        database.withTransaction {
            val goal = goalDao.getById(goalId) ?: return@withTransaction
            val newSaved = goal.savedAmountMinor + amountMinor
            val completed = goal.targetAmountMinor > 0L && newSaved >= goal.targetAmountMinor
            goalDao.update(goal.copy(savedAmountMinor = newSaved, isCompleted = completed))

            if (deductFromAccountId != null) {
                val now = System.currentTimeMillis()
                transactionDao.insert(
                    TransactionEntity(
                        space = goal.space,
                        type = TransactionType.EXPENSE,
                        amountMinor = amountMinor,
                        accountId = deductFromAccountId,
                        savingsGoalId = goal.id,
                        title = title,
                        timestampEpochMillis = now,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
            }
        }
    }

    // --- Exchange Rates ---
    suspend fun saveExchangeRate(currencyCode: String, rateToMainMicros: Long) = withContext(Dispatchers.IO) {
        rateDao.upsert(
            ExchangeRateEntity(
                currencyCode = currencyCode.uppercase(),
                rateToMainMicros = rateToMainMicros,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun deleteExchangeRate(currencyCode: String) = withContext(Dispatchers.IO) {
        rateDao.deleteByCode(currencyCode.uppercase())
    }

    // --- Recurring Rules Engine ---
    suspend fun saveRecurringRule(rule: RecurringRuleEntity): Long = withContext(Dispatchers.IO) {
        if (rule.id == 0L) recurringDao.insert(rule) else {
            recurringDao.update(rule)
            rule.id
        }
    }

    suspend fun deleteRecurringRule(rule: RecurringRuleEntity) = withContext(Dispatchers.IO) {
        recurringDao.delete(rule)
    }

    suspend fun processAutoRecurringRules(today: LocalDate = LocalDate.now()): Int =
        withContext(Dispatchers.IO) {
            val todayEpochDay = today.toEpochDay()
            var postedCount = 0
            database.withTransaction {
                val due = recurringDao.getDueRules(todayEpochDay).filter { it.autoPost }
                for (rule in due) {
                    var cursorDay = rule.nextDueEpochDay
                    var guard = 0
                    while (cursorDay <= todayEpochDay && guard < 36) {
                        val endDay = rule.endEpochDay
                        if (endDay != null && cursorDay > endDay) break
                        val ts = LocalDate.ofEpochDay(cursorDay)
                            .atTime(9, 0)
                            .atZone(ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli()
                        transactionDao.insert(
                            TransactionEntity(
                                space = rule.space,
                                type = rule.type,
                                amountMinor = rule.amountMinor,
                                accountId = rule.accountId,
                                destinationAccountId = rule.destinationAccountId,
                                categoryId = rule.categoryId,
                                title = rule.title,
                                note = rule.note,
                                timestampEpochMillis = ts,
                                recurringRuleId = rule.id,
                            ),
                        )
                        postedCount++
                        cursorDay = nextDueEpochDay(cursorDay, rule.frequency)
                        guard++
                    }
                    val stillActive = rule.endEpochDay == null || cursorDay <= rule.endEpochDay
                    recurringDao.update(
                        rule.copy(nextDueEpochDay = cursorDay, isActive = stillActive),
                    )
                }
            }
            postedCount
        }

    suspend fun postRecurringRuleNow(rule: RecurringRuleEntity) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val ts = LocalDate.ofEpochDay(rule.nextDueEpochDay)
                .atTime(9, 0)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
            transactionDao.insert(
                TransactionEntity(
                    space = rule.space,
                    type = rule.type,
                    amountMinor = rule.amountMinor,
                    accountId = rule.accountId,
                    destinationAccountId = rule.destinationAccountId,
                    categoryId = rule.categoryId,
                    title = rule.title,
                    note = rule.note,
                    timestampEpochMillis = ts,
                    recurringRuleId = rule.id,
                ),
            )
            val nextDay = nextDueEpochDay(rule.nextDueEpochDay, rule.frequency)
            val stillActive = rule.endEpochDay == null || nextDay <= rule.endEpochDay
            recurringDao.update(rule.copy(nextDueEpochDay = nextDay, isActive = stillActive))
        }
    }

    suspend fun skipRecurringRuleOccurrence(rule: RecurringRuleEntity) = withContext(Dispatchers.IO) {
        val nextDay = nextDueEpochDay(rule.nextDueEpochDay, rule.frequency)
        val stillActive = rule.endEpochDay == null || nextDay <= rule.endEpochDay
        recurringDao.update(rule.copy(nextDueEpochDay = nextDay, isActive = stillActive))
    }

    // --- Encrypted Vault Export & Restore ---
    suspend fun exportEncryptedVault(
        passphrase: CharArray,
        mainCurrencyCode: String,
    ): ByteArray = withContext(Dispatchers.IO) {
        val snapshot = database.withTransaction {
            VaultSnapshot(
                schemaVersion = 1,
                exportedAtEpochMillis = System.currentTimeMillis(),
                mainCurrencyCode = mainCurrencyCode,
                accounts = accountDao.getAllSnapshot(),
                categories = categoryDao.getAllSnapshot(),
                transactions = transactionDao.getAllSnapshot(),
                budgets = budgetDao.getAllSnapshot(),
                recurringRules = recurringDao.getAllSnapshot(),
                savingsGoals = goalDao.getAllSnapshot(),
                exchangeRates = rateDao.getAllSnapshot(),
            )
        }
        VaultCryptoManager.encrypt(snapshot, passphrase)
    }

    suspend fun restoreEncryptedVault(
        vaultBytes: ByteArray,
        passphrase: CharArray,
    ): VaultRestoreSummary = withContext(Dispatchers.IO) {
        // Decrypt & authenticate completely BEFORE mutating local Room state
        val snapshot = VaultCryptoManager.decrypt(vaultBytes, passphrase)
        require(snapshot.schemaVersion in 1..CURRENT_VAULT_SCHEMA_VERSION) {
            "Unsupported vault schema version: ${snapshot.schemaVersion}"
        }
        database.withTransaction {
            transactionDao.clearAll()
            budgetDao.clearAll()
            recurringDao.clearAll()
            goalDao.clearAll()
            rateDao.clearAll()
            accountDao.clearAll()
            categoryDao.clearAll()

            accountDao.insertAll(snapshot.accounts)
            categoryDao.insertAll(snapshot.categories)
            transactionDao.insertAll(snapshot.transactions)
            budgetDao.insertAll(snapshot.budgets)
            recurringDao.insertAll(snapshot.recurringRules)
            goalDao.insertAll(snapshot.savingsGoals)
            rateDao.insertAll(snapshot.exchangeRates)
        }
        VaultRestoreSummary(
            accountsCount = snapshot.accounts.size,
            transactionsCount = snapshot.transactions.size,
            mainCurrencyCode = snapshot.mainCurrencyCode,
        )
    }

    // --- CSV Export & Import ---
    suspend fun exportCsv(currencyCode: String): String = withContext(Dispatchers.IO) {
        val accounts = accountDao.getAllSnapshot().associateBy { it.id }
        val categories = categoryDao.getAllSnapshot().associateBy { it.id }
        val transactions = transactionDao.getAllSnapshot().map { tx ->
            val acc = accounts[tx.accountId]
            val dest = tx.destinationAccountId?.let { accounts[it] }
            val cat = tx.categoryId?.let { categories[it] }
            TransactionDetail(
                id = tx.id,
                space = tx.space,
                type = tx.type,
                amountMinor = tx.amountMinor,
                originalCurrencyCode = tx.originalCurrencyCode,
                originalAmountMinor = tx.originalAmountMinor,
                exchangeRateMicros = tx.exchangeRateMicros,
                accountId = tx.accountId,
                accountName = acc?.name.orEmpty(),
                destinationAccountId = tx.destinationAccountId,
                destinationAccountName = dest?.name,
                categoryId = tx.categoryId,
                categoryName = cat?.name,
                categoryIconKey = cat?.iconKey,
                categoryColorArgb = cat?.colorArgb,
                savingsGoalId = tx.savingsGoalId,
                title = tx.title,
                note = tx.note,
                timestampEpochMillis = tx.timestampEpochMillis,
                recurringRuleId = tx.recurringRuleId,
            )
        }
        CsvManager.exportTransactions(transactions, currencyCode)
    }

    suspend fun importCsv(csvContent: String, currencyCode: String): Int = withContext(Dispatchers.IO) {
        val parsed = CsvManager.parseTransactions(csvContent, currencyCode)
        if (parsed.isEmpty()) return@withContext 0
        var imported = 0
        database.withTransaction {
            val existingAccounts = accountDao.getAllSnapshot().toMutableList()
            val existingCategories = categoryDao.getAllSnapshot().toMutableList()

            suspend fun resolveAccountId(name: String, space: LedgerSpace): Long {
                val found = existingAccounts.firstOrNull {
                    it.name.equals(name, ignoreCase = true) && it.space == space
                } ?: existingAccounts.firstOrNull { it.name.equals(name, ignoreCase = true) }
                if (found != null) return found.id
                val created = AccountEntity(
                    name = name,
                    space = space,
                    type = AccountType.OTHER,
                    sortOrder = existingAccounts.size,
                )
                val newId = accountDao.insert(created)
                existingAccounts.add(created.copy(id = newId))
                return newId
            }

            suspend fun resolveCategoryId(name: String?, type: TransactionType): Long? {
                if (name.isNullOrBlank() || type == TransactionType.TRANSFER) return null
                val catType = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
                val found = existingCategories.firstOrNull {
                    it.name.equals(name, ignoreCase = true) && it.type == catType
                }
                if (found != null) return found.id
                val created = CategoryEntity(
                    name = name,
                    type = catType,
                    sortOrder = existingCategories.size,
                )
                val newId = categoryDao.insert(created)
                existingCategories.add(created.copy(id = newId))
                return newId
            }

            for (row in parsed) {
                val accId = resolveAccountId(row.accountName, row.space)
                val destId = row.destinationAccountName?.let { resolveAccountId(it, row.space) }
                val catId = resolveCategoryId(row.categoryName, row.type)
                transactionDao.insert(
                    TransactionEntity(
                        space = row.space,
                        type = row.type,
                        amountMinor = row.amountMinor,
                        accountId = accId,
                        destinationAccountId = destId,
                        categoryId = catId,
                        title = row.title,
                        note = row.note,
                        timestampEpochMillis = row.dateEpochMillis,
                    ),
                )
                imported++
            }
        }
        imported
    }

    companion object {
        const val CURRENT_VAULT_SCHEMA_VERSION = 1

        fun nextDueEpochDay(currentEpochDay: Long, frequency: RecurrenceFrequency): Long {
            val date = LocalDate.ofEpochDay(currentEpochDay)
            val next = when (frequency) {
                RecurrenceFrequency.DAILY -> date.plusDays(1)
                RecurrenceFrequency.WEEKLY -> date.plusWeeks(1)
                RecurrenceFrequency.BIWEEKLY -> date.plusWeeks(2)
                RecurrenceFrequency.MONTHLY -> date.plusMonths(1)
                RecurrenceFrequency.YEARLY -> date.plusYears(1)
            }
            return next.toEpochDay()
        }
    }
}

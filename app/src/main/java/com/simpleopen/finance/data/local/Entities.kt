package com.simpleopen.finance.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.simpleopen.finance.domain.model.AccountType
import com.simpleopen.finance.domain.model.CategoryType
import com.simpleopen.finance.domain.model.LedgerSpace
import com.simpleopen.finance.domain.model.RecurrenceFrequency
import com.simpleopen.finance.domain.model.TransactionType
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val space: LedgerSpace = LedgerSpace.PERSONAL,
    val type: AccountType = AccountType.CASH,
    val initialBalanceMinor: Long = 0L,
    val iconKey: String = "wallet",
    val colorArgb: Long = 0xFF3F51B5L,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: CategoryType = CategoryType.EXPENSE,
    val iconKey: String = "category",
    val colorArgb: Long = 0xFF3F51B5L,
    val isDefault: Boolean = false,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
)

@Serializable
@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["destinationAccountId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["accountId"]),
        Index(value = ["destinationAccountId"]),
        Index(value = ["categoryId"]),
        Index(value = ["timestampEpochMillis"]),
        Index(value = ["space"]),
    ],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val space: LedgerSpace = LedgerSpace.PERSONAL,
    val type: TransactionType = TransactionType.EXPENSE,
    val amountMinor: Long,
    val originalCurrencyCode: String? = null,
    val originalAmountMinor: Long? = null,
    val exchangeRateMicros: Long? = null,
    val accountId: Long,
    val destinationAccountId: Long? = null,
    val categoryId: Long? = null,
    val savingsGoalId: Long? = null,
    val title: String = "",
    val note: String = "",
    val timestampEpochMillis: Long = System.currentTimeMillis(),
    val recurringRuleId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(
    tableName = "budgets",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["categoryId", "yearMonth", "space"], unique = true),
    ],
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val space: LedgerSpace = LedgerSpace.PERSONAL,
    val categoryId: Long,
    val yearMonth: String,
    val limitMinor: Long,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(
    tableName = "recurring_rules",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["accountId"]), Index(value = ["nextDueEpochDay"])],
)
data class RecurringRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val space: LedgerSpace = LedgerSpace.PERSONAL,
    val type: TransactionType = TransactionType.EXPENSE,
    val amountMinor: Long,
    val accountId: Long,
    val destinationAccountId: Long? = null,
    val categoryId: Long? = null,
    val title: String,
    val note: String = "",
    val frequency: RecurrenceFrequency = RecurrenceFrequency.MONTHLY,
    val nextDueEpochDay: Long,
    val endEpochDay: Long? = null,
    val autoPost: Boolean = true,
    val isActive: Boolean = true,
)

@Serializable
@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val space: LedgerSpace = LedgerSpace.PERSONAL,
    val name: String,
    val targetAmountMinor: Long,
    val savedAmountMinor: Long = 0L,
    val linkedAccountId: Long? = null,
    val targetEpochDay: Long? = null,
    val colorArgb: Long = 0xFF006A6AL,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(tableName = "exchange_rates")
data class ExchangeRateEntity(
    @PrimaryKey val currencyCode: String,
    val rateToMainMicros: Long,
    val updatedAt: Long = System.currentTimeMillis(),
)

class FinanceTypeConverters {
    @TypeConverter
    fun fromLedgerSpace(value: LedgerSpace): String = value.name

    @TypeConverter
    fun toLedgerSpace(raw: String): LedgerSpace =
        LedgerSpace.entries.firstOrNull { it.name == raw } ?: LedgerSpace.PERSONAL

    @TypeConverter
    fun fromAccountType(value: AccountType): String = value.name

    @TypeConverter
    fun toAccountType(raw: String): AccountType =
        AccountType.entries.firstOrNull { it.name == raw } ?: AccountType.CASH

    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(raw: String): TransactionType =
        TransactionType.entries.firstOrNull { it.name == raw } ?: TransactionType.EXPENSE

    @TypeConverter
    fun fromCategoryType(value: CategoryType): String = value.name

    @TypeConverter
    fun toCategoryType(raw: String): CategoryType =
        CategoryType.entries.firstOrNull { it.name == raw } ?: CategoryType.EXPENSE

    @TypeConverter
    fun fromRecurrenceFrequency(value: RecurrenceFrequency): String = value.name

    @TypeConverter
    fun toRecurrenceFrequency(raw: String): RecurrenceFrequency =
        RecurrenceFrequency.entries.firstOrNull { it.name == raw } ?: RecurrenceFrequency.MONTHLY
}

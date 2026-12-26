package com.simpleopen.finance.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        RecurringRuleEntity::class,
        SavingsGoalEntity::class,
        ExchangeRateEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(FinanceTypeConverters::class)
abstract class SimpleFinanceDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun recurringRuleDao(): RecurringRuleDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun exchangeRateDao(): ExchangeRateDao

    companion object {
        private const val DB_NAME = "simple_finance.db"

        fun build(context: Context): SimpleFinanceDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                SimpleFinanceDatabase::class.java,
                DB_NAME,
            ).build()
    }
}

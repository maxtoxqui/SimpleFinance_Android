package com.simpleopen.finance.data

import com.simpleopen.finance.data.csv.CsvManager
import com.simpleopen.finance.domain.model.LedgerSpace
import com.simpleopen.finance.domain.model.TransactionDetail
import com.simpleopen.finance.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvManagerTest {

    @Test
    fun `neutralizes spreadsheet formulas and round-trips safely`() {
        val detail = TransactionDetail(
            id = 1,
            space = LedgerSpace.PROFESSIONAL,
            type = TransactionType.EXPENSE,
            amountMinor = 12550,
            originalCurrencyCode = null,
            originalAmountMinor = null,
            exchangeRateMicros = null,
            accountId = 1,
            accountName = "Business",
            destinationAccountId = null,
            destinationAccountName = null,
            categoryId = 2,
            categoryName = "Office",
            categoryIconKey = "office",
            categoryColorArgb = 0xFF006A6AL,
            savingsGoalId = null,
            title = "=CMD() Invoice",
            note = "Safe, \"quoted\" note",
            timestampEpochMillis = 1735689600000L,
            recurringRuleId = null,
        )

        val csv = CsvManager.exportTransactions(listOf(detail), "USD")
        assertTrue(csv.contains("'=CMD() Invoice"))
        val parsed = CsvManager.parseTransactions(csv, "USD")
        assertEquals(1, parsed.size)
        assertEquals(LedgerSpace.PROFESSIONAL, parsed.first().space)
        assertEquals(12550L, parsed.first().amountMinor)
        assertEquals("=CMD() Invoice", parsed.first().title)
        assertEquals("Safe, \"quoted\" note", parsed.first().note)
    }

    @Test
    fun `strips UTF-8 BOM, supports legacy 8-column Spanish CSV, and uses localized default account`() {
        val csv = "\uFEFFfecha,tipo,monto,cuenta,destino,categoria,titulo,nota\n" +
            "2026-03-10,INGRESO,2500.00,,,Salario,Quincena,Nota\n" +
            "2026-03-11,TRANSFERENCIA,100,Banco,Efectivo,,Retiro,\n" +
            "2026-03-12,GASTO,0,Efectivo,,Comida,SkipZero,\n"

        val parsed = CsvManager.parseTransactions(csv, "MXN", defaultAccountName = "Efectivo")
        assertEquals(2, parsed.size)
        assertEquals(TransactionType.INCOME, parsed[0].type)
        assertEquals("Efectivo", parsed[0].accountName)
        assertEquals(250000L, parsed[0].amountMinor)
        assertEquals(TransactionType.TRANSFER, parsed[1].type)
        assertEquals("Efectivo", parsed[1].destinationAccountName)
    }
}

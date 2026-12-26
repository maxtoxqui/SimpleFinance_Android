package com.simpleopen.finance.domain

import com.simpleopen.finance.domain.model.MoneyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class MoneyFormatterTest {

    @Test
    fun `parseToMinor handles decimal and thousands separators across locales`() {
        assertEquals(15050L, MoneyFormatter.parseToMinor("150.50", "USD"))
        assertEquals(15050L, MoneyFormatter.parseToMinor("150,50", "EUR"))
        assertEquals(123456L, MoneyFormatter.parseToMinor("1,234.56", "USD"))
        assertEquals(123456L, MoneyFormatter.parseToMinor("1.234,56", "EUR"))
        assertEquals(120000L, MoneyFormatter.parseToMinor("1 200", "MXN"))
        assertEquals(120000L, MoneyFormatter.parseToMinor("1,200", "USD"))
        assertEquals(1500L, MoneyFormatter.parseToMinor("1500", "JPY"))
        assertNull(MoneyFormatter.parseToMinor("", "USD"))
        assertNull(MoneyFormatter.parseToMinor("abc", "USD"))
    }

    @Test
    fun `parseToMinor and parseRateToMicros reject overflow safely`() {
        assertNull(MoneyFormatter.parseToMinor("999999999999999999999999", "USD"))
        assertNull(MoneyFormatter.parseRateToMicros("999999999999999999999999"))
        assertNull(MoneyFormatter.parseRateToMicros("0"))
        assertNull(MoneyFormatter.parseRateToMicros("-5.5"))
    }

    @Test
    fun `rate micros round-trip and foreign conversion across currencies`() {
        val micros = MoneyFormatter.parseRateToMicros("17.525")
        assertEquals(17_525_000L, micros)
        assertEquals("17.525", MoneyFormatter.formatRateMicros(micros!!))

        // $20.00 USD -> 350.00 MXN at 17.50
        assertEquals(
            35000L,
            MoneyFormatter.convertForeignToMainMinor(2000L, "USD", "MXN", 17_500_000L),
        )
        // 1,000 JPY (0 fraction digits) -> $6.50 USD at 0.0065
        assertEquals(
            650L,
            MoneyFormatter.convertForeignToMainMinor(1000L, "JPY", "USD", 6_500L),
        )
        assertEquals(0L, MoneyFormatter.convertForeignToMainMinor(0L, "USD", "MXN", 17_500_000L))
    }

    @Test
    fun `formatMinor supports plus sign and editable string strips trailing zeros`() {
        val formatted = MoneyFormatter.formatMinor(1250L, "USD", Locale.US, showPlusSign = true)
        assertTrue(formatted.startsWith("+"))
        assertTrue(formatted.contains("12.50"))
        assertEquals("12.5", MoneyFormatter.minorToEditableString(1250L, "USD"))
        assertEquals("12", MoneyFormatter.minorToEditableString(1200L, "USD"))
    }
}

package com.simpleopen.finance

import com.simpleopen.finance.data.preferences.LockTimeoutOption
import com.simpleopen.finance.data.repository.FinanceRepository
import com.simpleopen.finance.data.security.PasscodeHasher
import com.simpleopen.finance.domain.model.LedgerSpace
import com.simpleopen.finance.domain.model.PlantStage
import com.simpleopen.finance.domain.model.RecurrenceFrequency
import com.simpleopen.finance.domain.model.SavingsGoalProgress
import com.simpleopen.finance.simpleopen.i18n.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FinanceCoreUnitTest {

    @Test
    fun `passcode hasher uses random salt and verifies accurately`() {
        val h1 = PasscodeHasher.hashPasscode("1234".toCharArray())
        val h2 = PasscodeHasher.hashPasscode("1234".toCharArray())
        assertNotEquals(h1, h2)
        assertTrue(PasscodeHasher.verifyPasscode("1234".toCharArray(), h1))
        assertFalse(PasscodeHasher.verifyPasscode("9999".toCharArray(), h1))
        assertFalse(PasscodeHasher.verifyPasscode("1234".toCharArray(), "malformed"))
    }

    @Test
    fun `plant growth stages and savings goal progress handle edge values safely`() {
        assertEquals(PlantStage.SEED, PlantStage.fromPercent(0))
        assertEquals(PlantStage.SPROUT, PlantStage.fromPercent(15))
        assertEquals(PlantStage.STEM, PlantStage.fromPercent(45))
        assertEquals(PlantStage.BUD, PlantStage.fromPercent(80))
        assertEquals(PlantStage.BLOOM, PlantStage.fromPercent(100))
        assertEquals(PlantStage.BLOOM, PlantStage.fromPercent(150))

        val hugeGoal = SavingsGoalProgress(
            id = 1,
            space = LedgerSpace.PERSONAL,
            name = "House",
            targetAmountMinor = 4_000_000_000_000_000_000L,
            savedAmountMinor = 2_000_000_000_000_000_000L,
            linkedAccountId = null,
            targetEpochDay = null,
            colorArgb = 0xFF006A6AL,
            isCompleted = false,
        )
        assertEquals(50, hugeGoal.percent)
        assertEquals(PlantStage.STEM, hugeGoal.stage)
    }

    @Test
    fun `recurring nextDueEpochDay handles all frequencies including month-end clamping`() {
        val jan31 = LocalDate.of(2026, 1, 31).toEpochDay()
        assertEquals(
            LocalDate.of(2026, 2, 1),
            LocalDate.ofEpochDay(FinanceRepository.nextDueEpochDay(jan31, RecurrenceFrequency.DAILY)),
        )
        assertEquals(
            LocalDate.of(2026, 2, 7),
            LocalDate.ofEpochDay(FinanceRepository.nextDueEpochDay(jan31, RecurrenceFrequency.WEEKLY)),
        )
        assertEquals(
            LocalDate.of(2026, 2, 14),
            LocalDate.ofEpochDay(FinanceRepository.nextDueEpochDay(jan31, RecurrenceFrequency.BIWEEKLY)),
        )
        assertEquals(
            LocalDate.of(2026, 2, 28),
            LocalDate.ofEpochDay(FinanceRepository.nextDueEpochDay(jan31, RecurrenceFrequency.MONTHLY)),
        )
        assertEquals(
            LocalDate.of(2027, 1, 31),
            LocalDate.ofEpochDay(FinanceRepository.nextDueEpochDay(jan31, RecurrenceFrequency.YEARLY)),
        )
    }

    @Test
    fun `language and lock timeout enum parsers handle unknown inputs cleanly`() {
        assertEquals(AppLanguage.SPANISH, AppLanguage.fromLanguageTag("es-MX"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLanguageTag("en-US"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTag(""))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTag(null))

        assertEquals(LockTimeoutOption.THIRTY_SECONDS, LockTimeoutOption.fromSeconds(30))
        assertEquals(LockTimeoutOption.IMMEDIATE, LockTimeoutOption.fromSeconds(-99))
    }
}

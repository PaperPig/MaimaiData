package com.paperpig.maimaidata.shared.finaletodx

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FinaleToDxCalculatorTest {
    @Test
    fun emptyInputsReturnNoJudgmentsAndClearResult() {
        val state = FinaleToDxUiState()
            .onJudgmentChanged(FinaleNoteType.TAP, FinaleJudgmentType.PERFECT, "1")
            .calculate()
        assertEquals("100.0000%", state.formattedResultOrNull())

        val cleared = state
            .onJudgmentChanged(FinaleNoteType.TAP, FinaleJudgmentType.PERFECT, "")
            .calculate()
        assertNull(cleared.result)
        assertNull(cleared.formattedResultOrNull())
        assertTrue(cleared.noJudgmentsError)
        assertFalse(cleared.invalidBreakScoreError)
    }

    @Test
    fun tapPerfectOnlyHasNoBreakBonus() {
        val result = FinaleToDxCalculator.calculate(
            judgments = FinaleJudgments(tapPerfect = 1),
            breakScore = 0
        )
        val exact = assertIs<FinaleCalculationResult.Exact>(result)
        assertEquals("100.0000%", FinaleToDxCalculator.formatAchievement(exact.achievement))
    }

    @Test
    fun breakPerfectOnlyReturnsRange() {
        val result = FinaleToDxCalculator.calculate(
            judgments = FinaleJudgments(breakPerfect = 1),
            breakScore = 0
        )
        val range = assertIs<FinaleCalculationResult.Range>(result)
        assertEquals(
            "100.5000% – 101.0000%",
            FinaleToDxCalculator.formatAchievementRange(range.minAchievement, range.maxAchievement)
        )
    }

    @Test
    fun breakPerfectWithValidExactBreakScores() {
        val mid = assertIs<FinaleCalculationResult.Exact>(
            FinaleToDxCalculator.calculate(FinaleJudgments(breakPerfect = 1), breakScore = 2550)
        )
        assertEquals("100.7500%", FinaleToDxCalculator.formatAchievement(mid.achievement))

        val minAllowed = assertIs<FinaleCalculationResult.Exact>(
            FinaleToDxCalculator.calculate(FinaleJudgments(breakPerfect = 1), breakScore = 2500)
        )
        assertEquals("100.5000%", FinaleToDxCalculator.formatAchievement(minAllowed.achievement))

        val maxAllowed = assertIs<FinaleCalculationResult.Exact>(
            FinaleToDxCalculator.calculate(FinaleJudgments(breakPerfect = 1), breakScore = 2600)
        )
        assertEquals("101.0000%", FinaleToDxCalculator.formatAchievement(maxAllowed.achievement))
    }

    @Test
    fun invalidBreakScoreErrorsAndClearsPreviousResult() {
        val valid = FinaleToDxUiState()
            .onJudgmentChanged(FinaleNoteType.BREAK, FinaleJudgmentType.PERFECT, "1")
            .onBreakScoreChanged("2550")
            .calculate()
        assertEquals("100.7500%", valid.formattedResultOrNull())

        val tooLow = valid.onBreakScoreChanged("2499").calculate()
        assertNull(tooLow.result)
        assertNull(tooLow.formattedResultOrNull())
        assertTrue(tooLow.invalidBreakScoreError)

        val tooHigh = valid.onBreakScoreChanged("2601").calculate()
        assertNull(tooHigh.result)
        assertTrue(tooHigh.invalidBreakScoreError)

        val mixedWithBreakGreat = FinaleToDxCalculator.calculate(
            judgments = FinaleJudgments(
                tapPerfect = 10,
                breakPerfect = 1,
                breakGreat = 1
            ),
            breakScore = 2550
        )
        assertEquals(FinaleCalculationResult.InvalidBreakScore, mixedWithBreakGreat)
    }

    @Test
    fun breakWithAllFourJudgmentsMatchesExpectedRange() {
        val result = FinaleToDxCalculator.calculate(
            judgments = FinaleJudgments(
                breakPerfect = 1,
                breakGreat = 1,
                breakGood = 1,
                breakMiss = 1
            ),
            breakScore = 0
        )
        val range = assertIs<FinaleCalculationResult.Range>(result)
        assertEquals(
            "47.8000% – 55.4250%",
            FinaleToDxCalculator.formatAchievementRange(range.minAchievement, range.maxAchievement)
        )
    }

    @Test
    fun sanitizesNonDigitsLimitsLengthAndClearsErrorsOnEdit() {
        assertEquals("1234567", sanitizeNumericInput("1a2b3-4 5.6789"))

        val noJudgments = FinaleToDxUiState().calculate()
        assertTrue(noJudgments.noJudgmentsError)
        val afterJudgmentEdit = noJudgments.onJudgmentChanged(
            FinaleNoteType.HOLD,
            FinaleJudgmentType.GOOD,
            "a2b"
        )
        assertEquals("2", afterJudgmentEdit.getJudgmentInput(FinaleNoteType.HOLD, FinaleJudgmentType.GOOD))
        assertFalse(afterJudgmentEdit.noJudgmentsError)

        val invalidBreak = FinaleToDxUiState()
            .onJudgmentChanged(FinaleNoteType.BREAK, FinaleJudgmentType.PERFECT, "1")
            .onBreakScoreChanged("2499")
            .calculate()
        assertTrue(invalidBreak.invalidBreakScoreError)
        val afterBreakEdit = invalidBreak.onBreakScoreChanged("2550x")
        assertEquals("2550", afterBreakEdit.breakScoreInput)
        assertFalse(afterBreakEdit.invalidBreakScoreError)
    }
}

package com.paperpig.maimaidata.shared.judgment

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DxJudgmentLossTest {
    @Test
    fun zeroTotalsOrMissingNoteTypeReturnNull() {
        val allZero = DxJudgmentLoss(listOf(0, 0, 0, 0, 0))
        assertEquals(0L, allZero.weightedTotal)
        for (note in DxNoteType.entries) {
            for (judgment in DxOrdinaryJudgment.entries) {
                assertNull(allZero.ordinary(note, judgment))
                assertNull(allZero.ordinaryFormatted(note, judgment))
            }
        }
        for (judgment in DxBreakJudgment.entries) {
            assertNull(allZero.breakLoss(judgment))
            assertNull(allZero.breakLossFormatted(judgment))
        }

        val noTouchOrBreak = DxJudgmentLoss(listOf(10, 0, 0, 0, 0))
        assertEquals(10L, noTouchOrBreak.weightedTotal)
        assertEquals("2%", noTouchOrBreak.ordinaryFormatted(DxNoteType.TAP, DxOrdinaryJudgment.GREAT))
        assertEquals("5%", noTouchOrBreak.ordinaryFormatted(DxNoteType.TAP, DxOrdinaryJudgment.GOOD))
        assertEquals("10%", noTouchOrBreak.ordinaryFormatted(DxNoteType.TAP, DxOrdinaryJudgment.MISS))
        assertNull(noTouchOrBreak.ordinaryFormatted(DxNoteType.TOUCH, DxOrdinaryJudgment.GREAT))
        assertNull(noTouchOrBreak.breakLossFormatted(DxBreakJudgment.DOWN_50))
        assertNull(noTouchOrBreak.breakLossFormatted(DxBreakJudgment.MISS))
    }

    @Test
    fun ordinaryAndBreakLossesMatchExactRationalTruncation() {
        // weightedTotal = 100*1 + 10*2 + 5*3 + 20*1 + 9*5 = 100 + 20 + 15 + 20 + 45 = 200
        val loss = DxJudgmentLoss(listOf(100, 10, 5, 20, 9))
        assertEquals(200L, loss.weightedTotal)

        assertEquals("0.1%", loss.ordinaryFormatted(DxNoteType.TAP, DxOrdinaryJudgment.GREAT))
        assertEquals("0.25%", loss.ordinaryFormatted(DxNoteType.TAP, DxOrdinaryJudgment.GOOD))
        assertEquals("0.5%", loss.ordinaryFormatted(DxNoteType.TAP, DxOrdinaryJudgment.MISS))

        assertEquals("0.2%", loss.ordinaryFormatted(DxNoteType.HOLD, DxOrdinaryJudgment.GREAT))
        assertEquals("0.5%", loss.ordinaryFormatted(DxNoteType.HOLD, DxOrdinaryJudgment.GOOD))
        assertEquals("1%", loss.ordinaryFormatted(DxNoteType.HOLD, DxOrdinaryJudgment.MISS))

        assertEquals("0.3%", loss.ordinaryFormatted(DxNoteType.SLIDE, DxOrdinaryJudgment.GREAT))
        assertEquals("0.75%", loss.ordinaryFormatted(DxNoteType.SLIDE, DxOrdinaryJudgment.GOOD))
        assertEquals("1.5%", loss.ordinaryFormatted(DxNoteType.SLIDE, DxOrdinaryJudgment.MISS))

        assertEquals("0.1%", loss.ordinaryFormatted(DxNoteType.TOUCH, DxOrdinaryJudgment.GREAT))

        // DOWN_50: 0 + 5 / (2000 * 9) = 0.00027777... -> 0.02777%
        assertEquals("0.02777%", loss.breakLossFormatted(DxBreakJudgment.DOWN_50))
        // DOWN_100: 0 + 10 / (2000 * 9) = 0.00055555... -> 0.05555%
        assertEquals("0.05555%", loss.breakLossFormatted(DxBreakJudgment.DOWN_100))
        // GREAT_2000: 10/(10*200)*100% + 12/(2000*9)*100% = 0.5% + 0.066666...% = 0.566666...% -> 0.56666%
        assertEquals("0.56666%", loss.breakLossFormatted(DxBreakJudgment.GREAT_2000))
        // GREAT_1500: 20/2000*100% + 0.066666...% = 1% + 0.066666...% -> 1.06666%
        assertEquals("1.06666%", loss.breakLossFormatted(DxBreakJudgment.GREAT_1500))
        // GREAT_1250: 25/2000*100% + 0.066666...% = 1.25% + 0.066666...% -> 1.31666%
        assertEquals("1.31666%", loss.breakLossFormatted(DxBreakJudgment.GREAT_1250))
        // GOOD: 30/2000*100% + 14/(2000*9)*100% = 1.5% + 0.077777...% -> 1.57777%
        assertEquals("1.57777%", loss.breakLossFormatted(DxBreakJudgment.GOOD))
        // MISS: 50/2000*100% + 20/(2000*9)*100% = 2.5% + 0.111111...% -> 2.61111%
        assertEquals("2.61111%", loss.breakLossFormatted(DxBreakJudgment.MISS))
    }

    @Test
    fun carryAcrossTermsWithoutRoundingUp() {
        // weightedTotal = 3 + 5*3 = 18; breakTotal = 3.
        // GREAT_2000: 100/18% + 0.2% = 5.555555...% + 0.2% -> 5.75555%
        // MISS: 500/18% + 1/3% = 27.777777...% + 0.333333...% -> 28.11111%
        val loss = DxJudgmentLoss(listOf(3, 0, 0, 0, 3))
        assertEquals("5.75555%", loss.breakLossFormatted(DxBreakJudgment.GREAT_2000))
        assertEquals("28.11111%", loss.breakLossFormatted(DxBreakJudgment.MISS))

        // Exact carry case: weightedTotal = 7*1 + 7*5 = 42, breakTotal = 7.
        // DOWN_100: 0 + 10/(2000*7) = 0.071428...%
        // Check double values are strictly positive and consistent with rational formatter.
        val loss7 = DxJudgmentLoss(listOf(7, 0, 0, 0, 7))
        assertEquals("0.07142%", loss7.breakLossFormatted(DxBreakJudgment.DOWN_100))
        assertEquals(0.0007142857142857143, loss7.breakLoss(DxBreakJudgment.DOWN_100)!!, 1e-12)
        // Exact sum to 1% with non-zero remainders:
        // weightedTotal = 3 + 20 = 23? Easier: weightedTotal = 15 (10 tap + 1 break), breakTotal = 1.
        // MISS = 50/(10*15)*100% + 20/(2000*1)*100% = 33.333333...% + 1% = 34.333333...%
        val loss1 = DxJudgmentLoss(listOf(10, 0, 0, 0, 1))
        assertEquals("34.33333%", loss1.breakLossFormatted(DxBreakJudgment.MISS))
        // Exact integer carry: weightedTotal = 100000, breakTotal = 1 -> 1% bonus, no carry needed.
        // Choose weightedTotal = 1000000? Use weightedTotal = 1500000 with huge counts to check no overflow.
        val large = DxJudgmentLoss(listOf(1_000_000_000, 0, 0, 0, 1_000_000_000))
        assertTrue(large.weightedTotal == 6_000_000_000L)
        assertEquals("0%", large.ordinaryFormatted(DxNoteType.TAP, DxOrdinaryJudgment.GREAT))
        assertEquals("0%", large.breakLossFormatted(DxBreakJudgment.MISS))
    }

    @Test
    fun exactTermRemainderCarryAddsOneHundredThousandth() {
        // Choose weightedTotal = 300_000 (299_995 tap + 1 break), breakTotal = 3? Need breakTotal = 3:
        // weightedTotal = 3 * 5 + 299_985 = 300_000.
        // Term 1 for GREAT_2000: 1 * 1_000_000 / 300_000 = 3 rem 100_000 (i.e. 1/3)
        // Term 2 for GREAT_2000: 12 * 5_000 / 3 = 20_000 rem 0
        // Try breakTotal = 3, GREAT_2000 base=10 -> num1 = 10_000_000.
        // Let weightedTotal = 30_000_000? Simpler:
        // For DOWN_50..MISS, num2 = bonusLossTwentieths * 5000.
        // For GREAT_2000 (base=10, bonus=12): num1 = 10_000_000, num2 = 60_000.
        // Pick weightedTotal = 15_000_000 (10_000_000 / 15_000_000 = 2/3), breakTotal = 90_000 (60_000 / 90_000 = 2/3).
        // Sum of remainders = 2/3 + 2/3 = 4/3 >= 1 -> carry = 1!
        val carryLoss = DxJudgmentLoss(listOf(14_550_000, 0, 0, 0, 90_000))
        assertEquals(15_000_000L, carryLoss.weightedTotal)
        // 0.000013333...% = 1.333... in 1e-5% -> rounds down to 0.00001%
        assertEquals("0.00001%", carryLoss.breakLossFormatted(DxBreakJudgment.GREAT_2000))

        // Exact carry producing 1.00000 in 1e-5% unit:
        // num1 = 10_000_000, weightedTotal = 20_000_000 -> 1/2 (0.000005%)
        // num2 = 60_000, breakTotal = 120_000 -> 1/2 (0.000005%)
        // exact sum = 0.00001%
        val exactCarryLoss = DxJudgmentLoss(listOf(19_400_000, 0, 0, 0, 120_000))
        assertEquals(20_000_000L, exactCarryLoss.weightedTotal)
        assertEquals("0.00001%", exactCarryLoss.breakLossFormatted(DxBreakJudgment.GREAT_2000))
    }
}

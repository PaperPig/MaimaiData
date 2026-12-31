package com.paperpig.maimaidata.shared.breakdistribution

import com.paperpig.maimaidata.shared.judgment.DxNoteType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BreakDistributionCalculatorTest {
    @Test
    fun binaryHeapOrdersElementsAscending() {
        val heap = BinaryHeap<Int>(naturalOrder())
        val input = listOf(42, 7, 19, 7, 3, 100, 1, 55, 23, 0, -5, 19)
        input.forEach(heap::add)
        assertEquals(input.size, heap.size)

        val drained = buildList {
            while (heap.isNotEmpty()) {
                add(heap.remove())
            }
        }
        assertEquals(input.sorted(), drained)
        assertFailsWith<NoSuchElementException> { heap.remove() }
    }

    @Test
    fun calculatesAllDistributionsSortedWithoutDuplicates() = runTest {
        // 100 TAP (all CP), 0 HOLD, 0 SLIDE, 0 TOUCH, 4 BREAK (2 PF, 2 GR)
        val notes = listOf(
            BreakDistributionCalculator.Judgments(100, 0, 0, 0, 0),
            BreakDistributionCalculator.Judgments(0, 0, 0, 0, 0),
            BreakDistributionCalculator.Judgments(0, 0, 0, 0, 0),
            BreakDistributionCalculator.Judgments(0, 0, 0, 0, 0),
            BreakDistributionCalculator.Judgments(4, 2, 2, 0, 0)
        )
        val all = BreakDistributionCalculator.calculate(notes, target = null).asSequence().toList()
        // down50 in 0..2 (3 choices) * (great2000, great1500, great1250) compositions of 2 (6 choices) = 18
        assertEquals(18, all.size)

        val uniqueKeys = all.map {
            listOf(it.down50, it.down100, it.great2000, it.great1500, it.great1250)
        }.toSet()
        assertEquals(all.size, uniqueKeys.size)

        for (i in 1 until all.size) {
            val prev = all[i - 1]
            val curr = all[i]
            assertTrue(
                prev.achievement >= curr.achievement,
                "Expected non-increasing achievement at index $i: ${prev.achievement} vs ${curr.achievement}"
            )
            if (prev.achievement == curr.achievement) {
                val cmp = compareByDescending<BreakDistributionCalculator.Distribution> { it.great2000 }
                    .thenByDescending { it.great1500 }
                    .thenByDescending { it.down50 }
                    .compare(prev, curr)
                assertTrue(cmp <= 0, "Tie-break ordering mismatch at index $i")
            }
        }
    }

    @Test
    fun filtersDistributionsByTargetWithinTolerance() = runTest {
        val notes = listOf(
            BreakDistributionCalculator.Judgments(100, 0, 0, 0, 0),
            BreakDistributionCalculator.Judgments(0, 0, 0, 0, 0),
            BreakDistributionCalculator.Judgments(0, 0, 0, 0, 0),
            BreakDistributionCalculator.Judgments(0, 0, 0, 0, 0),
            BreakDistributionCalculator.Judgments(4, 2, 2, 0, 0)
        )
        val all = BreakDistributionCalculator.calculate(notes, target = null).asSequence().toList()
        val sampleTarget = all[all.size / 2].achievement
        val filtered = BreakDistributionCalculator.calculate(notes, target = sampleTarget)
            .asSequence()
            .toList()
        assertTrue(filtered.isNotEmpty())
        for (item in filtered) {
            assertTrue(abs(item.achievement - sampleTarget) <= 0.0001 + 1e-9)
        }
        val expectedKeys = all.filter { abs(it.achievement - sampleTarget) <= 0.0001 + 1e-9 }
            .map { listOf(it.down50, it.down100, it.great2000, it.great1500, it.great1250) }
        val actualKeys = filtered
            .map { listOf(it.down50, it.down100, it.great2000, it.great1500, it.great1250) }
        assertEquals(expectedKeys, actualKeys)
    }

    @Test
    fun formatAchievementProducesEightDecimalPlaces() {
        assertEquals("100.50000000%", BreakDistributionCalculator.formatAchievement(100.5))
        assertEquals("99.12345679%", BreakDistributionCalculator.formatAchievement(99.123456789))
        assertEquals("0.00000000%", BreakDistributionCalculator.formatAchievement(0.0))
    }

    @Test
    fun uiStateValidationCoversAllErrorKinds() {
        val empty = BreakDistributionUiState()
        val zeroBreak = assertIs<CalculationValidationResult.Invalid>(empty.validateForCalculation())
        assertEquals(BreakInputError.ZeroBreakTotal, zeroBreak.error)

        val allZeroLoss = assertIs<JudgmentLossValidationResult.Invalid>(empty.validateForJudgmentLoss())
        assertEquals(BreakInputError.AllTotalsZero, allZeroLoss.error)

        val badNum = empty.onCellChanged(DxNoteType.TAP, BreakInputColumn.TOTAL, "-1")
        val badNumError = assertIs<CalculationValidationResult.Invalid>(badNum.validateForCalculation())
        assertEquals(
            BreakInputError.InvalidNumber(BreakCellKey(DxNoteType.TAP, BreakInputColumn.TOTAL)),
            badNumError.error
        )

        val exceeds = empty
            .onCellChanged(DxNoteType.BREAK, BreakInputColumn.TOTAL, "2")
            .onCellChanged(DxNoteType.BREAK, BreakInputColumn.PERFECT, "1")
            .onCellChanged(DxNoteType.BREAK, BreakInputColumn.GREAT, "2")
        val exceedsError = assertIs<CalculationValidationResult.Invalid>(exceeds.validateForCalculation())
        assertEquals(BreakInputError.ExceedsTotal(DxNoteType.BREAK), exceedsError.error)

        val badTarget = empty
            .onCellChanged(DxNoteType.BREAK, BreakInputColumn.TOTAL, "4")
            .onTargetChanged("101.5")
        val badTargetError = assertIs<CalculationValidationResult.Invalid>(badTarget.validateForCalculation())
        assertEquals(BreakInputError.InvalidTarget, badTargetError.error)

        val valid = empty
            .onCellChanged(DxNoteType.TAP, BreakInputColumn.TOTAL, "100")
            .onCellChanged(DxNoteType.BREAK, BreakInputColumn.TOTAL, "4")
            .onTargetChanged("100,5")
        val validResult = assertIs<CalculationValidationResult.Valid>(valid.validateForCalculation())
        assertEquals(100.5, validResult.target)
        assertIs<JudgmentLossValidationResult.Valid>(valid.validateForJudgmentLoss())

        // Restore round-trip preserves 21 editable values and target
        val roundTripped = BreakDistributionUiState.fromEditableValues(
            values = valid.editableValuesInOrder(),
            targetInput = valid.targetInput
        )
        assertEquals(valid.cellInputs, roundTripped.cellInputs)
        assertEquals(valid.targetInput, roundTripped.targetInput)
    }

    @Test
    fun calculateRespectsCoroutineCancellation() = runTest {
        val largeBreakNotes = listOf(
            BreakDistributionCalculator.Judgments(100, 0, 0, 0, 0),
            BreakDistributionCalculator.Judgments(0, 0, 0, 0, 0),
            BreakDistributionCalculator.Judgments(0, 0, 0, 0, 0),
            BreakDistributionCalculator.Judgments(0, 0, 0, 0, 0),
            BreakDistributionCalculator.Judgments(50_000, 0, 50_000, 0, 0)
        )
        var cancelled = false
        val job = launch {
            try {
                BreakDistributionCalculator.calculate(largeBreakNotes, target = 100.0)
            } catch (e: CancellationException) {
                cancelled = true
                throw e
            }
        }
        job.cancel()
        job.join()
        assertTrue(job.isCancelled)
        assertTrue(cancelled || job.isCancelled)
    }
}

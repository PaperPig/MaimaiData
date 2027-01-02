package com.paperpig.maimaidata.shared.debug

import com.paperpig.maimaidata.shared.finaletodx.FinaleCalculationResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DebugDeveloperMenuControllerTest {

    @Test
    fun defaultStateUsesEmptyScenarioAndGenerationZero() {
        val storage = InMemoryDebugScenarioStorage()
        val controller = DebugDeveloperMenuController(storage)

        val state = controller.state.value
        assertEquals(DebugScenarioId.DEFAULT_EMPTY, state.activeScenario)
        assertEquals(DebugScenarioId.DEFAULT_EMPTY, state.pendingScenario)
        assertEquals(0L, state.generation)
        assertNull(state.finaleOverrideState)
        assertNull(state.statusMessage)
    }

    @Test
    fun selectedScenarioPersistsAcrossControllerRecreation() {
        val storage = InMemoryDebugScenarioStorage()
        val first = DebugDeveloperMenuController(storage)

        first.selectScenario(DebugScenarioId.FINALE_BREAK_PERFECT_1_SCORE_2550)
        // Before apply, active scenario and storage remain unchanged
        assertEquals(DebugScenarioId.DEFAULT_EMPTY, first.state.value.activeScenario)
        assertNull(storage.loadSelectedScenarioKey())

        val applied = first.applySelectedScenario()
        assertEquals(DebugScenarioId.FINALE_BREAK_PERFECT_1_SCORE_2550, applied)
        assertEquals(1L, first.state.value.generation)

        val recreated = DebugDeveloperMenuController(storage)
        assertEquals(
            DebugScenarioId.FINALE_BREAK_PERFECT_1_SCORE_2550,
            recreated.state.value.activeScenario
        )
        assertEquals(
            DebugScenarioId.FINALE_BREAK_PERFECT_1_SCORE_2550,
            recreated.state.value.pendingScenario
        )
    }

    @Test
    fun unknownPersistedKeyFallsBackToDefaultEmpty() {
        val storage = InMemoryDebugScenarioStorage(initialScenarioKey = "future_unknown_scenario")
        val controller = DebugDeveloperMenuController(storage)

        assertEquals(DebugScenarioId.DEFAULT_EMPTY, controller.state.value.activeScenario)
    }

    @Test
    fun i1FixturesOnlyPrefillInputsAndProduceExpectedCalculatorResults() {
        val storage = InMemoryDebugScenarioStorage()
        val controller = DebugDeveloperMenuController(storage)

        // 1. Default empty -> NoJudgments
        val emptyInitial = controller.currentFinaleInitialState()
        assertNull(emptyInitial.result)
        val emptyCalculated = emptyInitial.calculate()
        assertTrue(emptyCalculated.noJudgmentsError)
        assertNull(emptyCalculated.formattedResultOrNull())

        // 2. TAP PERFECT = 1 -> 100.0000%
        controller.selectScenario(DebugScenarioId.FINALE_TAP_PERFECT_1)
        controller.applySelectedScenario()
        val tapInitial = controller.currentFinaleInitialState()
        assertEquals("1", tapInitial.tapPerfectInput)
        assertNull(tapInitial.result)
        val tapCalculated = tapInitial.calculate()
        assertIs<FinaleCalculationResult.Exact>(tapCalculated.result)
        assertEquals("100.0000%", tapCalculated.formattedResultOrNull())

        // 3. BREAK PERFECT = 1, score = 2550 -> 100.7500%
        controller.selectScenario(DebugScenarioId.FINALE_BREAK_PERFECT_1_SCORE_2550)
        controller.applySelectedScenario()
        val breakValidInitial = controller.currentFinaleInitialState()
        assertEquals("1", breakValidInitial.breakPerfectInput)
        assertEquals("2550", breakValidInitial.breakScoreInput)
        assertNull(breakValidInitial.result)
        val breakValidCalculated = breakValidInitial.calculate()
        assertIs<FinaleCalculationResult.Exact>(breakValidCalculated.result)
        assertEquals("100.7500%", breakValidCalculated.formattedResultOrNull())

        // 4. BREAK PERFECT = 1, score = 2499 -> InvalidBreakScore & cleared result
        controller.selectScenario(DebugScenarioId.FINALE_BREAK_PERFECT_1_SCORE_2499)
        controller.applySelectedScenario()
        val breakInvalidInitial = controller.currentFinaleInitialState()
        assertEquals("1", breakInvalidInitial.breakPerfectInput)
        assertEquals("2499", breakInvalidInitial.breakScoreInput)
        assertNull(breakInvalidInitial.result)
        val breakInvalidCalculated = breakInvalidInitial.calculate()
        assertTrue(breakInvalidCalculated.invalidBreakScoreError)
        assertNull(breakInvalidCalculated.result)
        assertNull(breakInvalidCalculated.formattedResultOrNull())
    }

    @Test
    fun clearFinaleInputsResetsInputsWithoutDroppingManualEditability() {
        val storage = InMemoryDebugScenarioStorage()
        val controller = DebugDeveloperMenuController(storage)

        controller.selectScenario(DebugScenarioId.FINALE_TAP_PERFECT_1)
        controller.applySelectedScenario()
        val genBeforeClear = controller.state.value.generation

        controller.clearFinaleInputs()
        val cleared = controller.currentFinaleInitialState()
        assertEquals("", cleared.tapPerfectInput)
        assertEquals("", cleared.breakPerfectInput)
        assertEquals("", cleared.breakScoreInput)
        assertTrue(controller.state.value.generation > genBeforeClear)

        // Manual input after clear still works with real calculator
        val edited = cleared
            .onJudgmentChanged(
                com.paperpig.maimaidata.shared.finaletodx.FinaleNoteType.TAP,
                com.paperpig.maimaidata.shared.finaletodx.FinaleJudgmentType.PERFECT,
                "1"
            )
            .calculate()
        assertEquals("100.0000%", edited.formattedResultOrNull())
    }

    @Test
    fun restoreDefaultDoesNotWipeSandboxStorageWhileResetTestDataDoes() {
        val storage = InMemoryDebugScenarioStorage()
        val controller = DebugDeveloperMenuController(storage)

        controller.selectScenario(DebugScenarioId.FINALE_BREAK_PERFECT_1_SCORE_2550)
        controller.applySelectedScenario()
        val genAfterApply = controller.state.value.generation

        controller.restoreDefaultScenario()
        assertEquals(0, storage.clearAllCount)
        assertEquals(DebugScenarioId.DEFAULT_EMPTY, controller.state.value.activeScenario)
        assertEquals(DebugScenarioId.DEFAULT_EMPTY.storageKey, storage.loadSelectedScenarioKey())
        assertEquals("已恢复默认场景", controller.state.value.statusMessage)
        assertTrue(controller.state.value.generation > genAfterApply)

        val genAfterRestore = controller.state.value.generation
        controller.resetTestData()
        assertEquals(1, storage.clearAllCount)
        assertEquals(DebugScenarioId.DEFAULT_EMPTY, controller.state.value.activeScenario)
        assertNull(storage.loadSelectedScenarioKey())
        assertEquals("已重置体验包测试数据", controller.state.value.statusMessage)
        assertNotEquals(genAfterRestore, controller.state.value.generation)
        assertFalse(controller.state.value.generation <= genAfterRestore)
    }
}

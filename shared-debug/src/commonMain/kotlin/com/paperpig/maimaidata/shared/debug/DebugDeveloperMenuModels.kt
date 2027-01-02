package com.paperpig.maimaidata.shared.debug

import com.paperpig.maimaidata.shared.finaletodx.FinaleToDxUiState

data class DebugBuildMetadata(
    val appVersion: String,
    val commitSha: String,
    val dataSourceLabel: String = "脱敏样本（仅本地体验包）"
)

enum class DebugScenarioId(val storageKey: String) {
    DEFAULT_EMPTY("default_empty"),
    FINALE_TAP_PERFECT_1("finale_tap_perfect_1"),
    FINALE_BREAK_PERFECT_1_SCORE_2550("finale_break_perfect_1_score_2550"),
    FINALE_BREAK_PERFECT_1_SCORE_2499("finale_break_perfect_1_score_2499");

    companion object {
        fun fromStorageKey(key: String?): DebugScenarioId =
            entries.firstOrNull { it.storageKey == key } ?: DEFAULT_EMPTY
    }
}

data class DebugScenarioSpec(
    val id: DebugScenarioId,
    val title: String,
    val description: String,
    val expectedHint: String
)

/**
 * Shared I1 debug fixtures for Android Debug and iOS Debug experience builds.
 * Fixtures only pre-fill inputs; results are always computed by the real calculator.
 */
object DebugFixtures {
    val i1Scenarios: List<DebugScenarioSpec> = listOf(
        DebugScenarioSpec(
            id = DebugScenarioId.DEFAULT_EMPTY,
            title = "FiNALE 空表（默认）",
            description = "清空所有判定与绝赞总分输入。",
            expectedHint = "直接点击计算应提示“请至少填写一项判定次数”，结果保持“—”。"
        ),
        DebugScenarioSpec(
            id = DebugScenarioId.FINALE_TAP_PERFECT_1,
            title = "FiNALE：TAP PERFECT = 1",
            description = "仅预填 TAP PERFECT = 1。",
            expectedHint = "点击计算应得到 100.0000%。"
        ),
        DebugScenarioSpec(
            id = DebugScenarioId.FINALE_BREAK_PERFECT_1_SCORE_2550,
            title = "FiNALE：BREAK PERFECT = 1（总分 2550）",
            description = "预填 BREAK PERFECT = 1，绝赞总分 = 2550。",
            expectedHint = "点击计算应得到 100.7500%。"
        ),
        DebugScenarioSpec(
            id = DebugScenarioId.FINALE_BREAK_PERFECT_1_SCORE_2499,
            title = "FiNALE：BREAK PERFECT = 1（总分 2499）",
            description = "预填 BREAK PERFECT = 1，非法绝赞总分 = 2499。",
            expectedHint = "点击计算应报错“请检查绝赞总分和 BREAK 判定次数”并清除旧结果。"
        )
    )

    fun specOf(id: DebugScenarioId): DebugScenarioSpec =
        i1Scenarios.first { it.id == id }

    fun finaleInitialState(scenarioId: DebugScenarioId): FinaleToDxUiState = when (scenarioId) {
        DebugScenarioId.DEFAULT_EMPTY -> FinaleToDxUiState()
        DebugScenarioId.FINALE_TAP_PERFECT_1 -> FinaleToDxUiState(
            tapPerfectInput = "1"
        )

        DebugScenarioId.FINALE_BREAK_PERFECT_1_SCORE_2550 -> FinaleToDxUiState(
            breakPerfectInput = "1",
            breakScoreInput = "2550"
        )

        DebugScenarioId.FINALE_BREAK_PERFECT_1_SCORE_2499 -> FinaleToDxUiState(
            breakPerfectInput = "1",
            breakScoreInput = "2499"
        )
    }
}

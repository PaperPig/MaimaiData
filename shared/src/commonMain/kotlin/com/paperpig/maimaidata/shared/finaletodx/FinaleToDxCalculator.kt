package com.paperpig.maimaidata.shared.finaletodx

import kotlin.math.abs
import kotlin.math.round

enum class FinaleNoteType {
    TAP,
    HOLD,
    SLIDE,
    BREAK
}

enum class FinaleJudgmentType {
    PERFECT,
    GREAT,
    GOOD,
    MISS
}

data class FinaleJudgments(
    val tapPerfect: Int = 0,
    val tapGreat: Int = 0,
    val tapGood: Int = 0,
    val tapMiss: Int = 0,
    val holdPerfect: Int = 0,
    val holdGreat: Int = 0,
    val holdGood: Int = 0,
    val holdMiss: Int = 0,
    val slidePerfect: Int = 0,
    val slideGreat: Int = 0,
    val slideGood: Int = 0,
    val slideMiss: Int = 0,
    val breakPerfect: Int = 0,
    val breakGreat: Int = 0,
    val breakGood: Int = 0,
    val breakMiss: Int = 0
)

sealed interface FinaleCalculationResult {
    data class Exact(val achievement: Double) : FinaleCalculationResult
    data class Range(val minAchievement: Double, val maxAchievement: Double) : FinaleCalculationResult
    data object NoJudgments : FinaleCalculationResult
    data object InvalidBreakScore : FinaleCalculationResult
}

object FinaleToDxCalculator {
    fun calculate(judgments: FinaleJudgments, breakScore: Int): FinaleCalculationResult {
        val tapCount = judgments.tapPerfect.toLong() +
            judgments.tapGreat.toLong() +
            judgments.tapGood.toLong() +
            judgments.tapMiss.toLong()
        val holdCount = judgments.holdPerfect.toLong() +
            judgments.holdGreat.toLong() +
            judgments.holdGood.toLong() +
            judgments.holdMiss.toLong()
        val slideCount = judgments.slidePerfect.toLong() +
            judgments.slideGreat.toLong() +
            judgments.slideGood.toLong() +
            judgments.slideMiss.toLong()
        val breakCount = judgments.breakPerfect.toLong() +
            judgments.breakGreat.toLong() +
            judgments.breakGood.toLong() +
            judgments.breakMiss.toLong()

        val dxTotalScore = tapCount * 10L + holdCount * 20L + slideCount * 30L + breakCount * 50L
        if (dxTotalScore == 0L) {
            return FinaleCalculationResult.NoJudgments
        }

        val dxPlayMaxScore = judgments.tapPerfect * 10L +
            judgments.tapGreat * 8L +
            judgments.tapGood * 5L +
            judgments.holdPerfect * 20L +
            judgments.holdGreat * 16L +
            judgments.holdGood * 10L +
            judgments.slidePerfect * 30L +
            judgments.slideGreat * 24L +
            judgments.slideGood * 15L +
            judgments.breakPerfect * 50L +
            judgments.breakGreat * 40L +
            judgments.breakGood * 20L

        val dxPlayMinScore = judgments.tapPerfect * 10L +
            judgments.tapGreat * 8L +
            judgments.tapGood * 5L +
            judgments.holdPerfect * 20L +
            judgments.holdGreat * 16L +
            judgments.holdGood * 10L +
            judgments.slidePerfect * 30L +
            judgments.slideGreat * 24L +
            judgments.slideGood * 15L +
            judgments.breakPerfect * 50L +
            judgments.breakGreat * 25L +
            judgments.breakGood * 20L

        if (breakScore == 0) {
            if (breakCount == 0L) {
                return FinaleCalculationResult.Exact(dxPlayMaxScore.toDouble() / dxTotalScore * 100.0)
            }
            val dxMaxScore = dxPlayMaxScore.toDouble() / dxTotalScore * 100.0 +
                judgments.breakPerfect.toDouble() / breakCount * 1.0 +
                judgments.breakGreat.toDouble() / breakCount * 0.4 +
                judgments.breakGood.toDouble() / breakCount * 0.3
            val dxMinScore = dxPlayMinScore.toDouble() / dxTotalScore * 100.0 +
                judgments.breakPerfect.toDouble() / breakCount * 0.5 +
                judgments.breakGreat.toDouble() / breakCount * 0.4 +
                judgments.breakGood.toDouble() / breakCount * 0.3
            return FinaleCalculationResult.Range(
                minAchievement = dxMinScore,
                maxAchievement = dxMaxScore
            )
        }

        val breakScoreLong = breakScore.toLong()
        if (breakScore < 0 ||
            judgments.breakGreat > 0 ||
            judgments.breakGood > 0 ||
            judgments.breakMiss > 0 ||
            judgments.breakPerfect * 2600L < breakScoreLong ||
            judgments.breakPerfect * 2500L > breakScoreLong
        ) {
            return FinaleCalculationResult.InvalidBreakScore
        }

        val dxBreakScore =
            1.0 - 0.25 * (breakCount * 2600L - breakScoreLong).toDouble() / 50.0 / breakCount.toDouble()
        val dxCurrentScore = dxPlayMaxScore.toDouble() / dxTotalScore * 100.0 + dxBreakScore
        return FinaleCalculationResult.Exact(dxCurrentScore)
    }

    fun formatAchievement(value: Double): String {
        val scaled = round(value * 10000.0).toLong()
        val sign = if (scaled < 0L) "-" else ""
        val absScaled = abs(scaled)
        val integerPart = absScaled / 10000L
        val fractionPart = (absScaled % 10000L).toString().padStart(4, '0')
        return "$sign$integerPart.$fractionPart%"
    }

    fun formatAchievementRange(minAchievement: Double, maxAchievement: Double): String =
        "${formatAchievement(minAchievement)} – ${formatAchievement(maxAchievement)}"
}

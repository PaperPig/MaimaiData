package com.paperpig.maimaidata.shared.breakdistribution

import com.paperpig.maimaidata.shared.judgment.DxNoteType
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.round

object BreakDistributionCalculator {
    data class Judgments(
        val total: Int,
        val perfect: Int,
        val great: Int,
        val good: Int,
        val miss: Int
    ) {
        val critical: Long = total.toLong() - perfect - great - good - miss
        val isValid: Boolean =
            total >= 0 && perfect >= 0 && great >= 0 && good >= 0 && miss >= 0 && critical >= 0
    }

    data class Distribution(
        val achievement: Double,
        val down50: Int,
        val down100: Int,
        val great2000: Int,
        val great1500: Int,
        val great1250: Int
    )

    private data class Candidate(
        val great2000: Int,
        val great1500: Int,
        val down50: Int,
        val minimumDown50: Int,
        val achievementAtZeroDown50: Double,
        val achievement: Double
    )

    private val noteWeights = DxNoteType.entries.map { it.weight }
    private const val TARGET_TOLERANCE = 0.0001 + 1e-10
    private const val CANCELLATION_CHECK_MASK = 1023

    /**
     * Notes are ordered TAP, HOLD, SLIDE, TOUCH, BREAK.
     * Results are ordered by achievement descending, then great2000, great1500, down50 descending.
     */
    suspend fun calculate(notes: List<Judgments>, target: Double?): Iterator<Distribution> {
        require(notes.size == noteWeights.size && notes.all(Judgments::isValid))
        require(target == null || (target.isFinite() && target in 0.0..101.0))
        val breaks = notes.last()
        require(breaks.total > 0)

        val maximumBase = notes.zip(noteWeights).sumOf { (judgments, weight) ->
            judgments.total.toLong() * weight
        }
        // Use tenths of a weighted TAP to keep base score sums exact before division.
        val ordinaryLoss = notes.dropLast(1).zip(noteWeights).sumOf { (judgments, weight) ->
            (2L * judgments.great + 5L * judgments.good + 10L * judgments.miss) * weight
        }
        val baseAt1250 = maximumBase * 10 - ordinaryLoss -
            25L * breaks.great - 30L * breaks.good - 50L * breaks.miss
        val bonusAt100Down = (20L * breaks.critical + 10L * breaks.perfect +
            8L * breaks.great + 6L * breaks.good) / (20.0 * breaks.total)
        val perfectScale = 4.0 * breaks.total
        val queue = BinaryHeap(
            compareByDescending<Candidate> { it.achievement }
                .thenByDescending { it.great2000 }
                .thenByDescending { it.great1500 }
                .thenByDescending { it.down50 }
        )

        // For each GREAT split, moving a 100落 to a 50落 increases the score by a fixed amount.
        // Filter that range directly, then merge the score-ordered ranges a page at a time.
        fun startSplit(great2000: Int, great1500: Int) {
            val base = baseAt1250 + 15L * great2000 + 5L * great1500
            val achievement = base * 10.0 / maximumBase + bonusAt100Down
            val minimum = target?.let {
                ceil((it - TARGET_TOLERANCE - achievement) * perfectScale).toInt().coerceAtLeast(0)
            } ?: 0
            val maximum = target?.let {
                floor((it + TARGET_TOLERANCE - achievement) * perfectScale).toInt()
                    .coerceAtMost(breaks.perfect)
            } ?: breaks.perfect
            if (maximum >= minimum) {
                queue.add(
                    Candidate(
                        great2000 = great2000,
                        great1500 = great1500,
                        down50 = maximum,
                        minimumDown50 = minimum,
                        achievementAtZeroDown50 = achievement,
                        achievement = achievement + maximum / perfectScale
                    )
                )
            }
        }

        if (target == null) {
            startSplit(breaks.great, 0)
        } else {
            val context = currentCoroutineContext()
            val startAchievement = baseAt1250 * 10.0 / maximumBase + bonusAt100Down
            val firstPerfectBonus = breaks.perfect / perfectScale
            val step1500 = 50.0 / maximumBase
            for (great2000 in 0..breaks.great) {
                context.ensureActive()
                val atZero1500 = startAchievement + great2000 * step1500 * 3
                if (atZero1500 > target + TARGET_TOLERANCE) break
                val minimum = ceil(
                    (target - TARGET_TOLERANCE - atZero1500 - firstPerfectBonus) / step1500
                ).toInt().coerceAtLeast(0)
                val maximum = floor((target + TARGET_TOLERANCE - atZero1500) / step1500).toInt()
                    .coerceAtMost(breaks.great - great2000)
                var iterations = 0
                for (great1500 in minimum..maximum) {
                    if ((iterations++ and CANCELLATION_CHECK_MASK) == 0) {
                        context.ensureActive()
                    }
                    startSplit(great2000, great1500)
                }
            }
        }

        return iterator {
            while (queue.isNotEmpty()) {
                val candidate = queue.remove()
                yield(
                    Distribution(
                        achievement = candidate.achievement,
                        down50 = candidate.down50,
                        down100 = breaks.perfect - candidate.down50,
                        great2000 = candidate.great2000,
                        great1500 = candidate.great1500,
                        great1250 = breaks.great - candidate.great2000 - candidate.great1500
                    )
                )
                // With no target, expose the next lower splits only as their best result is visited.
                if (target == null && candidate.down50 == breaks.perfect) {
                    if (candidate.great1500 > 0) {
                        startSplit(candidate.great2000, candidate.great1500 - 1)
                    }
                    if (candidate.great2000 > 0 && candidate.great1500 == breaks.great - candidate.great2000) {
                        startSplit(candidate.great2000 - 1, candidate.great1500 + 1)
                    }
                }
                if (candidate.down50 > candidate.minimumDown50) {
                    val down50 = candidate.down50 - 1
                    queue.add(
                        candidate.copy(
                            down50 = down50,
                            achievement = candidate.achievementAtZeroDown50 + down50 / perfectScale
                        )
                    )
                }
            }
        }
    }

    /**
     * Pure Kotlin formatter matching `"%.8f%%"` with deterministic dot decimal separator.
     */
    fun formatAchievement(value: Double): String {
        val scaled = round(value * 100_000_000.0).toLong()
        val sign = if (scaled < 0L) "-" else ""
        val absScaled = abs(scaled)
        val integerPart = absScaled / 100_000_000L
        val fractionPart = (absScaled % 100_000_000L).toString().padStart(8, '0')
        return "$sign$integerPart.$fractionPart%"
    }
}

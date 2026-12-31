package com.paperpig.maimaidata.shared.rating

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RatingCalculatorTest {
    @Test
    fun singleRatingMatchesThresholdsAndApBonus() {
        val level = 14.0
        val expected = listOf(
            "100.5" to 315,
            "100.4999" to 312,
            "100.0" to 302,
            "99.9999" to 299,
            "99.5" to 293,
            "99.0" to 288,
            "98.9999" to 285
        )
        for ((achi, base) in expected) {
            assertEquals(
                base,
                RatingCalculator.calculateSingleRating(level, achi.toDouble(), isAp = false),
                "Failed non-AP for achi=$achi"
            )
            assertEquals(
                base + 1,
                RatingCalculator.calculateSingleRating(level, achi.toDouble(), isAp = true),
                "Failed AP for achi=$achi"
            )
        }

        assertNull(RatingCalculator.calculateSingleRating(null, 100.5))
        assertNull(RatingCalculator.calculateSingleRating(14.0, null))
        assertNull(RatingCalculator.calculateSingleRating(Double.NaN, 100.5))
        assertNull(RatingCalculator.calculateSingleRating(14.0, Double.POSITIVE_INFINITY))
    }

    @Test
    fun uiStateHandlesSingleRatingCommaDecimalsAndMissingInputs() {
        val initial = RatingCalculatorUiState()
        assertEquals("0", initial.singleRatingText)

        val partial = initial.onSongLevelChanged("14,5")
        assertEquals("14.5", partial.songLevelInput)
        assertEquals("0", partial.singleRatingText)

        val complete = partial.onSongAchievementChanged("100,5000")
        assertEquals("100.5000", complete.songAchievementInput)
        assertEquals(
            AchievementRatingCalculator.achievementToRating(145, 1005000).toString(),
            complete.singleRatingText
        )

        val ap = complete.onApChanged(true)
        assertEquals(
            AchievementRatingCalculator.achievementToRating(145, 1005000, isAp = true).toString(),
            ap.singleRatingText
        )

        val cleared = ap.onSongAchievementChanged("")
        assertEquals("0", cleared.singleRatingText)
    }

    @Test
    fun targetRecommendationsMatchOriginalBoundsAndDeduplication() {
        val maxReachable = RatingCalculator.calculateTargetRecommendations(16850)
        assertEquals(1, maxReachable.size)
        val single = maxReachable.single()
        assertEquals(150, single.levelTenths)
        assertEquals("15.0", single.formattedLevel)
        assertEquals(1005000, single.achievementTenThousandths)
        assertEquals("100.5000%", single.formattedAchievement)
        assertEquals(337, single.singleRating)
        assertEquals(16850, single.totalRating)

        val unreachable = RatingCalculator.calculateTargetRecommendations(16900)
        assertTrue(unreachable.isEmpty())

        val typical = RatingCalculator.calculateTargetRecommendations(15000)
        assertTrue(typical.isNotEmpty())
        val uniqueAchievements = typical.map { it.achievementTenThousandths }.toSet()
        assertEquals(typical.size, uniqueAchievements.size)
        val allowedFixed = setOf(800000, 900000, 940000)
        for (item in typical) {
            assertTrue(
                item.achievementTenThousandths in allowedFixed ||
                    item.achievementTenThousandths in 970000..1010000
            )
            assertEquals(item.singleRating * 50, item.totalRating)
            assertEquals(
                AchievementRatingCalculator.achievementToRating(
                    item.levelTenths,
                    item.achievementTenThousandths
                ),
                item.singleRating
            )
        }
    }

    @Test
    fun invalidTargetSetsErrorAndPreservesPreviousResults() {
        val valid = RatingCalculatorUiState()
            .onTargetRatingChanged("15000")
            .calculateTarget()
        assertTrue(valid.hasCalculatedTarget)
        assertFalse(valid.invalidTargetError)
        assertTrue(valid.targetResults.isNotEmpty())

        val invalid = valid
            .onTargetRatingChanged("0")
            .calculateTarget()
        assertTrue(invalid.invalidTargetError)
        assertTrue(invalid.hasCalculatedTarget)
        assertEquals(valid.targetResults, invalid.targetResults)

        val afterEdit = invalid.onTargetRatingChanged("15a0009")
        assertEquals("15000", afterEdit.targetRatingInput)
        assertFalse(afterEdit.invalidTargetError)

        val restored = RatingCalculatorUiState(
            targetRatingInput = valid.targetRatingInput,
            lastCalculatedTarget = valid.lastCalculatedTarget,
            hasCalculatedTarget = valid.hasCalculatedTarget,
            songLevelInput = "15.0",
            songAchievementInput = "100.5",
            isAp = true
        ).rebuildAfterRestore()
        assertEquals(valid.targetResults, restored.targetResults)
        assertEquals("338", restored.singleRatingText)
    }
}

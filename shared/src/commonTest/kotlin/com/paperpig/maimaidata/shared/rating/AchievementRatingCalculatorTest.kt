package com.paperpig.maimaidata.shared.rating

import kotlin.test.Test
import kotlin.test.assertEquals

class AchievementRatingCalculatorTest {
    private fun expectedRating(level: Int, achi: Int, multiplier: Double, isAp: Boolean = false): Int {
        val base = (achi.coerceAtMost(1005000) * level * multiplier / 10000000).toInt()
        return if (isAp && level > 0 && achi > 0) base + 1 else base
    }

    @Test
    fun allMultiplierThresholdsMatchOriginalRules() {
        val level = 140
        val cases = listOf(
            0 to 0.0,
            99999 to 0.0,
            100000 to 1.6,
            199999 to 1.6,
            200000 to 3.2,
            299999 to 3.2,
            300000 to 4.8,
            399999 to 4.8,
            400000 to 6.4,
            499999 to 6.4,
            500000 to 8.0,
            599999 to 8.0,
            600000 to 9.6,
            699999 to 9.6,
            700000 to 11.2,
            749999 to 11.2,
            750000 to 12.0,
            799998 to 12.0,
            799999 to 12.8,
            800000 to 13.6,
            899999 to 13.6,
            900000 to 15.2,
            939999 to 15.2,
            940000 to 16.8,
            969998 to 16.8,
            969999 to 17.6,
            970000 to 20.0,
            979999 to 20.0,
            980000 to 20.3,
            989998 to 20.3,
            989999 to 20.6,
            990000 to 20.8,
            994999 to 20.8,
            995000 to 21.1,
            999998 to 21.1,
            999999 to 21.4,
            1000000 to 21.6,
            1004998 to 21.6,
            1004999 to 22.2,
            1005000 to 22.4,
            1010000 to 22.4
        )
        for ((achi, multiplier) in cases) {
            assertEquals(
                expectedRating(level, achi, multiplier),
                AchievementRatingCalculator.achievementToRating(level, achi),
                "Failed for achi=$achi"
            )
        }
    }

    @Test
    fun capsAchievementAt1005000AndAppliesCircleApBonus() {
        val base1005 = AchievementRatingCalculator.achievementToRating(150, 1005000)
        assertEquals(337, base1005)
        assertEquals(base1005, AchievementRatingCalculator.achievementToRating(150, 1010000))
        assertEquals(338, AchievementRatingCalculator.achievementToRating(150, 1005000, isAp = true))
        assertEquals(338, AchievementRatingCalculator.achievementToRating(150, 1010000, isAp = true))
        assertEquals(0, AchievementRatingCalculator.achievementToRating(0, 1005000, isAp = true))
        assertEquals(0, AchievementRatingCalculator.achievementToRating(150, 0, isAp = true))
        assertEquals(-22, AchievementRatingCalculator.achievementToRating(-10, 1005000, isAp = true))
        assertEquals(0, AchievementRatingCalculator.achievementToRating(150, -1, isAp = true))
    }
}

package com.paperpig.maimaidata.shared.rating

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

data class TargetRatingRecommendation(
    val levelTenths: Int,
    val achievementTenThousandths: Int,
    val singleRating: Int,
    val totalRating: Int
) {
    val formattedLevel: String
        get() = "${levelTenths / 10}.${abs(levelTenths % 10)}"

    val formattedAchievement: String
        get() = formatAchievementTenThousandths(achievementTenThousandths)
}

data class RankCoefficientRow(
    val rank: String,
    val achievement: String,
    val coefficient: String,
    val rate: String
)

private fun formatAchievementTenThousandths(value: Int): String {
    val sign = if (value < 0) "-" else ""
    val absValue = abs(value.toLong())
    val integerPart = absValue / 10_000L
    val fractionPart = (absValue % 10_000L).toString().padStart(4, '0')
    return "$sign$integerPart.$fractionPart%"
}

object RatingCalculator {
    val RANK_COEFFICIENT_ROWS: List<RankCoefficientRow> = listOf(
        RankCoefficientRow("SSS+", "100.5000%", "22.4", "22.512"),
        RankCoefficientRow("SSS", "100.4999%", "22.2", "22.310"),
        RankCoefficientRow("", "100.0000%", "21.6", "21.707-21.600"),
        RankCoefficientRow("SS+", "99.9999%", "21.4", "21.399"),
        RankCoefficientRow("", "99.5000%", "21.1", "21.099-20.994"),
        RankCoefficientRow("SS", "99.0000%", "20.8", "20.695-20.592"),
        RankCoefficientRow("S+", "98.0000%", "20.3", "20.096-19.894"),
        RankCoefficientRow("S", "97.0000%", "20.0", "19.599-19.400")
    )

    fun calculateTargetRecommendations(targetRating: Int): List<TargetRatingRecommendation> {
        if (targetRating <= 0) return emptyList()
        val rating = targetRating / 50
        val minLv = getReachableLevel(rating)
        val map = mutableMapOf<Int, Int>()

        for (i in 150 downTo minLv) {
            when (val reachableAchievement = getReachableAchievement(i, rating)) {
                800000, 900000, 940000,
                in 970000..1010000 -> map[reachableAchievement] = i
            }
        }

        val list = ArrayList<TargetRatingRecommendation>(map.size)
        map.forEach { (achi, level) ->
            val single = AchievementRatingCalculator.achievementToRating(level, achi)
            list.add(
                TargetRatingRecommendation(
                    levelTenths = level,
                    achievementTenThousandths = achi,
                    singleRating = single,
                    totalRating = single * 50
                )
            )
        }
        return list
    }

    fun calculateSingleRating(level: Double?, achievement: Double?, isAp: Boolean = false): Int? {
        if (level == null || achievement == null) return null
        if (!level.isFinite() || !achievement.isFinite()) return null
        val scaledLevel = level * 10.0
        val scaledAchievement = achievement * 10000.0
        if (scaledLevel > Int.MAX_VALUE || scaledLevel < Int.MIN_VALUE) return null
        if (scaledAchievement > Int.MAX_VALUE || scaledAchievement < Int.MIN_VALUE) return null
        return AchievementRatingCalculator.achievementToRating(
            level = scaledLevel.roundToInt(),
            achi = scaledAchievement.roundToInt(),
            isAp = isAp
        )
    }

    private fun getReachableLevel(rating: Int): Int {
        for (i in 10..150) {
            if (rating < AchievementRatingCalculator.achievementToRating(i, 1005000)) {
                return i
            }
        }
        return 0
    }

    private fun getReachableAchievement(level: Int, rating: Int): Int {
        var maxAchi = 1010000
        var minAchi = 0
        var tempAchi: Int

        if (AchievementRatingCalculator.achievementToRating(level, 1005000) < rating) {
            return 1010001
        }
        for (n in 0..20) {
            if (maxAchi - minAchi >= 2) {
                tempAchi = floor((maxAchi.toDouble() + minAchi) / 2).toInt()
                if (AchievementRatingCalculator.achievementToRating(level, tempAchi) < rating) {
                    minAchi = tempAchi
                } else {
                    maxAchi = tempAchi
                }
            }
        }
        return maxAchi
    }
}

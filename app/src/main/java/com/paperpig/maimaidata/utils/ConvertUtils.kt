package com.paperpig.maimaidata.utils

import com.paperpig.maimaidata.shared.rating.AchievementRatingCalculator

object ConvertUtils {
    /**
     * 通过定数、达成率和是否 AP 计算单曲 rating（适配 CiRCLE 规则：AP/AP+ 额外 +1）
     */
    fun achievementToRating(level: Int, achi: Int, isAp: Boolean = false): Int =
        AchievementRatingCalculator.achievementToRating(level, achi, isAp)
}

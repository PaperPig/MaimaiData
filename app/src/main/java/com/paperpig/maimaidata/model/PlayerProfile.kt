package com.paperpig.maimaidata.model

import com.paperpig.maimaidata.shared.profile.PlayerProfile as SharedPlayerProfile
import com.paperpig.maimaidata.shared.profile.PlayerProfileRules
import com.paperpig.maimaidata.shared.profile.PlayerTrophy as SharedPlayerTrophy

/**
 * App 本地的舞萌 DX 玩家个人档案模型（独立于第三方查分器，由本地同步页面解析生成）。
 */
data class PlayerProfile(
    val name: String = "",
    val rating: Int = 0,
    val friendCode: Long = 0L,
    val courseRank: Int = 0,
    val classRank: Int = 0,
    val star: Int = 0,
    val trophy: PlayerTrophy? = null,
    val iconUrl: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

fun PlayerProfile.toSharedModel(): SharedPlayerProfile = SharedPlayerProfile(
    name = name,
    rating = rating,
    friendCode = friendCode,
    courseRank = courseRank,
    classRank = classRank,
    star = star,
    trophy = trophy?.let { SharedPlayerTrophy(name = it.name, color = it.color) },
    iconUrl = iconUrl,
    updatedAt = updatedAt
)

/**
 * 玩家称号信息。
 */
data class PlayerTrophy(
    val name: String = "",
    val color: String? = null
)

/**
 * 玩家展示辅助（段位与友人对战阶级名称映射）。
 */
object PlayerProfileFormatter {
    fun formatCourseRank(courseRank: Int): String = PlayerProfileRules.formatCourseRank(courseRank)

    fun formatClassRank(classRank: Int): String = PlayerProfileRules.formatClassRank(classRank)
}

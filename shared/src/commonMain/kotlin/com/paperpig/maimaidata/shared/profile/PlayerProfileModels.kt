package com.paperpig.maimaidata.shared.profile

data class PlayerProfile(
    val name: String = "",
    val rating: Int = 0,
    val friendCode: Long = 0L,
    val courseRank: Int = 0,
    val classRank: Int = 0,
    val star: Int = 0,
    val trophy: PlayerTrophy? = null,
    val iconUrl: String? = null,
    val updatedAt: Long = 0L
)

data class PlayerTrophy(
    val name: String = "",
    val color: String? = null
)

data class PlayerBadgePalette(
    val fillColorsArgb: List<Long>,
    val strokeColorArgb: Long? = null,
    val textColorArgb: Long
)

data class PlayerProfilePresentation(
    val displayName: String,
    val ratingLabel: String,
    val ratingPalette: PlayerBadgePalette,
    val trophyName: String?,
    val trophyPalette: PlayerBadgePalette?,
    val courseLabel: String,
    val coursePalette: PlayerBadgePalette,
    val classLabel: String,
    val classPalette: PlayerBadgePalette,
    val starLabel: String,
    val iconUrl: String?
)

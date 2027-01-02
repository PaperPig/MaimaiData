package com.paperpig.maimaidata.shared.profile

object PlayerProfileRules {
    fun formatCourseRank(courseRank: Int): String = when (courseRank) {
        0 -> "初学者"
        1 -> "初段"
        2 -> "二段"
        3 -> "三段"
        4 -> "四段"
        5 -> "五段"
        6 -> "六段"
        7 -> "七段"
        8 -> "八段"
        9 -> "九段"
        10 -> "十段"
        11 -> "真传"
        12 -> "真初段"
        13 -> "真二段"
        14 -> "真三段"
        15 -> "真四段"
        16 -> "真五段"
        17 -> "真六段"
        18 -> "真七段"
        19 -> "真八段"
        20 -> "真九段"
        21 -> "真十段"
        22 -> "真皆传"
        23 -> "里皆传"
        else -> "段位 $courseRank"
    }

    fun formatClassRank(classRank: Int): String = when (classRank) {
        in 0..4 -> "B${5 - classRank}"
        in 5..9 -> "A${10 - classRank}"
        in 10..14 -> "S${15 - classRank}"
        in 15..19 -> "SS${20 - classRank}"
        in 20..24 -> "SSS${25 - classRank}"
        25 -> "LEGEND"
        else -> "C$classRank"
    }

    fun formatDisplayName(name: String): String = name.ifBlank { "-" }

    fun formatRatingLabel(rating: Int): String = "DX $rating"

    fun formatStarLabel(star: Int): String = "×$star"

    fun ratingPalette(rating: Int): PlayerBadgePalette {
        val fillColors = when {
            rating < 1000 -> listOf(0xFF64748BL)
            rating in 1000..1999 -> listOf(0xFF3B82F6L)
            rating in 2000..3999 -> listOf(0xFF22C55EL)
            rating in 4000..6999 -> listOf(0xFFF97316L)
            rating in 7000..9999 -> listOf(0xFFEF4444L)
            rating in 10000..11999 -> listOf(0xFF9F51DCL)
            rating in 12000..12999 -> listOf(0xFFB87333L)
            rating in 13000..13999 -> listOf(0xFF78909CL)
            rating in 14000..14499 -> listOf(0xFFD99B00L)
            rating in 14500..14999 -> listOf(0xFFC79E28L, 0xFFE6BA3CL)
            else -> listOf(0xFFFA3582L, 0xFF9F51DCL, 0xFF3B82F6L)
        }
        return PlayerBadgePalette(
            fillColorsArgb = fillColors,
            strokeColorArgb = null,
            textColorArgb = 0xFFFFFFFFL
        )
    }

    fun trophyPalette(trophyColor: String?): PlayerBadgePalette =
        when (trophyColor?.lowercase()) {
            "rainbow" -> PlayerBadgePalette(
                fillColorsArgb = listOf(0xFFFFF0F6L, 0xFFF5EEFFL, 0xFFEEF6FFL),
                strokeColorArgb = 0xFFE6C4EEL,
                textColorArgb = 0xFFB82570L
            )

            "gold" -> PlayerBadgePalette(
                fillColorsArgb = listOf(0xFFFFF8E1L),
                strokeColorArgb = 0xFFF0D478L,
                textColorArgb = 0xFF9A6B00L
            )

            "silver" -> PlayerBadgePalette(
                fillColorsArgb = listOf(0xFFF3F5F8L),
                strokeColorArgb = 0xFFD0D7E0L,
                textColorArgb = 0xFF4A5568L
            )

            "bronze" -> PlayerBadgePalette(
                fillColorsArgb = listOf(0xFFFDF2EAL),
                strokeColorArgb = 0xFFE4BF9FL,
                textColorArgb = 0xFF8C4B1FL
            )

            else -> PlayerBadgePalette(
                fillColorsArgb = listOf(0xFFF7F8FAL),
                strokeColorArgb = 0xFFE6E8ECL,
                textColorArgb = 0xFF333333L
            )
        }

    fun courseRankPalette(courseRank: Int): PlayerBadgePalette = when (courseRank) {
        0 -> PlayerBadgePalette(
            fillColorsArgb = listOf(0xFFFFF6F6L),
            strokeColorArgb = 0xFFFF4D4FL,
            textColorArgb = 0xFFE53935L
        )

        in 1..5 -> PlayerBadgePalette(
            fillColorsArgb = listOf(0xFFFBECE1L),
            strokeColorArgb = 0xFFD9824CL,
            textColorArgb = 0xFF9A481BL
        )

        in 6..11 -> PlayerBadgePalette(
            fillColorsArgb = listOf(0xFFFCE4DCL),
            strokeColorArgb = 0xFFB93B22L,
            textColorArgb = 0xFF9E1C13L
        )

        in 12..16 -> PlayerBadgePalette(
            fillColorsArgb = listOf(0xFFFBE8FFL, 0xFFF0E2FFL),
            strokeColorArgb = 0xFFC840E9L,
            textColorArgb = 0xFF6A1B9AL
        )

        in 17..21 -> PlayerBadgePalette(
            fillColorsArgb = listOf(0xFFFFEAF4L, 0xFFFFF8DCL, 0xFFE8FAFFL),
            strokeColorArgb = 0xFFD65DB1L,
            textColorArgb = 0xFF4A25AAL
        )

        22 -> PlayerBadgePalette(
            fillColorsArgb = listOf(0xFFFFE8F2L, 0xFFFFF3CCL, 0xFFE3F9FFL),
            strokeColorArgb = 0xFFE28A2BL,
            textColorArgb = 0xFF8E1B74L
        )

        23 -> PlayerBadgePalette(
            fillColorsArgb = listOf(0xFFFFF3B0L, 0xFFFFE082L),
            strokeColorArgb = 0xFF9C27B0L,
            textColorArgb = 0xFF880E4FL
        )

        else -> PlayerBadgePalette(
            fillColorsArgb = listOf(0xFFF7F8FAL),
            strokeColorArgb = 0xFFE6E8ECL,
            textColorArgb = 0xFF4A5568L
        )
    }

    fun classRankPalette(classRank: Int): PlayerBadgePalette = when (classRank) {
        in 0..4 -> PlayerBadgePalette(
            fillColorsArgb = listOf(0xFFE8F8ECL),
            strokeColorArgb = 0xFF28A745L,
            textColorArgb = 0xFF167930L
        )

        in 5..9 -> PlayerBadgePalette(
            fillColorsArgb = listOf(0xFFFFECEEL),
            strokeColorArgb = 0xFFE03E4EL,
            textColorArgb = 0xFFB71C2CL
        )

        in 10..14 -> PlayerBadgePalette(
            fillColorsArgb = listOf(0xFFFFF2E0L),
            strokeColorArgb = 0xFFD4801FL,
            textColorArgb = 0xFF8A4B08L
        )

        in 15..19 -> PlayerBadgePalette(
            fillColorsArgb = listOf(0xFFEDF2FAL, 0xFFE1E9F5L),
            strokeColorArgb = 0xFF2B4C8CL,
            textColorArgb = 0xFF1D3566L
        )

        in 20..24 -> PlayerBadgePalette(
            fillColorsArgb = listOf(0xFFFFF6D6L, 0xFFFFE9A3L),
            strokeColorArgb = 0xFFC67C00L,
            textColorArgb = 0xFF8C2323L
        )

        25 -> PlayerBadgePalette(
            fillColorsArgb = listOf(0xFFF6E8FFL, 0xFFFFF2CCL, 0xFFE3F5FFL),
            strokeColorArgb = 0xFF8E24AAL,
            textColorArgb = 0xFF6A1B9AL
        )

        else -> PlayerBadgePalette(
            fillColorsArgb = listOf(0xFFF7F8FAL),
            strokeColorArgb = 0xFFE6E8ECL,
            textColorArgb = 0xFF4A5568L
        )
    }

    fun buildPresentation(profile: PlayerProfile): PlayerProfilePresentation {
        val trophyName = profile.trophy?.name?.takeIf { it.isNotBlank() }
        return PlayerProfilePresentation(
            displayName = formatDisplayName(profile.name),
            ratingLabel = formatRatingLabel(profile.rating),
            ratingPalette = ratingPalette(profile.rating),
            trophyName = trophyName,
            trophyPalette = trophyName?.let { trophyPalette(profile.trophy.color) },
            courseLabel = formatCourseRank(profile.courseRank),
            coursePalette = courseRankPalette(profile.courseRank),
            classLabel = formatClassRank(profile.classRank),
            classPalette = classRankPalette(profile.classRank),
            starLabel = formatStarLabel(profile.star),
            iconUrl = profile.iconUrl?.takeIf { it.isNotBlank() }
        )
    }
}

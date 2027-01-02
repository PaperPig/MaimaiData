package com.paperpig.maimaidata.shared.profile

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PlayerProfileRulesTest {

    @Test
    fun formatCourseRank_coversAllKnownAndFallbackValues() {
        val expected = listOf(
            "初学者", "初段", "二段", "三段", "四段", "五段",
            "六段", "七段", "八段", "九段", "十段", "真传",
            "真初段", "真二段", "真三段", "真四段", "真五段",
            "真六段", "真七段", "真八段", "真九段", "真十段",
            "真皆传", "里皆传"
        )
        expected.forEachIndexed { index, label ->
            assertEquals(label, PlayerProfileRules.formatCourseRank(index))
        }
        assertEquals("段位 -1", PlayerProfileRules.formatCourseRank(-1))
        assertEquals("段位 24", PlayerProfileRules.formatCourseRank(24))
    }

    @Test
    fun formatClassRank_coversAllTiersAndFallback() {
        assertEquals("B5", PlayerProfileRules.formatClassRank(0))
        assertEquals("B1", PlayerProfileRules.formatClassRank(4))
        assertEquals("A5", PlayerProfileRules.formatClassRank(5))
        assertEquals("A1", PlayerProfileRules.formatClassRank(9))
        assertEquals("S5", PlayerProfileRules.formatClassRank(10))
        assertEquals("S1", PlayerProfileRules.formatClassRank(14))
        assertEquals("SS5", PlayerProfileRules.formatClassRank(15))
        assertEquals("SS1", PlayerProfileRules.formatClassRank(19))
        assertEquals("SSS5", PlayerProfileRules.formatClassRank(20))
        assertEquals("SSS1", PlayerProfileRules.formatClassRank(24))
        assertEquals("LEGEND", PlayerProfileRules.formatClassRank(25))
        assertEquals("C-1", PlayerProfileRules.formatClassRank(-1))
        assertEquals("C26", PlayerProfileRules.formatClassRank(26))
    }

    @Test
    fun ratingPalette_coversAllElevenThresholdsAndNegative() {
        assertEquals(listOf(0xFF64748BL), PlayerProfileRules.ratingPalette(-50).fillColorsArgb)
        assertEquals(listOf(0xFF64748BL), PlayerProfileRules.ratingPalette(0).fillColorsArgb)
        assertEquals(listOf(0xFF64748BL), PlayerProfileRules.ratingPalette(999).fillColorsArgb)
        assertEquals(listOf(0xFF3B82F6L), PlayerProfileRules.ratingPalette(1000).fillColorsArgb)
        assertEquals(listOf(0xFF3B82F6L), PlayerProfileRules.ratingPalette(1999).fillColorsArgb)
        assertEquals(listOf(0xFF22C55EL), PlayerProfileRules.ratingPalette(2000).fillColorsArgb)
        assertEquals(listOf(0xFF22C55EL), PlayerProfileRules.ratingPalette(3999).fillColorsArgb)
        assertEquals(listOf(0xFFF97316L), PlayerProfileRules.ratingPalette(4000).fillColorsArgb)
        assertEquals(listOf(0xFFF97316L), PlayerProfileRules.ratingPalette(6999).fillColorsArgb)
        assertEquals(listOf(0xFFEF4444L), PlayerProfileRules.ratingPalette(7000).fillColorsArgb)
        assertEquals(listOf(0xFFEF4444L), PlayerProfileRules.ratingPalette(9999).fillColorsArgb)
        assertEquals(listOf(0xFF9F51DCL), PlayerProfileRules.ratingPalette(10000).fillColorsArgb)
        assertEquals(listOf(0xFF9F51DCL), PlayerProfileRules.ratingPalette(11999).fillColorsArgb)
        assertEquals(listOf(0xFFB87333L), PlayerProfileRules.ratingPalette(12000).fillColorsArgb)
        assertEquals(listOf(0xFFB87333L), PlayerProfileRules.ratingPalette(12999).fillColorsArgb)
        assertEquals(listOf(0xFF78909CL), PlayerProfileRules.ratingPalette(13000).fillColorsArgb)
        assertEquals(listOf(0xFF78909CL), PlayerProfileRules.ratingPalette(13999).fillColorsArgb)
        assertEquals(listOf(0xFFD99B00L), PlayerProfileRules.ratingPalette(14000).fillColorsArgb)
        assertEquals(listOf(0xFFD99B00L), PlayerProfileRules.ratingPalette(14499).fillColorsArgb)
        assertEquals(listOf(0xFFC79E28L, 0xFFE6BA3CL), PlayerProfileRules.ratingPalette(14500).fillColorsArgb)
        assertEquals(listOf(0xFFC79E28L, 0xFFE6BA3CL), PlayerProfileRules.ratingPalette(14999).fillColorsArgb)
        assertEquals(
            listOf(0xFFFA3582L, 0xFF9F51DCL, 0xFF3B82F6L),
            PlayerProfileRules.ratingPalette(15000).fillColorsArgb
        )
        assertEquals(0xFFFFFFFFL, PlayerProfileRules.ratingPalette(15000).textColorArgb)
        assertNull(PlayerProfileRules.ratingPalette(15000).strokeColorArgb)
    }

    @Test
    fun trophyPalette_coversAllColorsCaseInsensitively() {
        assertEquals(
            PlayerBadgePalette(listOf(0xFFFFF0F6L, 0xFFF5EEFFL, 0xFFEEF6FFL), 0xFFE6C4EEL, 0xFFB82570L),
            PlayerProfileRules.trophyPalette("RAINBOW")
        )
        assertEquals(
            PlayerBadgePalette(listOf(0xFFFFF8E1L), 0xFFF0D478L, 0xFF9A6B00L),
            PlayerProfileRules.trophyPalette("Gold")
        )
        assertEquals(
            PlayerBadgePalette(listOf(0xFFF3F5F8L), 0xFFD0D7E0L, 0xFF4A5568L),
            PlayerProfileRules.trophyPalette("silver")
        )
        assertEquals(
            PlayerBadgePalette(listOf(0xFFFDF2EAL), 0xFFE4BF9FL, 0xFF8C4B1FL),
            PlayerProfileRules.trophyPalette("BrOnZe")
        )
        assertEquals(
            PlayerBadgePalette(listOf(0xFFF7F8FAL), 0xFFE6E8ECL, 0xFF333333L),
            PlayerProfileRules.trophyPalette(null)
        )
    }

    @Test
    fun courseAndClassPalettes_coverAllTierBoundaries() {
        assertEquals(0xFFE53935L, PlayerProfileRules.courseRankPalette(0).textColorArgb)
        assertEquals(0xFF9A481BL, PlayerProfileRules.courseRankPalette(1).textColorArgb)
        assertEquals(0xFF9A481BL, PlayerProfileRules.courseRankPalette(5).textColorArgb)
        assertEquals(0xFF9E1C13L, PlayerProfileRules.courseRankPalette(6).textColorArgb)
        assertEquals(0xFF9E1C13L, PlayerProfileRules.courseRankPalette(11).textColorArgb)
        assertEquals(2, PlayerProfileRules.courseRankPalette(12).fillColorsArgb.size)
        assertEquals(2, PlayerProfileRules.courseRankPalette(16).fillColorsArgb.size)
        assertEquals(3, PlayerProfileRules.courseRankPalette(17).fillColorsArgb.size)
        assertEquals(3, PlayerProfileRules.courseRankPalette(21).fillColorsArgb.size)
        assertEquals(0xFF8E1B74L, PlayerProfileRules.courseRankPalette(22).textColorArgb)
        assertEquals(0xFF880E4FL, PlayerProfileRules.courseRankPalette(23).textColorArgb)
        assertEquals(0xFF4A5568L, PlayerProfileRules.courseRankPalette(99).textColorArgb)

        assertEquals(0xFF167930L, PlayerProfileRules.classRankPalette(0).textColorArgb)
        assertEquals(0xFF167930L, PlayerProfileRules.classRankPalette(4).textColorArgb)
        assertEquals(0xFFB71C2CL, PlayerProfileRules.classRankPalette(5).textColorArgb)
        assertEquals(0xFFB71C2CL, PlayerProfileRules.classRankPalette(9).textColorArgb)
        assertEquals(0xFF8A4B08L, PlayerProfileRules.classRankPalette(10).textColorArgb)
        assertEquals(0xFF8A4B08L, PlayerProfileRules.classRankPalette(14).textColorArgb)
        assertEquals(2, PlayerProfileRules.classRankPalette(15).fillColorsArgb.size)
        assertEquals(2, PlayerProfileRules.classRankPalette(19).fillColorsArgb.size)
        assertEquals(0xFF8C2323L, PlayerProfileRules.classRankPalette(20).textColorArgb)
        assertEquals(0xFF8C2323L, PlayerProfileRules.classRankPalette(24).textColorArgb)
        assertEquals(3, PlayerProfileRules.classRankPalette(25).fillColorsArgb.size)
        assertEquals(0xFF4A5568L, PlayerProfileRules.classRankPalette(30).textColorArgb)
    }

    @Test
    fun buildPresentation_handlesBlankFieldsAndLocalFileUri() {
        val blankProfile = PlayerProfile(
            name = "   ",
            rating = 0,
            courseRank = 0,
            classRank = 0,
            star = 0,
            trophy = PlayerTrophy("   ", "gold"),
            iconUrl = "  "
        )
        val blankPresentation = PlayerProfileRules.buildPresentation(blankProfile)
        assertEquals("-", blankPresentation.displayName)
        assertEquals("DX 0", blankPresentation.ratingLabel)
        assertEquals("×0", blankPresentation.starLabel)
        assertNull(blankPresentation.trophyName)
        assertNull(blankPresentation.trophyPalette)
        assertNull(blankPresentation.iconUrl)
        assertEquals("初学者", blankPresentation.courseLabel)
        assertEquals("B5", blankPresentation.classLabel)

        val localFileProfile = PlayerProfile(
            name = "PaperPig",
            rating = 15432,
            courseRank = 22,
            classRank = 25,
            star = 7,
            trophy = PlayerTrophy("ALL PERFECT", "rainbow"),
            iconUrl = "file:/data/user/0/com.paperpig.maimaidata/files/player_avatar_abc.png"
        )
        val presentation = PlayerProfileRules.buildPresentation(localFileProfile)
        assertEquals("PaperPig", presentation.displayName)
        assertEquals("DX 15432", presentation.ratingLabel)
        assertEquals("×7", presentation.starLabel)
        assertEquals("ALL PERFECT", presentation.trophyName)
        assertEquals(0xFFB82570L, presentation.trophyPalette?.textColorArgb)
        assertEquals("真皆传", presentation.courseLabel)
        assertEquals("LEGEND", presentation.classLabel)
        assertEquals(
            "file:/data/user/0/com.paperpig.maimaidata/files/player_avatar_abc.png",
            presentation.iconUrl
        )
    }
}

package com.paperpig.maimaidata.shared.songdetail

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SongDetailCalculatorTest {

    @Test
    fun tabTitlesAndIndexMappingMatchOriginalOrder() {
        assertEquals(emptyList(), SongDetailCalculator.tabTitles(0))
        assertEquals(listOf("宴会場"), SongDetailCalculator.tabTitles(1))
        assertEquals(listOf("1p", "2p"), SongDetailCalculator.tabTitles(2))
        assertEquals(listOf("MAS", "EXP", "ADV", "BAS"), SongDetailCalculator.tabTitles(4))
        assertEquals(listOf("Re:MAS", "MAS", "EXP", "ADV", "BAS"), SongDetailCalculator.tabTitles(5))

        // 5 charts: index 0 is BAS (page 4), index 4 is Re:MAS (page 0)
        assertEquals(4, SongDetailCalculator.pageIndexForChart(5, 0))
        assertEquals(1, SongDetailCalculator.pageIndexForChart(5, 3))
        assertEquals(0, SongDetailCalculator.pageIndexForChart(5, 4))
        assertEquals(0, SongDetailCalculator.pageIndexForChart(5, -1))
        assertEquals(0, SongDetailCalculator.pageIndexForChart(5, 5))

        assertEquals(4, SongDetailCalculator.chartIndexForPage(5, 0))
        assertEquals(0, SongDetailCalculator.chartIndexForPage(5, 4))
        assertEquals(0, SongDetailCalculator.chartIndexForPage(0, 0))
    }

    @Test
    fun genreColorsAndBlendedHeaderBackgroundMatchExpectedArgb() {
        assertEquals(0xFFFF9C24, SongDetailCalculator.resolveGenreAccentArgb("流行&动漫"))
        assertEquals(0xFF12B4FF, SongDetailCalculator.resolveGenreAccentArgb("niconico & VOCALOID"))
        assertEquals(0xFFCA6FEB, SongDetailCalculator.resolveGenreAccentArgb("东方Project"))
        assertEquals(0xFF6AE03F, SongDetailCalculator.resolveGenreAccentArgb("其他游戏"))
        assertEquals(0xFFFF4646, SongDetailCalculator.resolveGenreAccentArgb("舞萌"))
        assertEquals(0xFFDC39B8, SongDetailCalculator.resolveGenreAccentArgb("宴会場"))
        assertEquals(0xFF319DF8, SongDetailCalculator.resolveGenreAccentArgb("未知分类"))

        // 流行&动漫: white (255,255,255) blended with (255,156,36) at 0.13
        // r=255, g=255*0.87+156*0.13=242.13->242(0xF2), b=255*0.87+36*0.13=226.53->227(0xE3)
        assertEquals(0xFFFFF2E3, SongDetailCalculator.resolveHeaderBackgroundArgb("流行&动漫"))
        // Unknown genre (gekichuni): (49,157,248) at 0.13
        // r=228.22->228(0xE4), g=242.26->242(0xF2), b=254.09->254(0xFE)
        assertEquals(0xFFE4F2FE, SongDetailCalculator.resolveHeaderBackgroundArgb("其他未识别"))
    }

    @Test
    fun versionLogoKeysCoverJpAndCnVersions() {
        assertEquals("maimai", SongDetailCalculator.resolveJpVersionLogoKey("10000"))
        assertEquals("maimai_finale", SongDetailCalculator.resolveJpVersionLogoKey("19900"))
        assertEquals("maimaidx", SongDetailCalculator.resolveJpVersionLogoKey("20000"))
        assertEquals("maimaidx_circle", SongDetailCalculator.resolveJpVersionLogoKey("26000"))
        assertEquals("maimaidx_circle_plus", SongDetailCalculator.resolveJpVersionLogoKey("26500"))
        assertEquals("maimaidx_magical", SongDetailCalculator.resolveJpVersionLogoKey("27000"))
        assertNull(SongDetailCalculator.resolveJpVersionLogoKey("99900"))
        assertNull(SongDetailCalculator.resolveJpVersionLogoKey(""))

        assertEquals("maimaidx_cn", SongDetailCalculator.resolveCnVersionLogoKey("舞萌DX"))
        assertEquals("maimaidx_2021", SongDetailCalculator.resolveCnVersionLogoKey("舞萌DX 2021"))
        assertEquals("maimaidx_2026", SongDetailCalculator.resolveCnVersionLogoKey("舞萌DX 2026"))
        assertEquals("maimaidx_2027", SongDetailCalculator.resolveCnVersionLogoKey("舞萌DX 2027"))
        assertNull(SongDetailCalculator.resolveCnVersionLogoKey("舞萌DX 2028"))
    }

    @Test
    fun dxScoreStarsAndBuddySummingFollowThresholds() {
        // maxDxScore = 1000 * 3 = 3000
        val empty = SongDetailCalculator.calculateDxScore(false, 1000, listOf(1000), 0)
        assertNull(empty.scoreText)
        assertEquals("3000", empty.maxScoreText)
        assertEquals(0, empty.stars)

        val missingNotes = SongDetailCalculator.calculateDxScore(false, 0, listOf(0), 100)
        assertEquals("100", missingNotes.scoreText)
        assertNull(missingNotes.maxScoreText)
        assertEquals(0, missingNotes.stars)

        // Exact integer percentage boundaries (dxScore * 100 / 3000)
        assertEquals(0, SongDetailCalculator.calculateDxScore(false, 1000, listOf(1000), 2549).stars) // 84%
        assertEquals(1, SongDetailCalculator.calculateDxScore(false, 1000, listOf(1000), 2550).stars) // 85%
        assertEquals(2, SongDetailCalculator.calculateDxScore(false, 1000, listOf(1000), 2700).stars) // 90%
        assertEquals(3, SongDetailCalculator.calculateDxScore(false, 1000, listOf(1000), 2790).stars) // 93%
        assertEquals(4, SongDetailCalculator.calculateDxScore(false, 1000, listOf(1000), 2850).stars) // 95%
        assertEquals(5, SongDetailCalculator.calculateDxScore(false, 1000, listOf(1000), 2910).stars) // 97%
        assertEquals(5, SongDetailCalculator.calculateDxScore(false, 1000, listOf(1000), 3000).stars) // 100%
        assertEquals(0, SongDetailCalculator.calculateDxScore(false, 1000, listOf(1000), 3001).stars) // > max

        // Buddy sums both sides only when there are 2 sides with > 0 notes
        val buddyOk = SongDetailCalculator.calculateDxScore(true, 400, listOf(400, 600), 2910)
        assertEquals("2910", buddyOk.scoreText)
        assertEquals("3000", buddyOk.maxScoreText)
        assertEquals(5, buddyOk.stars)

        val buddyMissingSide = SongDetailCalculator.calculateDxScore(true, 400, listOf(400, 0), 1000)
        assertEquals("1000", buddyMissingSide.scoreText)
        assertNull(buddyMissingSide.maxScoreText)
        assertEquals(0, buddyMissingSide.stars)
    }

    @Test
    fun dsChangeAndFitDiffFormattingWork() {
        assertEquals(
            DsDisplay(DsChangeDirection.NONE, "14.4", null),
            SongDetailCalculator.formatDsChange(14.4, null)
        )
        assertEquals(
            DsDisplay(DsChangeDirection.UP, "14.4↑", "(14.3)"),
            SongDetailCalculator.formatDsChange(14.4, 14.3)
        )
        assertEquals(
            DsDisplay(DsChangeDirection.DOWN, "13.9↓", "(14.0)"),
            SongDetailCalculator.formatDsChange(13.9, 14.0)
        )
        assertEquals(
            DsDisplay(DsChangeDirection.UNCHANGED, "13.5", "(13.5)"),
            SongDetailCalculator.formatDsChange(13.5, 13.5)
        )

        assertNull(SongDetailCalculator.formatFitDiff(null))
        assertEquals("14.52", SongDetailCalculator.formatFitDiff(14.523))
        assertEquals("14.53", SongDetailCalculator.formatFitDiff(14.525))
        assertEquals("14.50", SongDetailCalculator.formatFitDiff(14.5))
        assertEquals("1.01", SongDetailCalculator.formatFitDiff(1.005))
    }

    @Test
    fun achievementAndBadgeDescriptionsFormatCorrectly() {
        assertEquals("100.7890%", SongDetailCalculator.formatAchievement(100.789))
        assertEquals("99.1235%", SongDetailCalculator.formatAchievement(99.12345))
        assertEquals("100.7890%", SongDetailCalculator.formatFriendAchievement(1_007_890))
        assertEquals("0.0000%", SongDetailCalculator.formatFriendAchievement(0))
        assertEquals("98.0050%", SongDetailCalculator.formatFriendAchievement(980_050))

        assertEquals("SSS+", SongDetailCalculator.formatRankContentDescription("sssp"))
        assertEquals("AA", SongDetailCalculator.formatRankContentDescription("aa"))

        assertEquals("FC+", SongDetailCalculator.formatFcContentDescription("fcp"))
        assertEquals("AP+", SongDetailCalculator.formatFcContentDescription("app"))
        assertEquals("FC", SongDetailCalculator.formatFcContentDescription("fc"))
        assertNull(SongDetailCalculator.formatFcContentDescription(""))

        assertEquals("FSD+", SongDetailCalculator.formatFsContentDescription("fsdp"))
        assertEquals("FS", SongDetailCalculator.formatFsContentDescription("fs"))
        assertNull(SongDetailCalculator.formatFsContentDescription(""))
    }

    @Test
    fun finaleTheoreticalAchievementRoundsDownToTwoDecimals() {
        assertNull(SongDetailCalculator.calculateFinaleTheoreticalAchievement(0, 0, 0, 0))
        // No break -> 100.00%
        assertEquals("100.00%", SongDetailCalculator.calculateFinaleTheoreticalAchievement(100, 0, 0, 0))
        // 1 break only -> 2600 / 2500 = 104.00%
        assertEquals("104.00%", SongDetailCalculator.calculateFinaleTheoreticalAchievement(0, 0, 0, 1))
        // 100 tap (50000) + 10 break (25000 base, 26000 max) -> 76000/75000 * 100 = 101.3333...% -> 101.33%
        assertEquals("101.33%", SongDetailCalculator.calculateFinaleTheoreticalAchievement(100, 0, 0, 10))
        // 100 tap (50000) + 19 break (47500 base, 49400 max) -> 99400/97500 * 100 = 101.9487...% -> 101.94% (DOWN)
        assertEquals("101.94%", SongDetailCalculator.calculateFinaleTheoreticalAchievement(100, 0, 0, 19))
    }

    @Test
    fun resolveScopeBarDataHandlesFallbackAndUtage() {
        val noteValues = listOf(1000, 500, 100, 100, 250, 50)
        val defaultMax = listOf(2000, 1000, 200, 200, 500, 100)
        val allRank = ChartNoteRankData(
            ranks = listOf(10, 20, 30, 40, 50, 60),
            maxValues = listOf(2000, 1000, 200, 200, 500, 100)
        )
        val sameLevelRank = ChartNoteRankData(
            ranks = listOf(2, 3, 4, 5, 6, 7),
            maxValues = listOf(1000, 1000, 400, 200, 500, 200)
        )

        val sameLevel = SongDetailCalculator.resolveScopeBarData(
            noteValues = noteValues,
            scope = NoteRankScope.SAME_LEVEL,
            canToggleLevelScope = true,
            allRank = allRank,
            sameLevelRank = sameLevelRank,
            defaultMaxValues = defaultMax
        )
        assertEquals(listOf(2, 3, 4, 5, 6, 7), sameLevel.ranks)
        assertEquals(1f, sameLevel.ratios[0])
        assertEquals(0.25f, sameLevel.ratios[2])

        // Utage / non-toggleable forces ALL scope even if SAME_LEVEL requested
        val forcedAll = SongDetailCalculator.resolveScopeBarData(
            noteValues = noteValues,
            scope = NoteRankScope.SAME_LEVEL,
            canToggleLevelScope = false,
            allRank = allRank,
            sameLevelRank = sameLevelRank,
            defaultMaxValues = defaultMax
        )
        assertEquals(listOf(10, 20, 30, 40, 50, 60), forcedAll.ranks)
        assertEquals(0.5f, forcedAll.ratios[0])

        // Missing stats falls back to defaultMax on ALL, empty on SAME_LEVEL
        val allFallback = SongDetailCalculator.resolveScopeBarData(
            noteValues = noteValues,
            scope = NoteRankScope.ALL,
            canToggleLevelScope = true,
            allRank = null,
            sameLevelRank = null,
            defaultMaxValues = defaultMax
        )
        assertEquals(defaultMax, allFallback.maxValues)
        assertEquals(0.5f, allFallback.ratios[0])

        val sameFallback = SongDetailCalculator.resolveScopeBarData(
            noteValues = noteValues,
            scope = NoteRankScope.SAME_LEVEL,
            canToggleLevelScope = true,
            allRank = null,
            sameLevelRank = null,
            defaultMaxValues = defaultMax
        )
        assertEquals(listOf(0, 0, 0, 0, 0, 0), sameFallback.maxValues)
        assertEquals(listOf(0f, 0f, 0f, 0f, 0f, 0f), sameFallback.ratios)
    }

    @Test
    fun computeShareScaleCapsEdgeAndPixels() {
        assertEquals(0f, SongDetailCalculator.computeShareScale(0, 1000))
        assertEquals(1f, SongDetailCalculator.computeShareScale(1080, 2400))

        // Tall share image constrained by max edge 8192
        val edgeScale = SongDetailCalculator.computeShareScale(500, 16384)
        assertTrue(edgeScale in 0.499f..0.501f)

        // Wide/large area constrained by max pixels 8_000_000
        val pixelScale = SongDetailCalculator.computeShareScale(4000, 8000)
        assertTrue(pixelScale in 0.499f..0.501f)
    }
}

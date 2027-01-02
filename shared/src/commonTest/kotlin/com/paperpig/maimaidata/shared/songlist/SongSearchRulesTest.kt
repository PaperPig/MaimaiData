package com.paperpig.maimaidata.shared.songlist

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SongSearchRulesTest {

    private fun chart(
        id: Long,
        level: String,
        ds: Double,
        difficulty: SongSearchDifficulty,
        total: Int = 500,
        tap: Int = 300,
        hold: Int = 50,
        slide: Int = 50,
        touch: Int = 50,
        notesBreak: Int = 50
    ) = SongSortChart(
        id = id,
        level = level,
        ds = ds,
        difficulty = difficulty,
        notesTotal = total,
        notesTap = tap,
        notesHold = hold,
        notesSlide = slide,
        notesTouch = touch,
        notesBreak = notesBreak
    )

    @Test
    fun computeConstant_combinesAndClamps() {
        assertEquals(1.0, SongSearchRules.computeConstant(1, 0))
        assertEquals(13.7, SongSearchRules.computeConstant(13, 7))
        assertEquals(15.9, SongSearchRules.computeConstant(15, 9))
        assertEquals(1.0, SongSearchRules.computeConstant(-2, -3))
        assertEquals(15.9, SongSearchRules.computeConstant(20, 12))
    }

    @Test
    fun hasExplicitSearchSort_onlyFalseForDefaultIdDescending() {
        assertFalse(SongSearchRules.hasExplicitSearchSort(SongSortOption.ID, ascending = false))
        assertTrue(SongSearchRules.hasExplicitSearchSort(SongSortOption.ID, ascending = true))
        assertTrue(SongSearchRules.hasExplicitSearchSort(SongSortOption.BPM, ascending = false))
        assertTrue(SongSearchRules.hasExplicitSearchSort(SongSortOption.MASTER, ascending = false))
    }

    @Test
    fun expandVersions_matchesLegacyRules() {
        assertEquals(
            listOf(
                "maimai",
                "maimai PLUS",
                "maimai GreeN PLUS",
                "maimai GreeN",
                "maimai FiNALE",
                "舞萌DX",
                "舞萌DX 2025"
            ),
            SongSearchRules.expandVersions(
                listOf("maimai", "GreeN", "FiNALE", "舞萌DX", "舞萌DX 2025")
            )
        )
        assertEquals(emptyList(), SongSearchRules.expandVersions(emptyList()))
    }

    @Test
    fun addSearchHistory_ignoresEmptyDeduplicatesAndCaps() {
        assertEquals(listOf("a"), SongSearchRules.addSearchHistory(listOf("a"), ""))
        assertEquals(
            listOf("b", "c", "a"),
            SongSearchRules.addSearchHistory(listOf("c", "b", "a"), "b")
        )
        val full = (1..30).map { "item$it" }
        val updated = SongSearchRules.addSearchHistory(full, "new")
        assertEquals(30, updated.size)
        assertEquals("new", updated.first())
        assertEquals("item29", updated.last())
    }

    @Test
    fun sortMatches_idAndBpmPutMissingLastAndTieBreakByIdDesc() {
        val candidates = listOf(
            SongSortCandidate("s1", songId = 10, bpm = 0, charts = emptyList(), charterChartIds = null),
            SongSortCandidate("s2", songId = 30, bpm = 150, charts = emptyList(), charterChartIds = null),
            SongSortCandidate("s3", songId = 20, bpm = 150, charts = emptyList(), charterChartIds = null),
            SongSortCandidate("s4", songId = 40, bpm = 200, charts = emptyList(), charterChartIds = null)
        )
        assertEquals(
            listOf("s4", "s2", "s3", "s1"),
            SongSearchRules.sortMatches(candidates, SongSortOption.ID, ascending = false, "ALL", null)
                .map { it.payload }
        )
        assertEquals(
            listOf("s1", "s3", "s2", "s4"),
            SongSearchRules.sortMatches(candidates, SongSortOption.ID, ascending = true, null, null)
                .map { it.payload }
        )
        assertEquals(
            listOf("s2", "s3", "s4", "s1"),
            SongSearchRules.sortMatches(candidates, SongSortOption.BPM, ascending = true, null, null)
                .map { it.payload }
        )
        assertEquals(
            listOf("s4", "s2", "s3", "s1"),
            SongSearchRules.sortMatches(candidates, SongSortOption.BPM, ascending = false, null, null)
                .map { it.payload }
        )
    }

    @Test
    fun sortMatches_difficultySortAndMissingCharts() {
        val c1 = SongSortCandidate(
            "a",
            songId = 1,
            bpm = 120,
            charts = listOf(chart(11, "10", 10.5, SongSearchDifficulty.EXPERT)),
            charterChartIds = null
        )
        val c2 = SongSortCandidate(
            "b",
            songId = 5,
            bpm = 120,
            charts = listOf(
                chart(21, "10", 10.5, SongSearchDifficulty.EXPERT),
                chart(22, "13", 13.7, SongSearchDifficulty.MASTER)
            ),
            charterChartIds = null
        )
        val c3 = SongSortCandidate(
            "c",
            songId = 2,
            bpm = 120,
            charts = listOf(
                chart(31, "10", 10.8, SongSearchDifficulty.EXPERT),
                chart(32, "14", 14.0, SongSearchDifficulty.MASTER)
            ),
            charterChartIds = null
        )
        val result = SongSearchRules.sortMatches(
            listOf(c1, c2, c3),
            SongSortOption.MASTER,
            ascending = false,
            selectLevel = null,
            ds = null
        )
        assertEquals(listOf("c", "b", "a"), result.map { it.payload })
        assertEquals(listOf(1, 1, null), result.map { it.matchedChartIndex })
    }

    @Test
    fun sortMatches_noteCountIgnoresZeroTotalAndPrefersHigherDifficultyOnTie() {
        val tied = SongSortCandidate(
            "tied",
            songId = 10,
            bpm = 180,
            charts = listOf(
                chart(1, "11", 11.0, SongSearchDifficulty.EXPERT, total = 600, notesBreak = 30),
                chart(2, "13", 13.2, SongSearchDifficulty.MASTER, total = 600, notesBreak = 30),
                chart(3, "14", 14.5, SongSearchDifficulty.REMASTER, total = 0, notesBreak = 99)
            ),
            charterChartIds = null
        )
        val higher = SongSortCandidate(
            "higher",
            songId = 11,
            bpm = 180,
            charts = listOf(
                chart(4, "13", 13.5, SongSearchDifficulty.MASTER, total = 500, notesBreak = 40)
            ),
            charterChartIds = null
        )
        val result = SongSearchRules.sortMatches(
            listOf(tied, higher),
            SongSortOption.BREAK,
            ascending = false,
            selectLevel = null,
            ds = null
        )
        assertEquals(listOf("higher", "tied"), result.map { it.payload })
        assertEquals(listOf(0, 1), result.map { it.matchedChartIndex })
    }

    @Test
    fun sortMatches_matchedChartIndexPriority() {
        val candidate = SongSortCandidate(
            "song",
            songId = 1,
            bpm = 120,
            charts = listOf(
                chart(101, "12", 12.0, SongSearchDifficulty.EXPERT, total = 400),
                chart(102, "13", 13.2, SongSearchDifficulty.MASTER, total = 600),
                chart(103, "13", 13.7, SongSearchDifficulty.REMASTER, total = 700)
            ),
            charterChartIds = "101,999"
        )
        // charterChartIds takes precedence over sortChart
        val byCharter = SongSearchRules.sortMatches(
            listOf(candidate),
            SongSortOption.MASTER,
            ascending = false,
            selectLevel = "ALL",
            ds = null
        )
        assertEquals(0, byCharter.single().matchedChartIndex)

        // When charter filter doesn't match filtered charts, falls back to last matching chart
        val byFilter = SongSearchRules.sortMatches(
            listOf(candidate),
            SongSortOption.ID,
            ascending = false,
            selectLevel = "13",
            ds = null
        )
        assertEquals(2, byFilter.single().matchedChartIndex)

        // Without charter or filter or sort chart, index is null
        val noMatch = SongSearchRules.sortMatches(
            listOf(candidate.copy(charterChartIds = null)),
            SongSortOption.ID,
            ascending = false,
            selectLevel = "ALL",
            ds = null
        )
        assertNull(noMatch.single().matchedChartIndex)
    }

    @Test
    fun songSearchState_toggleResetAndCanonicalRequest() {
        val state = SongSearchState(initialHistory = listOf("old"))
        state.visible = true
        state.query = "abc"
        state.toggleGenre("宴会場")
        state.toggleGenre("流行&动漫")
        state.toggleVersion("舞萌DX 2025")
        state.toggleVersion("maimai")
        state.toggleVersion("maimai")
        state.toggleVersion("maimai")
        state.favoritesOnly = true
        state.sortOption = SongSortOption.TOTAL
        state.ascending = true
        state.levelIndex = 21

        val levelRequest = state.toSearchRequest()
        assertEquals("abc", levelRequest.searchText)
        assertEquals(listOf("流行&动漫", "宴会場"), levelRequest.genreList)
        assertEquals(listOf("maimai", "舞萌DX 2025"), levelRequest.versionList)
        assertEquals("14", levelRequest.selectLevel)
        assertNull(levelRequest.ds)
        assertEquals(SongSortOption.TOTAL, levelRequest.sortOption)
        assertTrue(levelRequest.ascending)
        assertTrue(levelRequest.isFavor)

        state.useDsFilter = true
        state.dsInt = 13
        state.dsDecimal = 8
        val dsRequest = state.toSearchRequest()
        assertNull(dsRequest.selectLevel)
        assertEquals(13.8, dsRequest.ds)

        state.reset()
        assertTrue(state.visible)
        assertEquals(listOf("old"), state.history)
        assertEquals("", state.query)
        assertFalse(state.useDsFilter)
        assertEquals(0, state.levelIndex)
        assertEquals(1, state.dsInt)
        assertEquals(0, state.dsDecimal)
        assertEquals(SongSortOption.ID, state.sortOption)
        assertFalse(state.ascending)
        assertEquals(emptySet(), state.selectedGenres)
        assertEquals(emptySet(), state.selectedVersions)
        assertFalse(state.favoritesOnly)
    }
}

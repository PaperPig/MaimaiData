package com.paperpig.maimaidata.shared.prober

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProberRulesTest {

    @Test
    fun formatAchievement_formatsFourDecimalsAndRoundsHalfUp() {
        assertEquals("0.0000%", ProberRules.formatAchievement(0.0))
        assertEquals("0.0001%", ProberRules.formatAchievement(0.0001))
        assertEquals("100.5000%", ProberRules.formatAchievement(100.5))
        assertEquals("100.9999%", ProberRules.formatAchievement(100.9999))
        assertEquals("100.0000%", ProberRules.formatAchievement(99.99996))
        assertEquals("0.0000%", ProberRules.formatAchievement(Double.NaN))
    }

    @Test
    fun calculateRecordRatingAndMaxRating_includeApBonus() {
        assertEquals(337, ProberRules.calculateRecordRating(15.0, 100.5, isAp = false))
        assertEquals(338, ProberRules.calculateRecordRating(15.0, 100.5, isAp = true))
        assertEquals(338, ProberRules.calculateMaxChartRating(15.0))
        assertEquals(0, ProberRules.calculateRecordRating(0.0, 100.5, isAp = true))
    }

    @Test
    fun resolveExportNickname_followsFourLevelPriority() {
        assertEquals(
            "global",
            ProberRules.resolveExportNickname("global", "lxns", "dfNick", "dfUser")
        )
        assertEquals(
            "lxns",
            ProberRules.resolveExportNickname("", "lxns", "dfNick", "dfUser")
        )
        assertEquals(
            "dfNick",
            ProberRules.resolveExportNickname("", "   ", "dfNick", "dfUser")
        )
        assertEquals(
            "dfUser",
            ProberRules.resolveExportNickname("", null, "", "dfUser")
        )
    }

    @Test
    fun buildSummary_filtersUtageSplitsBest35AndBest15AndSumsRatings() {
        val oldSongs = (1..40).map { id ->
            song(songId = id, title = "Old $id", isNew = false)
        }
        val newSongs = (101..120).map { id ->
            song(songId = id, title = "New $id", isNew = true)
        }
        val utageSong = song(songId = 500, title = "Utage", isNew = true, genre = ProberRules.GENRE_UTAGE)

        val records = buildList {
            oldSongs.forEachIndexed { idx, s ->
                add(record(songId = s.songId, title = s.title, ra = idx + 1, ds = 13.0, achievements = 100.0))
            }
            newSongs.forEachIndexed { idx, s ->
                add(record(songId = s.songId, title = s.title, ra = idx + 100, ds = 14.0, achievements = 100.5, fc = "ap"))
            }
            add(record(songId = utageSong.songId, title = utageSong.title, ra = 999))
            add(record(songId = 100005, title = "Unknown Utage", ra = 999))
        }

        val summary = ProberRules.buildSummary(
            records = records,
            songs = oldSongs + newSongs + utageSong,
            source = ProberSource.DIVING_FISH,
            coverBaseUrl = "https://img/"
        )

        assertEquals(60, summary.filteredRecords.size)
        assertEquals(40, summary.oldVersionRecords.size)
        assertEquals(20, summary.newVersionRecords.size)
        assertEquals(35, summary.oldBest35.size)
        assertEquals(15, summary.newBest15.size)
        assertEquals(40, summary.oldBest35.first().songId)
        assertEquals(6, summary.oldBest35.last().songId)
        assertEquals(120, summary.newBest15.first().songId)
        assertEquals(106, summary.newBest15.last().songId)

        assertEquals(35 * ProberRules.calculateRecordRating(13.0, 100.0, false), summary.oldBest35RatingSum)
        assertEquals(15 * ProberRules.calculateRecordRating(14.0, 100.5, true), summary.newBest15RatingSum)
        assertEquals("https://img/40.png", summary.oldVersionCards.first().coverUrl)
        assertTrue(summary.unmatchedRecords.isEmpty())
        assertNull(summary.mismatchPreviewText)
    }

    @Test
    fun buildSummary_alertRulesDifferForDivingFishAndLxns() {
        val unmatchedLow = record(songId = 9001, title = "Low", ra = 10)
        val unmatchedHigh = record(songId = 9002, title = "High", ra = 300)
        val unmatchedBlank = record(songId = 9003, title = "   ", ra = 0)

        // B50 不满时，落雪忽略 ra == 0；水鱼全部告警
        val incompleteDf = ProberRules.buildSummary(
            records = listOf(unmatchedLow, unmatchedHigh, unmatchedBlank),
            songs = emptyList(),
            source = ProberSource.DIVING_FISH,
            coverBaseUrl = ""
        )
        assertEquals(3, incompleteDf.alertRecords.size)
        assertEquals("Low、High、#9003", incompleteDf.mismatchPreviewText)

        val incompleteLxns = ProberRules.buildSummary(
            records = listOf(unmatchedLow, unmatchedHigh, unmatchedBlank),
            songs = emptyList(),
            source = ProberSource.LXNS,
            coverBaseUrl = ""
        )
        assertEquals(2, incompleteLxns.alertRecords.size)
        assertEquals("Low、High", incompleteLxns.mismatchPreviewText)

        // B50 满额时，落雪仅告警 >= min(old35.last.ra, new15.last.ra)
        val oldSongs = (1..35).map { song(songId = it, title = "Old $it", isNew = false) }
        val newSongs = (101..115).map { song(songId = it, title = "New $it", isNew = true) }
        val baseRecords = oldSongs.map { record(songId = it.songId, title = it.title, ra = 200) } +
            newSongs.map { record(songId = it.songId, title = it.title, ra = 220) }

        val fullLxns = ProberRules.buildSummary(
            records = baseRecords + listOf(
                record(songId = 9010, title = "Below", ra = 199),
                record(songId = 9011, title = "Edge", ra = 200),
                record(songId = 9012, title = "Above", ra = 250)
            ),
            songs = oldSongs + newSongs,
            source = ProberSource.LXNS,
            coverBaseUrl = ""
        )
        assertEquals(3, fullLxns.unmatchedRecords.size)
        assertEquals(listOf(9011, 9012), fullLxns.alertRecords.map { it.songId }.sorted())
    }

    @Test
    fun buildMismatchPreview_deduplicatesAndTruncatesOverFiveSongs() {
        val alerts = listOf(
            record(songId = 1, title = "S1"),
            record(songId = 1, title = "S1 dup"),
            record(songId = 2, title = ""),
            record(songId = 3, title = "S3"),
            record(songId = 4, title = "S4"),
            record(songId = 5, title = "S5"),
            record(songId = 6, title = "S6")
        )
        assertEquals(
            "S1、#2、S3、S4、S5 等共 6 首",
            ProberRules.buildMismatchPreview(alerts)
        )
    }

    private fun song(
        songId: Int,
        title: String,
        isNew: Boolean,
        genre: String = "maimai"
    ) = ProberSongMeta(
        songId = songId,
        title = title,
        type = ProberRules.CHART_TYPE_DX,
        genre = genre,
        isNew = isNew,
        imageUrl = "$songId.png"
    )

    private fun record(
        songId: Int,
        title: String,
        ra: Int = 0,
        ds: Double = 12.0,
        achievements: Double = 100.0,
        fc: String = ""
    ) = ProberRecord(
        songId = songId,
        title = title,
        type = ProberRules.CHART_TYPE_DX,
        level = "12",
        levelIndex = 3,
        levelLabel = "Master",
        ds = ds,
        achievements = achievements,
        dxScore = 0,
        fc = fc,
        fs = "",
        ra = ra,
        rate = "sss"
    )
}

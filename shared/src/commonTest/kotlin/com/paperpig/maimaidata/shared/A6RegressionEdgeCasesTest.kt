package com.paperpig.maimaidata.shared

import com.paperpig.maimaidata.shared.checklist.ChecklistCalculator
import com.paperpig.maimaidata.shared.checklist.ChecklistCatalog
import com.paperpig.maimaidata.shared.checklist.ChecklistChart
import com.paperpig.maimaidata.shared.checklist.ChecklistRecord
import com.paperpig.maimaidata.shared.checklist.ChecklistSong
import com.paperpig.maimaidata.shared.friend.SharedFriendCatalogChart
import com.paperpig.maimaidata.shared.friend.SharedFriendCatalogMatcher
import com.paperpig.maimaidata.shared.friend.SharedFriendChartKey
import com.paperpig.maimaidata.shared.friend.SharedFriendDifficulty
import com.paperpig.maimaidata.shared.friend.SharedFriendRawScore
import com.paperpig.maimaidata.shared.prober.LxnsRawScore
import com.paperpig.maimaidata.shared.prober.LxnsRecordMapper
import com.paperpig.maimaidata.shared.prober.ProberRecord
import com.paperpig.maimaidata.shared.prober.ProberRules
import com.paperpig.maimaidata.shared.prober.ProberSongMeta
import com.paperpig.maimaidata.shared.prober.ProberSource
import com.paperpig.maimaidata.shared.rating.AchievementRatingCalculator
import com.paperpig.maimaidata.shared.songdetail.SongDetailCalculator
import com.paperpig.maimaidata.shared.songlist.SongListItem
import com.paperpig.maimaidata.shared.songlist.SongListRules
import com.paperpig.maimaidata.shared.songlist.SongSearchDifficulty
import com.paperpig.maimaidata.shared.songlist.SongSearchRules
import com.paperpig.maimaidata.shared.songlist.SongSortCandidate
import com.paperpig.maimaidata.shared.songlist.SongSortChart
import com.paperpig.maimaidata.shared.songlist.SongSortOption
import com.paperpig.maimaidata.shared.tts.TtsRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A6 整体回归边界用例集：
 * 覆盖 SD/DX 同基础 ID、同名曲、空白曲名、宴会场/双人谱、Rating 临界点舍入与 AP+1。
 */
class A6RegressionEdgeCasesTest {

    @Test
    fun sdAndDxSameBaseId_doNotCrossAssignAcrossProberChecklistAndFriends() {
        val sdSong = ProberSongMeta(
            songId = 834,
            title = "Shared Base Song",
            type = ProberRules.CHART_TYPE_SD,
            genre = "maimai",
            isNew = false,
            imageUrl = "834.png",
            chartDsByLevelIndex = mapOf(3 to 13.4),
            chartLevelByLevelIndex = mapOf(3 to "13")
        )
        val dxSong = ProberSongMeta(
            songId = 10834,
            title = "Shared Base Song",
            type = ProberRules.CHART_TYPE_DX,
            genre = "maimai",
            isNew = true,
            imageUrl = "10834.png",
            chartDsByLevelIndex = mapOf(3 to 14.1),
            chartLevelByLevelIndex = mapOf(3 to "14")
        )

        val mapped = LxnsRecordMapper.convert(
            scores = listOf(
                LxnsRawScore(
                    id = 834, songName = "Shared Base Song", level = "", levelIndex = 3,
                    achievements = 100.1, fc = "fc", fs = null, dxScore = 2000,
                    dxRating = 0.0, rate = "", type = "standard"
                ),
                LxnsRawScore(
                    id = 834, songName = "Shared Base Song", level = "", levelIndex = 3,
                    achievements = 100.5, fc = "ap", fs = "fsd", dxScore = 2500,
                    dxRating = 0.0, rate = "", type = "dx"
                )
            ),
            localSongs = listOf(sdSong, dxSong)
        )
        assertEquals(listOf(834, 10834), mapped.map { it.songId })
        assertEquals(listOf("SD", "DX"), mapped.map { it.type })

        val summary = ProberRules.buildSummary(
            records = mapped,
            songs = listOf(sdSong, dxSong),
            source = ProberSource.LXNS,
            coverBaseUrl = "https://img/"
        )
        assertEquals(listOf(834), summary.oldBest35.map { it.songId })
        assertEquals(listOf(10834), summary.newBest15.map { it.songId })

        val checklist = ChecklistCalculator.buildLevelCheckData(
            songs = listOf(
                ChecklistSong(834, "Shared Base Song", "SD", "maimai", "834.png",
                    listOf(
                        ChecklistChart(0, "5", 5.0, isMaster = false),
                        ChecklistChart(1, "8", 8.0, isMaster = false),
                        ChecklistChart(2, "11", 11.0, isMaster = false),
                        ChecklistChart(3, "13", 13.4, isMaster = true)
                    )),
                ChecklistSong(10834, "Shared Base Song", "DX", "舞萌DX 2025", "10834.png",
                    listOf(
                        ChecklistChart(0, "5", 5.0, isMaster = false),
                        ChecklistChart(1, "8", 8.0, isMaster = false),
                        ChecklistChart(2, "11", 11.0, isMaster = false),
                        ChecklistChart(3, "13", 13.4, isMaster = true)
                    ))
            ),
            records = listOf(
                ChecklistRecord(834, 3, "13", 99.0, "ss", "", ""),
                ChecklistRecord(10834, 3, "13", 100.5, "sssp", "ap", "fsd")
            ),
            selectedLevel = "13"
        )
        val itemsById = checklist.groups.flatMap { it.items }.associateBy { it.songId }
        assertEquals(99.0, itemsById.getValue(834).record?.achievements)
        assertEquals(100.5, itemsById.getValue(10834).record?.achievements)

        val friendMatcher = SharedFriendCatalogMatcher(
            listOf(
                SharedFriendCatalogChart(834, "SD", SharedFriendDifficulty.MASTER),
                SharedFriendCatalogChart(10834, "DX", SharedFriendDifficulty.MASTER)
            )
        )
        val friendScores = friendMatcher.map(
            listOf(
                SharedFriendRawScore(834, "standard", 3, 98.5),
                SharedFriendRawScore(834, "dx", 3, 100.2)
            )
        ).associate { it.key to it.achievement }
        assertEquals(985000, friendScores[SharedFriendChartKey(834, 3)])
        assertEquals(1002000, friendScores[SharedFriendChartKey(10834, 3)])
    }

    @Test
    fun duplicateTitles_disambiguatedByIdAndChartType() {
        val songA = ProberSongMeta(
            songId = 20100, title = "Same Title", type = ProberRules.CHART_TYPE_SD,
            genre = "maimai", isNew = false, imageUrl = "20100.png",
            chartDsByLevelIndex = mapOf(3 to 12.0), chartLevelByLevelIndex = mapOf(3 to "12")
        )
        val songB = ProberSongMeta(
            songId = 30100, title = "Same Title", type = ProberRules.CHART_TYPE_SD,
            genre = "maimai", isNew = false, imageUrl = "30100.png",
            chartDsByLevelIndex = mapOf(3 to 13.5), chartLevelByLevelIndex = mapOf(3 to "13+")
        )
        val songC = ProberSongMeta(
            songId = 10100, title = "Same Title", type = ProberRules.CHART_TYPE_DX,
            genre = "maimai", isNew = true, imageUrl = "10100.png",
            chartDsByLevelIndex = mapOf(3 to 14.0), chartLevelByLevelIndex = mapOf(3 to "14")
        )

        val candidates = listOf(songA, songB, songC).map {
            SongSortCandidate(
                payload = it.songId,
                songId = it.songId,
                bpm = 150,
                charts = listOf(
                    SongSortChart(
                        id = it.songId.toLong(),
                        level = it.chartLevelByLevelIndex.getValue(3),
                        ds = it.chartDsByLevelIndex.getValue(3),
                        difficulty = SongSearchDifficulty.MASTER,
                        notesTotal = 500, notesTap = 300, notesHold = 50,
                        notesSlide = 50, notesTouch = 50, notesBreak = 50
                    )
                ),
                charterChartIds = null
            )
        }
        val sortedByMasterDesc = SongSearchRules.sortMatches(
            candidates, SongSortOption.MASTER, ascending = false, selectLevel = null, ds = null
        )
        assertEquals(listOf(10100, 30100, 20100), sortedByMasterDesc.map { it.payload })

        // LXNS exact ID match keeps each distinct duplicate title separate
        val mapped = LxnsRecordMapper.convert(
            scores = listOf(
                LxnsRawScore(20100, "Same Title", "", 3, 99.0, null, null, 1000, 0.0, "", "standard"),
                LxnsRawScore(30100, "Same Title", "", 3, 100.0, "fc", null, 1200, 0.0, "", "standard"),
                LxnsRawScore(10100, "Same Title", "", 3, 100.5, "ap", null, 1400, 0.0, "", "dx")
            ),
            localSongs = listOf(songA, songB, songC)
        )
        assertEquals(listOf(20100, 30100, 10100), mapped.map { it.songId })
    }

    @Test
    fun blankSongTitles_handledSafelyInListMismatchAndTts() {
        val blankListItem = SongListItem(
            id = 7777, matchedChartIndex = null, title = "", artist = "",
            genre = "舞萌", imageUrl = "7777.png", isDx = true,
            isLatestUpdate = false, isUtage = false,
            levelLabels = listOf("1.0", "2.0", "3.0", "4.0"),
            utageLevel = "", utageKanji = "", utageComment = "", hasBuddy = false
        )
        val arranged = SongListRules.arrange(listOf(blankListItem), prioritizeNewSongs = true, hasExplicitSearchSort = false)
        assertEquals(listOf(7777), arranged.map { it.id })

        val summary = ProberRules.buildSummary(
            records = listOf(
                ProberRecord(
                    songId = 9991, title = "   ", type = "DX", level = "13",
                    levelIndex = 3, levelLabel = "Master", ds = 13.0,
                    achievements = 100.0, dxScore = 0, fc = "", fs = "", ra = 280, rate = "sss"
                )
            ),
            songs = emptyList(),
            source = ProberSource.DIVING_FISH,
            coverBaseUrl = ""
        )
        assertEquals("#9991", summary.mismatchPreviewText)
        assertNull(TtsRules.resolveReadingText(""))
        assertNull(TtsRules.resolveReadingText("   "))
    }

    @Test
    fun utageAndBuddyCharts_excludedFromDenominatorsAndPreservedForDetailAndFriends() {
        val utageSong = ProberSongMeta(
            songId = 100501, title = "Buddy Party", type = ProberRules.CHART_TYPE_DX,
            genre = ProberRules.GENRE_UTAGE, isNew = true, imageUrl = "100501.png",
            utageChartDs = 14.0, utageChartLevel = "14?"
        )
        val proberSummary = ProberRules.buildSummary(
            records = listOf(
                ProberRecord(
                    songId = 100501, title = "Buddy Party", type = "DX", level = "14?",
                    levelIndex = 0, levelLabel = "U·TA·GE", ds = 14.0,
                    achievements = 199.5, dxScore = 4000, fc = "ap", fs = "fsd", ra = 0, rate = "sssp"
                )
            ),
            songs = listOf(utageSong),
            source = ProberSource.DIVING_FISH,
            coverBaseUrl = ""
        )
        assertTrue(proberSummary.filteredRecords.isEmpty())
        assertTrue(proberSummary.oldBest35.isEmpty())
        assertTrue(proberSummary.newBest15.isEmpty())

        val levelCheck = ChecklistCalculator.buildLevelCheckData(
            songs = listOf(
                ChecklistSong(
                    100501, "Buddy Party", "DX", "舞萌DX 2025", "100501.png",
                    listOf(ChecklistChart(0, "14?", 14.0, isMaster = false))
                )
            ),
            records = listOf(ChecklistRecord(100501, 0, "14?", 100.5, "sssp", "ap", "fsd")),
            selectedLevel = "14"
        )
        assertEquals(0, levelCheck.progress.sss.total)

        val version = ChecklistCatalog.VERSIONS.first { it.versionName == "舞萌DX 2025" }
        val versionCheck = ChecklistCalculator.buildVersionCheckData(
            songs = listOf(
                ChecklistSong(
                    100501, "Buddy Party", "DX", "舞萌DX 2025", "100501.png",
                    listOf(ChecklistChart(0, "14?", 14.0, isMaster = false))
                )
            ),
            records = listOf(ChecklistRecord(100501, 0, "14?", 100.5, "sssp", "ap", "fsd")),
            version = version
        )
        assertEquals(0, versionCheck.progress.sss.total)

        // Friend ranking keeps UTAGE & deduplicates UTAGE_PLAYER2 to index 0
        val matcher = SharedFriendCatalogMatcher(
            listOf(
                SharedFriendCatalogChart(100501, "DX", SharedFriendDifficulty.UTAGE),
                SharedFriendCatalogChart(100501, "DX", SharedFriendDifficulty.UTAGE_PLAYER2)
            )
        )
        val mapped = matcher.map(listOf(SharedFriendRawScore(100501, "utage", 0, 199.5)))
        assertEquals(1, mapped.size)
        assertEquals(SharedFriendChartKey(100501, 0), mapped.single().key)
        assertEquals(1995000, mapped.single().achievement)

        // Song detail achievement formatting handles buddy 200% range
        assertEquals("199.5000%", SongDetailCalculator.formatAchievement(199.5))
    }

    @Test
    fun ratingThresholdsAndApBonus_consistentBetweenCalculators() {
        val criticalCases = listOf(
            Triple(150, 1005000, 337),
            Triple(150, 1004999, 334),
            Triple(150, 1000000, 324),
            Triple(150, 999999, 320),
            Triple(150, 995000, 314),
            Triple(150, 990000, 308),
            Triple(150, 989999, 305),
            Triple(150, 980000, 298),
            Triple(150, 970000, 291),
            Triple(150, 969999, 256),
            Triple(150, 940000, 236),
            Triple(150, 900000, 205),
            Triple(150, 800000, 163),
            Triple(150, 799999, 153),
            Triple(150, 750000, 135),
            Triple(150, 700000, 117),
            Triple(150, 600000, 86),
            Triple(150, 500000, 60),
            Triple(150, 400000, 38),
            Triple(150, 300000, 21),
            Triple(150, 200000, 9),
            Triple(150, 100000, 2),
            Triple(150, 99999, 0)
        )
        for ((level, achi, expectedBase) in criticalCases) {
            assertEquals(expectedBase, AchievementRatingCalculator.achievementToRating(level, achi, isAp = false))
            val expectedAp = if (level > 0 && achi > 0) expectedBase + 1 else expectedBase
            assertEquals(expectedAp, AchievementRatingCalculator.achievementToRating(level, achi, isAp = true))
            assertEquals(
                expectedBase,
                ProberRules.calculateRecordRating(level / 10.0, achi / 10000.0, isAp = false)
            )
            assertEquals(
                expectedAp,
                ProberRules.calculateRecordRating(level / 10.0, achi / 10000.0, isAp = true)
            )
        }
        // Over 100.5% clamps to 100.5%
        assertEquals(
            AchievementRatingCalculator.achievementToRating(150, 1005000, isAp = true),
            AchievementRatingCalculator.achievementToRating(150, 1010000, isAp = true)
        )
    }
}

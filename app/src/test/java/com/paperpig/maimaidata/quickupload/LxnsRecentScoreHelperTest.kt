package com.paperpig.maimaidata.quickupload

import com.paperpig.maimaidata.network.lxns.LxnsScore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LxnsRecentScoreHelperTest {

    @Test
    fun extractRecentScores_sortsByLastPlayedAndPlayTimeBeforeUploadTime() {
        val scores = listOf(
            // 高分 B50 曲目，很久以前玩过，但刚刚全量上传过
            LxnsScore(
                id = 1001,
                songName = "Old B50 Song",
                level = "14+",
                levelIndex = 3,
                achievements = 100.9500,
                type = "dx",
                lastPlayedTime = "2025-10-01T10:00:00Z",
                uploadTime = "2027-01-01T16:00:00Z"
            ),
            // 实际最新游玩第 2 首（通过 play_time）
            LxnsScore(
                id = 1002,
                songName = "Recent Song 2",
                level = "13+",
                levelIndex = 3,
                achievements = 99.4500,
                type = "dx",
                playTime = "2027-01-01T14:20:00Z",
                uploadTime = "2027-01-01T15:00:00Z"
            ),
            // 实际最新游玩第 1 首（通过 last_played_time）
            LxnsScore(
                id = 1003,
                songName = "Recent Song 1",
                level = "14",
                levelIndex = 4,
                achievements = 100.1200,
                fc = "fc",
                type = "standard",
                lastPlayedTime = "2027-01-01T14:35:00Z",
                uploadTime = "2027-01-01T15:00:00Z"
            ),
            // 实际最新游玩第 3 首
            LxnsScore(
                id = 1004,
                songName = "Recent Song 3",
                level = "13",
                levelIndex = 2,
                achievements = 100.5100,
                fc = "ap",
                type = "dx",
                lastPlayedTime = "2027-01-01T14:05:00Z",
                uploadTime = "2027-01-01T15:00:00Z"
            )
        )

        val recent = LxnsRecentScoreHelper.extractRecentScores(scores, emptyList(), limit = 3)
        assertEquals(3, recent.size)
        assertEquals("Recent Song 1", recent[0].title)
        assertEquals("Recent Song 2", recent[1].title)
        assertEquals("Recent Song 3", recent[2].title)
        assertTrue(recent[0].playedAtMillis > recent[1].playedAtMillis)
        assertTrue(recent[1].playedAtMillis > recent[2].playedAtMillis)
    }

    @Test
    fun extractRecentScores_fallsBackToUploadTimeWhenNoPlayTimePresent() {
        val scores = listOf(
            LxnsScore(
                id = 2001,
                songName = "Earlier Upload",
                level = "13",
                levelIndex = 3,
                achievements = 100.0,
                type = "dx",
                uploadTime = "2026-12-30T10:00:00Z"
            ),
            LxnsScore(
                id = 2002,
                songName = "Latest Upload",
                level = "13+",
                levelIndex = 3,
                achievements = 99.5,
                type = "dx",
                uploadTime = "2027-01-01T10:00:00Z"
            ),
            LxnsScore(
                id = 2003,
                songName = "No Timestamp",
                level = "14",
                levelIndex = 3,
                achievements = 100.9,
                type = "dx"
            )
        )

        val recent = LxnsRecentScoreHelper.extractRecentScores(scores, emptyList(), limit = 3)
        assertEquals(2, recent.size)
        assertEquals("Latest Upload", recent[0].title)
        assertEquals("Earlier Upload", recent[1].title)
    }

    @Test
    fun pickLatestHistoryEntry_returnsLastPlayEvenWhenLowerThanPb() {
        val history = listOf(
            // 之前的历史最高分 PB
            LxnsScore(
                id = 3001,
                songName = "Test Song",
                levelIndex = 3,
                achievements = 100.6500,
                fc = "ap",
                playTime = "2026-12-20T10:00:00Z",
                uploadTime = "2026-12-20T10:05:00Z"
            ),
            // 上次实际游玩成绩（未破记录）
            LxnsScore(
                id = 3001,
                songName = "Test Song",
                levelIndex = 3,
                achievements = 98.4200,
                fc = null,
                playTime = "2027-01-01T14:30:00Z",
                uploadTime = "2027-01-01T14:35:00Z"
            )
        )

        val latest = LxnsRecentScoreHelper.pickLatestHistoryEntry(history)
        assertEquals(98.4200, latest?.achievements ?: 0.0, 0.0001)
        assertEquals("2027-01-01T14:30:00Z", latest?.playTime)
    }

    @Test
    fun shouldReplaceExisting_protectsWahlapSinglePlayFromSameMinuteLxnsPb() {
        val ts = LxnsRecentScoreHelper.parseIsoTimestampMillis("2027-01-01T14:30:00Z")
        val wahlapSinglePlay = listOf(
            RecentScoreItem(
                title = "Song A",
                achievements = 98.4200,
                playedAtMillis = ts,
                source = RecentScoreItem.SOURCE_WAHLAP
            )
        )
        val lxnsPbSameTime = listOf(
            RecentScoreItem(
                title = "Song A",
                achievements = 100.6500,
                playedAtMillis = ts,
                source = RecentScoreItem.SOURCE_LXNS
            )
        )
        val lxnsHistorySameTime = listOf(
            RecentScoreItem(
                title = "Song A",
                achievements = 98.4200,
                playedAtMillis = ts,
                source = RecentScoreItem.SOURCE_LXNS_HISTORY
            )
        )

        // 同分钟的落雪 PB 不能覆盖舞萌 NET 单局实际成绩
        assertEquals(false, LxnsRecentScoreHelper.shouldReplaceExisting(wahlapSinglePlay, lxnsPbSameTime))
        // 若当前只有 PB，落雪单局历史成绩应立刻替换升级为单局成绩
        assertEquals(true, LxnsRecentScoreHelper.shouldReplaceExisting(lxnsPbSameTime, lxnsHistorySameTime))
    }

    @Test
    fun shouldReplaceExisting_partialPbBatchDoesNotOverwriteWahlapSinglePlay() {
        val ts = LxnsRecentScoreHelper.parseIsoTimestampMillis("2027-01-01T14:30:00Z")
        val wahlap = listOf(
            RecentScoreItem(title = "Song 1", achievements = 98.1, playedAtMillis = ts, source = RecentScoreItem.SOURCE_WAHLAP),
            RecentScoreItem(title = "Song 2", achievements = 97.2, playedAtMillis = ts - 60_000L, source = RecentScoreItem.SOURCE_WAHLAP)
        )
        val mixedIncoming = listOf(
            RecentScoreItem(title = "Song 1", achievements = 98.1, playedAtMillis = ts, source = RecentScoreItem.SOURCE_LXNS_HISTORY),
            RecentScoreItem(title = "Song 2", achievements = 100.5, playedAtMillis = ts - 60_000L, source = RecentScoreItem.SOURCE_LXNS)
        )
        assertEquals(false, LxnsRecentScoreHelper.shouldReplaceExisting(wahlap, mixedIncoming))
    }

    @Test
    fun extractRecentScores_deduplicatesSameChart() {
        val scores = listOf(
            LxnsScore(id = 500, songName = "Dup Song", levelIndex = 3, type = "dx", achievements = 99.1, dxStar = 3, playTime = "2027-01-01T15:00:00Z"),
            LxnsScore(id = 500, songName = "Dup Song", levelIndex = 3, type = "DX", achievements = 100.5, dxStar = 5, playTime = "2027-01-01T14:00:00Z"),
            LxnsScore(id = 501, songName = "Other Song", levelIndex = 3, type = "dx", achievements = 98.0, dxStar = 2, playTime = "2027-01-01T14:30:00Z")
        )
        val result = LxnsRecentScoreHelper.extractRecentScores(scores, emptyList(), limit = 3)
        assertEquals(2, result.size)
        assertEquals("Dup Song", result[0].title)
        assertEquals(99.1, result[0].achievements, 0.0001)
        assertEquals(3, result[0].dxStar)
        assertEquals("Other Song", result[1].title)
        assertEquals(2, result[1].dxStar)
    }
}

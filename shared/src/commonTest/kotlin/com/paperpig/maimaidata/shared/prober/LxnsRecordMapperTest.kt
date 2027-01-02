package com.paperpig.maimaidata.shared.prober

import kotlin.test.Test
import kotlin.test.assertEquals

class LxnsRecordMapperTest {

    @Test
    fun convert_matchesByBaseIdAndDisambiguatesByTitle() {
        val uniqueDx = ProberSongMeta(
            songId = 10411,
            title = "Unique DX",
            type = ProberRules.CHART_TYPE_DX,
            genre = "maimai",
            isNew = true,
            imageUrl = "10411.png",
            chartDsByLevelIndex = mapOf(3 to 14.2),
            chartLevelByLevelIndex = mapOf(3 to "14")
        )
        val candA = ProberSongMeta(
            songId = 20500,
            title = "Alpha Song",
            type = ProberRules.CHART_TYPE_SD,
            genre = "maimai",
            isNew = false,
            imageUrl = "20500.png",
            chartDsByLevelIndex = mapOf(3 to 13.5),
            chartLevelByLevelIndex = mapOf(3 to "13+")
        )
        val candB = ProberSongMeta(
            songId = 30500,
            title = "Beta Song",
            type = ProberRules.CHART_TYPE_SD,
            genre = "maimai",
            isNew = false,
            imageUrl = "30500.png",
            chartDsByLevelIndex = mapOf(3 to 12.8),
            chartLevelByLevelIndex = mapOf(3 to "12+")
        )

        val scores = listOf(
            LxnsRawScore(
                id = 411,
                songName = "Wrong Name",
                level = "",
                levelIndex = 3,
                achievements = 100.5,
                fc = "ap",
                fs = "fsd",
                dxScore = 2500,
                dxRating = 0.0,
                rate = "",
                type = "dx"
            ),
            LxnsRawScore(
                id = 500,
                songName = "beta song",
                level = "",
                levelIndex = 3,
                achievements = 99.6,
                fc = null,
                fs = null,
                dxScore = 1800,
                dxRating = 0.0,
                rate = "",
                type = "standard"
            )
        )

        val result = LxnsRecordMapper.convert(scores, listOf(uniqueDx, candA, candB))
        assertEquals(2, result.size)

        val first = result[0]
        assertEquals(10411, first.songId)
        assertEquals("Unique DX", first.title)
        assertEquals("DX", first.type)
        assertEquals("14", first.level)
        assertEquals("Master", first.levelLabel)
        assertEquals("sssp", first.rate)
        assertEquals(ProberRules.calculateRecordRating(14.2, 100.5, isAp = true), first.ra)

        val second = result[1]
        assertEquals(30500, second.songId)
        assertEquals("Beta Song", second.title)
        assertEquals("SD", second.type)
        assertEquals("12+", second.level)
        assertEquals("ssp", second.rate)
        assertEquals(ProberRules.calculateRecordRating(12.8, 99.6, isAp = false), second.ra)
    }

    @Test
    fun convert_handlesUtageAndUnmatchedFallbackRating() {
        val utage = ProberSongMeta(
            songId = 100123,
            title = "Party Chart",
            type = ProberRules.CHART_TYPE_DX,
            genre = ProberRules.GENRE_UTAGE,
            isNew = true,
            imageUrl = "100123.png",
            utageChartDs = 14.0,
            utageChartLevel = "14?"
        )

        val result = LxnsRecordMapper.convert(
            scores = listOf(
                LxnsRawScore(
                    id = 100999,
                    songName = "Party Chart",
                    level = "",
                    levelIndex = 0,
                    achievements = 100.5,
                    fc = "app",
                    fs = null,
                    dxScore = 1000,
                    dxRating = 333.9,
                    rate = "",
                    type = "utage"
                ),
                LxnsRawScore(
                    id = 8888,
                    songName = "Future Song",
                    level = "13+",
                    levelIndex = 3,
                    achievements = 98.2,
                    fc = "fc",
                    fs = "fs",
                    dxScore = 2000,
                    dxRating = 278.9,
                    rate = "",
                    type = "dx"
                )
            ),
            localSongs = listOf(utage)
        )

        val utageRecord = result[0]
        assertEquals(100123, utageRecord.songId)
        assertEquals("U·TA·GE", utageRecord.levelLabel)
        assertEquals("14?", utageRecord.level)
        assertEquals(0, utageRecord.ra)

        val unmatched = result[1]
        assertEquals(8888, unmatched.songId)
        assertEquals(0.0, unmatched.ds)
        assertEquals(278, unmatched.ra)
        assertEquals("sp", unmatched.rate)
    }

    @Test
    fun computeRate_coversAllRankThresholds() {
        assertEquals("sssp", LxnsRecordMapper.computeRate(100.5))
        assertEquals("sss", LxnsRecordMapper.computeRate(100.0))
        assertEquals("ssp", LxnsRecordMapper.computeRate(99.5))
        assertEquals("ss", LxnsRecordMapper.computeRate(99.0))
        assertEquals("sp", LxnsRecordMapper.computeRate(98.0))
        assertEquals("s", LxnsRecordMapper.computeRate(97.0))
        assertEquals("aaa", LxnsRecordMapper.computeRate(94.0))
        assertEquals("aa", LxnsRecordMapper.computeRate(90.0))
        assertEquals("a", LxnsRecordMapper.computeRate(80.0))
        assertEquals("bbb", LxnsRecordMapper.computeRate(75.0))
        assertEquals("bb", LxnsRecordMapper.computeRate(70.0))
        assertEquals("b", LxnsRecordMapper.computeRate(60.0))
        assertEquals("c", LxnsRecordMapper.computeRate(50.0))
        assertEquals("d", LxnsRecordMapper.computeRate(49.9999))
    }
}

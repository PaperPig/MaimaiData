package com.paperpig.maimaidata.shared.prober

import kotlin.math.floor

object LxnsRecordMapper {

    fun convert(
        scores: List<LxnsRawScore>,
        localSongs: List<ProberSongMeta>
    ): List<ProberRecord> {
        val index = LocalSongIndex.from(localSongs)
        return scores.map { score -> convertSingle(score, index) }
    }

    private fun convertSingle(score: LxnsRawScore, index: LocalSongIndex): ProberRecord {
        val isUtageInput = score.type == "utage" || score.id >= ProberRules.UTAGE_ID_THRESHOLD
        val mappedType = when (score.type) {
            "dx" -> ProberRules.CHART_TYPE_DX
            "standard" -> ProberRules.CHART_TYPE_SD
            else -> ProberRules.CHART_TYPE_DX
        }

        val matchedSong = if (isUtageInput) {
            index.findUtage(score.id, score.songName)
        } else {
            index.findNormal(mappedType, score.id, score.songName)
        }

        val isUtage = isUtageInput || matchedSong?.genre == ProberRules.GENRE_UTAGE
        val finalType = matchedSong?.type ?: mappedType
        val finalSongId = matchedSong?.songId ?: score.id
        val finalTitle = matchedSong?.title ?: score.songName

        val ds = matchedSong?.let { song ->
            if (isUtage) {
                song.utageChartDs ?: song.chartDsByLevelIndex.values.firstOrNull()
            } else {
                song.chartDsByLevelIndex[score.levelIndex]
            }
        } ?: 0.0

        val chartLevel = matchedSong?.let { song ->
            if (isUtage) {
                song.utageChartLevel ?: song.chartLevelByLevelIndex.values.firstOrNull()
            } else {
                song.chartLevelByLevelIndex[score.levelIndex]
            }
        }.orEmpty()

        val fc = score.fc.orEmpty()
        val fs = score.fs.orEmpty()
        val isAp = fc == "ap" || fc == "app"

        val ra = when {
            isUtage -> 0
            ds > 0.0 -> ProberRules.calculateRecordRating(ds, score.achievements, isAp)
            else -> floor(score.dxRating).toInt()
        }

        return ProberRecord(
            songId = finalSongId,
            title = finalTitle,
            type = finalType,
            level = score.level.ifBlank { chartLevel },
            levelIndex = score.levelIndex,
            levelLabel = toLevelLabel(score.levelIndex, isUtage),
            ds = ds,
            achievements = score.achievements,
            dxScore = score.dxScore,
            fc = fc,
            fs = fs,
            ra = ra,
            rate = score.rate.ifBlank { computeRate(score.achievements) }
        )
    }

    private fun toLevelLabel(levelIndex: Int, isUtage: Boolean): String {
        if (isUtage) return "U·TA·GE"
        return when (levelIndex) {
            0 -> "Basic"
            1 -> "Advanced"
            2 -> "Expert"
            3 -> "Master"
            4 -> "Re:MASTER"
            else -> ""
        }
    }

    fun computeRate(achievements: Double): String {
        return when {
            achievements >= 100.5 -> "sssp"
            achievements >= 100.0 -> "sss"
            achievements >= 99.5 -> "ssp"
            achievements >= 99.0 -> "ss"
            achievements >= 98.0 -> "sp"
            achievements >= 97.0 -> "s"
            achievements >= 94.0 -> "aaa"
            achievements >= 90.0 -> "aa"
            achievements >= 80.0 -> "a"
            achievements >= 75.0 -> "bbb"
            achievements >= 70.0 -> "bb"
            achievements >= 60.0 -> "b"
            achievements >= 50.0 -> "c"
            else -> "d"
        }
    }

    private class LocalSongIndex(
        private val byTypeAndExactId: Map<Pair<String, Int>, ProberSongMeta>,
        private val byTypeAndBaseId: Map<Pair<String, Int>, List<ProberSongMeta>>,
        private val byTypeAndTitle: Map<Pair<String, String>, List<ProberSongMeta>>,
        private val byTypeAndLowerTitle: Map<Pair<String, String>, List<ProberSongMeta>>,
        private val utageById: Map<Int, ProberSongMeta>,
        private val utageByTitle: Map<String, List<ProberSongMeta>>
    ) {
        fun findNormal(type: String, lxnsId: Int, songName: String): ProberSongMeta? {
            byTypeAndExactId[type to lxnsId]?.let { return it }

            val baseId = lxnsId % 10000
            val baseCandidates = byTypeAndBaseId[type to baseId].orEmpty()
            if (baseCandidates.size == 1) {
                return baseCandidates.first()
            }
            if (baseCandidates.size > 1) {
                baseCandidates.firstOrNull { it.title == songName }?.let { return it }
                baseCandidates.firstOrNull { it.title.equals(songName, ignoreCase = true) }
                    ?.let { return it }
            }

            byTypeAndTitle[type to songName]?.firstOrNull()?.let { return it }
            return byTypeAndLowerTitle[type to songName.lowercase()]?.firstOrNull()
        }

        fun findUtage(lxnsId: Int, songName: String): ProberSongMeta? {
            utageById[lxnsId]?.let { return it }
            return utageByTitle[songName]?.firstOrNull()
        }

        companion object {
            fun from(localSongs: List<ProberSongMeta>): LocalSongIndex {
                val normalSongs = localSongs.filter { it.genre != ProberRules.GENRE_UTAGE }
                val utageSongs = localSongs.filter { it.genre == ProberRules.GENRE_UTAGE }

                return LocalSongIndex(
                    byTypeAndExactId = normalSongs.associateBy { it.type to it.songId },
                    byTypeAndBaseId = normalSongs.groupBy { it.type to (it.songId % 10000) },
                    byTypeAndTitle = normalSongs.groupBy { it.type to it.title },
                    byTypeAndLowerTitle = normalSongs.groupBy {
                        it.type to it.title.lowercase()
                    },
                    utageById = utageSongs.associateBy { it.songId },
                    utageByTitle = utageSongs.groupBy { it.title }
                )
            }
        }
    }
}

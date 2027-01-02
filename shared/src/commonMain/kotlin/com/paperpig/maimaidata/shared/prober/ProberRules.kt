package com.paperpig.maimaidata.shared.prober

import com.paperpig.maimaidata.shared.rating.AchievementRatingCalculator
import kotlin.math.floor

object ProberRules {
    const val GENRE_UTAGE = "宴会場"
    const val UTAGE_ID_THRESHOLD = 100000
    const val CHART_TYPE_DX = "DX"
    const val CHART_TYPE_SD = "SD"
    const val BEST_OLD_LIMIT = 35
    const val BEST_NEW_LIMIT = 15

    internal fun roundHalfUpToInt(value: Double): Int = floor(value + 0.5).toInt()

    private fun roundHalfUpToLong(value: Double): Long = floor(value + 0.5).toLong()

    fun calculateRecordRating(ds: Double, achievements: Double, isAp: Boolean): Int {
        return AchievementRatingCalculator.achievementToRating(
            level = roundHalfUpToInt(ds * 10.0),
            achi = roundHalfUpToInt(achievements * 10000.0),
            isAp = isAp
        )
    }

    fun calculateMaxChartRating(ds: Double): Int {
        return AchievementRatingCalculator.achievementToRating(
            level = roundHalfUpToInt(ds * 10.0),
            achi = 1005000,
            isAp = true
        )
    }

    fun formatAchievement(achievements: Double): String {
        if (!achievements.isFinite()) return "0.0000%"
        val negative = achievements < 0.0
        val absValue = if (negative) -achievements else achievements
        val scaled = roundHalfUpToLong(absValue * 10000.0)
        val intPart = scaled / 10000L
        val fracPart = (scaled % 10000L).toString().padStart(4, '0')
        val sign = if (negative && scaled != 0L) "-" else ""
        return "$sign$intPart.$fracPart%"
    }

    fun formatRatingScope(current: Int, max: Int): String = "$current/$max"

    fun isUtageRecord(record: ProberRecord, matchedSong: ProberSongMeta?): Boolean {
        return if (matchedSong != null) {
            matchedSong.genre == GENRE_UTAGE
        } else {
            record.songId >= UTAGE_ID_THRESHOLD
        }
    }

    fun buildSummary(
        records: List<ProberRecord>,
        songs: List<ProberSongMeta>,
        source: ProberSource,
        coverBaseUrl: String
    ): ProberSummary {
        val songsById = songs.associateBy { it.songId }
        val filteredRecords = records.filterNot { record ->
            isUtageRecord(record, songsById[record.songId])
        }

        val sortedFiltered = filteredRecords.sortedByDescending { it.ra }
        val oldVersionRecords = sortedFiltered.filter { record ->
            val song = songsById[record.songId]
            song != null && song.genre != GENRE_UTAGE && !song.isNew
        }
        val newVersionRecords = sortedFiltered.filter { record ->
            val song = songsById[record.songId]
            song != null && song.genre != GENRE_UTAGE && song.isNew
        }

        val oldBest35 = oldVersionRecords.take(BEST_OLD_LIMIT)
        val newBest15 = newVersionRecords.take(BEST_NEW_LIMIT)

        val oldBest35RatingSum = oldBest35.sumOf {
            calculateRecordRating(it.ds, it.achievements, it.isAp)
        }
        val newBest15RatingSum = newBest15.sumOf {
            calculateRecordRating(it.ds, it.achievements, it.isAp)
        }

        val unmatchedRecords = filteredRecords.filter { songsById[it.songId] == null }
        val alertRecords = if (source == ProberSource.LXNS) {
            val b50Incomplete = oldBest35.size < BEST_OLD_LIMIT || newBest15.size < BEST_NEW_LIMIT
            val minThreshold = if (b50Incomplete) {
                0
            } else {
                minOf(oldBest35.last().ra, newBest15.last().ra)
            }
            unmatchedRecords.filter { it.ra > 0 && (b50Incomplete || it.ra >= minThreshold) }
        } else {
            unmatchedRecords
        }

        val oldVersionCards = oldVersionRecords.map { record ->
            toCardItem(record, songsById[record.songId], coverBaseUrl)
        }
        val newVersionCards = newVersionRecords.map { record ->
            toCardItem(record, songsById[record.songId], coverBaseUrl)
        }

        return ProberSummary(
            filteredRecords = filteredRecords,
            oldVersionRecords = oldVersionRecords,
            newVersionRecords = newVersionRecords,
            oldBest35 = oldBest35,
            newBest15 = newBest15,
            oldBest35RatingSum = oldBest35RatingSum,
            newBest15RatingSum = newBest15RatingSum,
            oldVersionCards = oldVersionCards,
            newVersionCards = newVersionCards,
            unmatchedRecords = unmatchedRecords,
            alertRecords = alertRecords,
            mismatchPreviewText = buildMismatchPreview(alertRecords)
        )
    }

    fun buildMismatchPreview(alertRecords: List<ProberRecord>): String? {
        if (alertRecords.isEmpty()) return null
        val missingTitles = alertRecords
            .distinctBy { it.songId }
            .map { it.title.ifBlank { "#${it.songId}" } }
        val preview = missingTitles.take(5).joinToString("、")
        val suffix = if (missingTitles.size > 5) " 等共 ${missingTitles.size} 首" else ""
        return "$preview$suffix"
    }

    fun resolveExportNickname(
        globalNickname: String,
        preferredSourceNickname: String?,
        divingFishNickname: String,
        divingFishUsername: String
    ): String {
        return globalNickname.takeIf { it.isNotEmpty() }
            ?: preferredSourceNickname?.takeIf { it.isNotBlank() }
            ?: divingFishNickname.takeIf { it.isNotEmpty() }
            ?: divingFishUsername
    }

    private fun toCardItem(
        record: ProberRecord,
        song: ProberSongMeta?,
        coverBaseUrl: String
    ): ProberRecordCardItem {
        val currentRating = calculateRecordRating(record.ds, record.achievements, record.isAp)
        val maxRating = calculateMaxChartRating(record.ds)
        val coverUrl = song?.imageUrl?.takeIf { it.isNotBlank() }?.let { "$coverBaseUrl$it" }
        return ProberRecordCardItem(
            songId = record.songId,
            title = record.title,
            coverUrl = coverUrl,
            levelDisplay = record.ds.toString(),
            achievementText = formatAchievement(record.achievements),
            ratingScopeText = formatRatingScope(currentRating, maxRating),
            levelIndex = record.levelIndex,
            isDxChart = record.type == CHART_TYPE_DX,
            fc = record.fc,
            fs = record.fs,
            rate = record.rate
        )
    }
}

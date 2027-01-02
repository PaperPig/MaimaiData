package com.paperpig.maimaidata.quickupload

import android.content.Context
import android.util.Log
import com.paperpig.maimaidata.crawler.LxnsHtmlUploader
import com.paperpig.maimaidata.crawler.WahlapRecordPageParser
import com.paperpig.maimaidata.db.entity.ChartEntity
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.model.DifficultyType
import com.paperpig.maimaidata.network.MaimaiDataClient
import com.paperpig.maimaidata.network.lxns.LxnsApiException
import com.paperpig.maimaidata.network.lxns.LxnsClient
import com.paperpig.maimaidata.network.lxns.LxnsScore
import com.paperpig.maimaidata.utils.Constants
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 基于落雪查分器 API 获取最近游玩的成绩：
 * 先按 `/api/v0/user/maimai/player/scores` 的 `last_played_time` / `play_time` 选出最近游玩的曲目，
 * 再对前 3 首逐曲调用 `/api/v0/user/maimai/player/score/history?song_id=...&level_index=...&song_type=...`
 * 取最新一条记录替换为该谱面的上次实际游玩成绩（而非历史最高分 PB）。
 */
object LxnsRecentScoreHelper {

    private const val TAG = "LxnsRecentScoreHelper"
    private const val MAX_ITEMS = 5
    private const val HISTORY_LOOKUP_LIMIT = 3
    private const val SAME_SESSION_TOLERANCE_MS = 60_000L

    private val DISPLAY_DATE_PATTERN = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm", Locale.ROOT)

    fun parseIsoTimestampMillis(raw: String?): Long {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return 0L
        return runCatching { Instant.parse(text).toEpochMilli() }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(text).toInstant().toEpochMilli() }.getOrNull()
            ?: 0L
    }

    /**
     * 拉取落雪 `/scores` 后按游玩时间筛选，并对最近 3 首补查逐曲 `/score/history` 合并保存。
     */
    fun fetchAndSaveRecentScores(
        context: Context,
        userToken: String,
        localSongs: List<SongWithChartsEntity>,
        lxnsClient: LxnsClient = LxnsClient.instance,
        limit: Int = MAX_ITEMS
    ): List<RecentScoreItem> {
        val allScores = lxnsClient.fetchUserScores(userToken)
        return enrichAndSaveFromScores(
            context = context,
            userToken = userToken,
            lxnsScores = allScores,
            localSongs = localSongs,
            lxnsClient = lxnsClient,
            limit = limit
        )
    }

    /**
     * 在已拿到 `/scores` 列表的前提下，对最近游玩的曲目逐曲查 `/score/history` 获取上次实际成绩并保存。
     * 每条记录按是否成功命中历史记录独立标记 `source`，避免将 PB 误标为单局历史。
     */
    fun enrichAndSaveFromScores(
        context: Context,
        userToken: String,
        lxnsScores: List<LxnsScore>,
        localSongs: List<SongWithChartsEntity>,
        lxnsClient: LxnsClient = LxnsClient.instance,
        limit: Int = MAX_ITEMS
    ): List<RecentScoreItem> {
        val topCharts = selectMostRecentCharts(lxnsScores, limit)
        if (topCharts.isEmpty()) {
            return RecentScoreStore.getRecentScores(context)
        }

        var stopHistoryLookup = false
        val resolvedPairs = topCharts.mapIndexed { idx, bestScore ->
            if (idx >= HISTORY_LOOKUP_LIMIT || userToken.isBlank() || stopHistoryLookup) {
                bestScore to RecentScoreItem.SOURCE_LXNS
            } else {
                val historyResult = runCatching {
                    lxnsClient.fetchUserScoreHistory(
                        userToken = userToken,
                        songId = bestScore.id,
                        levelIndex = bestScore.levelIndex,
                        songType = bestScore.type.takeIf { it.isNotBlank() }
                    )
                }
                val error = historyResult.exceptionOrNull()
                if (error is LxnsApiException && error.statusCode in setOf(401, 403, 429)) {
                    Log.w(TAG, "Stopping chart history lookup due to HTTP ${error.statusCode}")
                    stopHistoryLookup = true
                } else if (error != null) {
                    Log.d(TAG, "Chart score history lookup failed for ${bestScore.id}: ${error.message}")
                }

                val latestPlay = pickLatestHistoryEntry(historyResult.getOrDefault(emptyList()))
                if (latestPlay != null) {
                    bestScore.copy(
                        achievements = latestPlay.achievements,
                        fc = latestPlay.fc,
                        fs = latestPlay.fs,
                        dxScore = latestPlay.dxScore,
                        dxStar = latestPlay.dxStar,
                        dxRating = latestPlay.dxRating,
                        rate = latestPlay.rate.ifBlank { bestScore.rate },
                        playTime = latestPlay.playTime ?: bestScore.playTime,
                        uploadTime = latestPlay.uploadTime ?: bestScore.uploadTime,
                        lastPlayedTime = latestPlay.playTime ?: latestPlay.lastPlayedTime ?: bestScore.lastPlayedTime
                    ) to RecentScoreItem.SOURCE_LXNS_HISTORY
                } else {
                    bestScore to RecentScoreItem.SOURCE_LXNS
                }
            }
        }

        val items = convertOrderedScoresWithSources(resolvedPairs, localSongs)
        return saveIfBetterOrNewer(context, items)
    }

    /**
     * 从某张谱面的历史记录列表中选出「最新一条」（严格按实际游玩时间/上传时间取最新）。
     */
    fun pickLatestHistoryEntry(history: List<LxnsScore>): LxnsScore? {
        val valid = history.filter { it.achievements >= 0.0 }
        if (valid.isEmpty()) return null
        return valid.maxWithOrNull(
            compareBy<LxnsScore> {
                maxOf(
                    parseIsoTimestampMillis(it.playTime),
                    parseIsoTimestampMillis(it.lastPlayedTime)
                )
            }.thenBy {
                parseIsoTimestampMillis(it.uploadTime)
            }
        )
    }

    /**
     * 优先按实际游玩时间（last_played_time / play_time）倒序排序并按谱面去重；
     * 若账号内所有成绩均无游玩时间，再回退按 upload_time 倒序排序。
     */
    fun extractRecentScores(
        lxnsScores: List<LxnsScore>,
        localSongs: List<SongWithChartsEntity>,
        limit: Int = MAX_ITEMS,
        source: String = RecentScoreItem.SOURCE_LXNS
    ): List<RecentScoreItem> {
        val ordered = selectMostRecentCharts(lxnsScores, limit)
        if (ordered.isEmpty()) return emptyList()
        return convertOrderedScoresWithSources(ordered.map { it to source }, localSongs)
    }

    private fun selectMostRecentCharts(
        lxnsScores: List<LxnsScore>,
        limit: Int
    ): List<LxnsScore> {
        val valid = lxnsScores.filter { it.achievements >= 0.0 }
        if (valid.isEmpty()) return emptyList()

        data class TimedScore(
            val score: LxnsScore,
            val playedMillis: Long,
            val uploadMillis: Long
        )

        val timed = valid.map { s ->
            val lastPlayed = parseIsoTimestampMillis(s.lastPlayedTime)
            val playTime = parseIsoTimestampMillis(s.playTime)
            val uploadTime = parseIsoTimestampMillis(s.uploadTime)
            TimedScore(
                score = s,
                playedMillis = maxOf(lastPlayed, playTime),
                uploadMillis = uploadTime
            )
        }

        val withPlayTime = timed.filter { it.playedMillis > 0L }
        val sorted = if (withPlayTime.isNotEmpty()) {
            withPlayTime.sortedWith(
                compareByDescending<TimedScore> { it.playedMillis }
                    .thenByDescending { it.uploadMillis }
            )
        } else {
            timed.filter { it.uploadMillis > 0L }
                .sortedByDescending { it.uploadMillis }
        }

        return sorted
            .distinctBy { Triple(it.score.id, it.score.type.lowercase(Locale.ROOT), it.score.levelIndex) }
            .take(limit)
            .map { it.score }
    }

    private fun convertOrderedScoresWithSources(
        orderedPairs: List<Pair<LxnsScore, String>>,
        localSongs: List<SongWithChartsEntity>
    ): List<RecentScoreItem> {
        val index = LocalSongLookup.from(localSongs)
        val formatter = DISPLAY_DATE_PATTERN.withZone(ZoneId.systemDefault())
        return orderedPairs.map { (s, itemSource) ->
            val normalizedType = s.type.lowercase(Locale.ROOT)
            val isUtageInput = normalizedType == "utage" || s.id >= Constants.UTAGE_ID_THRESHOLD
            val mappedType = when (normalizedType) {
                "dx" -> Constants.CHART_TYPE_DX
                "standard" -> Constants.CHART_TYPE_SD
                else -> Constants.CHART_TYPE_DX
            }
            val matchedSong = if (isUtageInput) {
                index.findUtage(s.id, s.songName)
            } else {
                index.findNormal(mappedType, s.id, s.songName)
            }
            val isUtage = isUtageInput || matchedSong?.songData?.genre == Constants.GENRE_UTAGE
            val matchedChart = matchedSong?.let { findChart(it, s.levelIndex, isUtage) }
            val finalSongId = matchedSong?.songData?.id ?: s.id
            val finalTitle = matchedSong?.songData?.title?.takeIf { it.isNotBlank() } ?: s.songName
            val finalLevelIndex = if (isUtage) LxnsHtmlUploader.UTAGE_DIFFICULTY else s.levelIndex
            val imageUrl = when {
                matchedSong != null && matchedSong.songData.imageUrl.isNotBlank() ->
                    MaimaiDataClient.IMAGE_BASE_URL + matchedSong.songData.imageUrl
                !isUtage && finalSongId > 0 && finalSongId < Constants.UTAGE_ID_THRESHOLD ->
                    "${LxnsClient.COVER_URL}${finalSongId % 10000}.png"
                else -> ""
            }
            val playedMillis = maxOf(
                parseIsoTimestampMillis(s.lastPlayedTime),
                parseIsoTimestampMillis(s.playTime)
            )
            val uploadMillis = parseIsoTimestampMillis(s.uploadTime)
            val effectiveMillis = if (playedMillis > 0L) playedMillis else uploadMillis
            val playDate = if (effectiveMillis > 0L) {
                runCatching { formatter.format(Instant.ofEpochMilli(effectiveMillis)) }
                    .getOrDefault("")
            } else {
                ""
            }

            val resolvedDxStar = when {
                s.dxStar in 1..5 -> s.dxStar
                s.dxScore > 0 && matchedChart != null && matchedChart.notesTotal > 0 ->
                    WahlapRecordPageParser.computeDxStar(s.dxScore, matchedChart.notesTotal * 3)
                else -> 0
            }

            RecentScoreItem(
                title = finalTitle,
                songId = finalSongId,
                levelIndex = finalLevelIndex,
                chartType = matchedSong?.songData?.type ?: mappedType,
                ds = matchedChart?.ds ?: 0.0,
                level = s.level.ifBlank { matchedChart?.level.orEmpty() },
                achievements = s.achievements,
                dxStar = resolvedDxStar,
                fc = s.fc.orEmpty(),
                fs = s.fs.orEmpty(),
                imageUrl = imageUrl,
                localCoverPath = "",
                playDate = playDate,
                playedAtMillis = effectiveMillis,
                source = itemSource
            )
        }
    }

    /**
     * 合并策略：
     * - 仅当列表前 3 条（展示条目）全部属于单局真实成绩时，才视该批次为单局批次；
     * - 已有真实单局数据时，绝对不被同会话（1 分钟容差内）的 PB 覆盖；
     * - 同为单局数据时，舞萌 NET `/record/` 与落雪 `/score/history` 按时间优先，时间相同保留 NET 单局记录。
     */
    fun shouldReplaceExisting(
        existing: List<RecentScoreItem>,
        incoming: List<RecentScoreItem>
    ): Boolean {
        if (incoming.isEmpty()) return false
        if (existing.isEmpty()) return true

        val existingHead = existing.take(HISTORY_LOOKUP_LIMIT)
        val incomingHead = incoming.take(HISTORY_LOOKUP_LIMIT)
        val existingIsWahlap = existingHead.all { it.source == RecentScoreItem.SOURCE_WAHLAP }
        val existingIsSinglePlay = existingHead.all { RecentScoreItem.isSinglePlaySource(it.source) }
        val incomingIsSinglePlay = incomingHead.all { RecentScoreItem.isSinglePlaySource(it.source) }

        val existingLatest = existing.maxOfOrNull { it.playedAtMillis } ?: 0L
        val incomingLatest = incoming.maxOfOrNull { it.playedAtMillis } ?: 0L

        if (existingIsSinglePlay && !incomingIsSinglePlay) {
            return existingLatest == 0L || incomingLatest > existingLatest + SAME_SESSION_TOLERANCE_MS
        }

        if (!existingIsSinglePlay && incomingIsSinglePlay) {
            return incomingLatest + SAME_SESSION_TOLERANCE_MS >= existingLatest
        }

        if (existingIsWahlap && incomingHead.any { it.source != RecentScoreItem.SOURCE_WAHLAP }) {
            return existingLatest == 0L || incomingLatest > existingLatest + SAME_SESSION_TOLERANCE_MS
        }

        return incomingLatest >= existingLatest
    }

    fun saveIfBetterOrNewer(
        context: Context,
        incoming: List<RecentScoreItem>
    ): List<RecentScoreItem> {
        val existing = RecentScoreStore.getRecentScores(context)
        if (!shouldReplaceExisting(existing, incoming)) {
            return existing
        }
        RecentScoreStore.saveRecentScores(context, incoming)
        return incoming
    }

    private fun findChart(
        song: SongWithChartsEntity,
        levelIndex: Int,
        isUtage: Boolean
    ): ChartEntity? {
        if (isUtage) {
            return song.charts.firstOrNull { it.difficultyType == DifficultyType.UTAGE }
                ?: song.charts.firstOrNull()
        }
        val targetDiff = when (levelIndex) {
            0 -> DifficultyType.BASIC
            1 -> DifficultyType.ADVANCED
            2 -> DifficultyType.EXPERT
            3 -> DifficultyType.MASTER
            4 -> DifficultyType.REMASTER
            else -> DifficultyType.UNKNOWN
        }
        return song.charts.firstOrNull { it.difficultyType == targetDiff }
    }

    private class LocalSongLookup(
        private val byTypeAndExactId: Map<Pair<String, Int>, SongWithChartsEntity>,
        private val byTypeAndBaseId: Map<Pair<String, Int>, List<SongWithChartsEntity>>,
        private val byTypeAndTitle: Map<Pair<String, String>, List<SongWithChartsEntity>>,
        private val byTypeAndLowerTitle: Map<Pair<String, String>, List<SongWithChartsEntity>>,
        private val utageById: Map<Int, SongWithChartsEntity>,
        private val utageByTitle: Map<String, List<SongWithChartsEntity>>
    ) {
        fun findNormal(type: String, lxnsId: Int, songName: String): SongWithChartsEntity? {
            byTypeAndExactId[type to lxnsId]?.let { return it }
            val baseId = lxnsId % 10000
            val baseCandidates = byTypeAndBaseId[type to baseId].orEmpty()
            if (baseCandidates.size == 1) return baseCandidates.first()
            if (baseCandidates.size > 1) {
                baseCandidates.firstOrNull { it.songData.title == songName }?.let { return it }
                baseCandidates.firstOrNull { it.songData.title.equals(songName, ignoreCase = true) }
                    ?.let { return it }
            }
            byTypeAndTitle[type to songName]?.firstOrNull()?.let { return it }
            return byTypeAndLowerTitle[type to songName.lowercase(Locale.ROOT)]?.firstOrNull()
        }

        fun findUtage(lxnsId: Int, songName: String): SongWithChartsEntity? {
            utageById[lxnsId]?.let { return it }
            return utageByTitle[songName]?.firstOrNull()
        }

        companion object {
            fun from(localSongs: List<SongWithChartsEntity>): LocalSongLookup {
                val normalSongs = localSongs.filter { it.songData.genre != Constants.GENRE_UTAGE }
                val utageSongs = localSongs.filter { it.songData.genre == Constants.GENRE_UTAGE }
                return LocalSongLookup(
                    byTypeAndExactId = normalSongs.associateBy { it.songData.type to it.songData.id },
                    byTypeAndBaseId = normalSongs.groupBy { it.songData.type to (it.songData.id % 10000) },
                    byTypeAndTitle = normalSongs.groupBy { it.songData.type to it.songData.title },
                    byTypeAndLowerTitle = normalSongs.groupBy {
                        it.songData.type to it.songData.title.lowercase(Locale.ROOT)
                    },
                    utageById = utageSongs.associateBy { it.songData.id },
                    utageByTitle = utageSongs.groupBy { it.songData.title }
                )
            }
        }
    }
}

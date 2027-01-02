package com.paperpig.maimaidata.crawler

import android.util.Log
import com.paperpig.maimaidata.MaimaiDataApplication
import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.model.DifficultyType
import com.paperpig.maimaidata.network.MaimaiDataClient
import com.paperpig.maimaidata.network.lxns.LxnsClient
import com.paperpig.maimaidata.quickupload.LxnsRecentScoreHelper
import com.paperpig.maimaidata.quickupload.RecentScoreItem
import com.paperpig.maimaidata.quickupload.RecentScoreStore
import com.paperpig.maimaidata.quickupload.ScoreWidgetProvider
import com.paperpig.maimaidata.utils.Constants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * 解析舞萌 NET `record/`（最近游玩记录）页面 HTML，
 * 结合本地曲库补全定数/等级并异步缓存曲绘供桌面小组件展示。
 */
object WahlapRecordPageParser {

    private const val TAG = "WahlapRecordParser"
    const val RECORD_URL = "https://maimai.wahlap.com/maimai-mobile/record/"
    private const val NET_HOST_BASE = "https://maimai.wahlap.com"
    private const val MAX_RECENT_ITEMS = 5
    private const val COVER_TIMEOUT_SECONDS = 8L

    private val CHINA_ZONE = ZoneId.of("Asia/Shanghai")
    private val PLAY_DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm", Locale.ROOT)

    private val TOP_CONTAINER_SPLIT_REGEX = Regex(
        """(?=<div[^>]*class="[^"]*\bplaylog_top_container\b[^"]*")"""
    )
    private val FALLBACK_SPLIT_REGEX = Regex(
        """(?=<div[^>]*class="[^"]*\bp_10\b[^"]*\bv_b\b[^"]*")"""
    )
    private val DIFF_IMG_REGEX = Regex(
        """/img/diff_(basic|advanced|expert|master|remaster|utage)(?:_[^".]+)?\.png""",
        RegexOption.IGNORE_CASE
    )
    private val TITLE_BEFORE_BODY_REGEX = Regex(
        """<div[^>]*class="[^"]*\bbasic_block\b[^"]*"[^>]*>([\s\S]*?)</div>\s*<div[^>]*class="[^"]*\bp_r\b[^"]*\bf_0\b"""
    )
    private val TITLE_BLOCK_REGEX = Regex(
        """<div[^>]*class="[^"]*\bbasic_block\b[^"]*"[^>]*>([\s\S]*?)</div>"""
    )
    private val LEVEL_ICON_DIV_REGEX = Regex(
        """<div[^>]*class="[^"]*\bplaylog_level_icon\b[^"]*"[^>]*>([\s\S]*?)</div>""",
        RegexOption.IGNORE_CASE
    )
    private val EFFECT_ICON_DIV_REGEX = Regex(
        """<div[^>]*class="[^"]*\bplaylog_music_effect_icon\b[^"]*"[^>]*>[\s\S]*?</div>""",
        RegexOption.IGNORE_CASE
    )
    private val LEVEL_LINE_PREFIX_REGEX = Regex("""^\d{1,2}\+?\??$""")
    private val SPAN_TAG_REGEX = Regex("""<span[^>]*>[\s\S]*?</span>""")
    private val ACHIEVEMENT_REGEX = Regex(
        """class="[^"]*\bplaylog_achievement_txt\b[^"]*"[^>]*>([\s\S]*?)</div>"""
    )
    private val COVER_IMG_REGEX = Regex(
        """<img[^>]*src="((?:https?://[^"]+)?(?:/maimai-mobile)?/img/Music/[^"]+)"[^>]*>""",
        RegexOption.IGNORE_CASE
    )
    private val DX_STAR_IMG_REGEX = Regex(
        """(?:music_icon_)?dxstar_(?:detail_)?([1-5])\.png""",
        RegexOption.IGNORE_CASE
    )
    private val DX_SCORE_RATIO_REGEX = Regex(
        """playlog_score_block[\s\S]*?([\d,]+)\s*/\s*([\d,]+)""",
        RegexOption.IGNORE_CASE
    )
    private val PLAY_DATE_REGEX = Regex("""(\d{4}/\d{2}/\d{2}\s+\d{2}:\d{2})""")
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
    private val NUMERIC_ENTITY_REGEX = Regex("""&#(x?[0-9a-fA-F]+);""")

    data class ParsedPlayRecord(
        val title: String,
        val levelIndex: Int,
        val level: String = "",
        val chartType: String,
        val achievements: Double,
        val dxStar: Int,
        val fc: String,
        val fs: String,
        val coverUrl: String,
        val playDate: String,
        val playedAtMillis: Long
    )

    fun parse(html: String, limit: Int = MAX_RECENT_ITEMS): List<ParsedPlayRecord> {
        if (html.isBlank()) return emptyList()
        var blocks = TOP_CONTAINER_SPLIT_REGEX.split(html).drop(1)
        if (blocks.isEmpty()) {
            blocks = FALLBACK_SPLIT_REGEX.split(html).drop(1)
        }
        val result = mutableListOf<ParsedPlayRecord>()

        for (block in blocks) {
            if (result.size >= limit) break
            val diffName = DIFF_IMG_REGEX.find(block)?.groupValues?.get(1)?.lowercase(Locale.ROOT) ?: continue
            val levelIndex = when (diffName) {
                "basic" -> 0
                "advanced" -> 1
                "expert" -> 2
                "master" -> 3
                "remaster" -> 4
                "utage" -> LxnsHtmlUploader.UTAGE_DIFFICULTY
                else -> 3
            }

            val rawTitleHtml = TITLE_BEFORE_BODY_REGEX.find(block)?.groupValues?.get(1)
                ?: TITLE_BLOCK_REGEX.find(block)?.groupValues?.get(1)
                ?: continue
            val parsedLevel = LEVEL_ICON_DIV_REGEX.find(rawTitleHtml)?.groupValues?.get(1)
                ?.replace(HTML_TAG_REGEX, "")
                ?.trim()
                .orEmpty()
            // 先移除等级图标 div（如 <div class="playlog_level_icon">12+</div>）与宴会场标记，再保留曲名
            val strippedTitle = unescapeHtml(
                rawTitleHtml
                    .replace(LEVEL_ICON_DIV_REGEX, "")
                    .replace(EFFECT_ICON_DIV_REGEX, "")
                    .replace(SPAN_TAG_REGEX, "")
                    .replace(HTML_TAG_REGEX, "")
            )
            val titleLines = strippedTitle.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val cleanedTitle = when {
                titleLines.size >= 2 && LEVEL_LINE_PREFIX_REGEX.matches(titleLines.first()) ->
                    titleLines.drop(1).joinToString(" ")
                else -> titleLines.joinToString(" ")
            }
            if (cleanedTitle.isBlank()) continue

            val rawAchievement = ACHIEVEMENT_REGEX.find(block)?.groupValues?.get(1)
                ?.replace(HTML_TAG_REGEX, "")
                ?.replace("%", "")
                ?.trim()
                ?: continue
            val achievements = rawAchievement.toDoubleOrNull() ?: continue

            val chartType = when {
                block.contains("music_standard.png", ignoreCase = true) -> Constants.CHART_TYPE_SD
                block.contains("music_dx.png", ignoreCase = true) -> Constants.CHART_TYPE_DX
                else -> Constants.CHART_TYPE_DX
            }

            val fc = when {
                block.contains("/playlog/applus.png", ignoreCase = true) ||
                    block.contains("playlog_applus.png", ignoreCase = true) ||
                    block.contains("music_icon_app.png", ignoreCase = true) -> "app"
                block.contains("/playlog/ap.png", ignoreCase = true) ||
                    block.contains("playlog_ap.png", ignoreCase = true) ||
                    block.contains("music_icon_ap.png", ignoreCase = true) -> "ap"
                block.contains("/playlog/fcplus.png", ignoreCase = true) ||
                    block.contains("playlog_fcplus.png", ignoreCase = true) ||
                    block.contains("music_icon_fcp.png", ignoreCase = true) -> "fcp"
                block.contains("/playlog/fc.png", ignoreCase = true) ||
                    block.contains("playlog_fc.png", ignoreCase = true) ||
                    block.contains("music_icon_fc.png", ignoreCase = true) -> "fc"
                else -> ""
            }

            val fs = when {
                block.contains("/playlog/fsdplus.png", ignoreCase = true) ||
                    block.contains("playlog_fsdplus.png", ignoreCase = true) ||
                    block.contains("music_icon_fdxp.png", ignoreCase = true) -> "fsdp"
                block.contains("/playlog/fsd.png", ignoreCase = true) ||
                    block.contains("playlog_fsd.png", ignoreCase = true) ||
                    block.contains("music_icon_fdx.png", ignoreCase = true) -> "fsd"
                block.contains("/playlog/fsplus.png", ignoreCase = true) ||
                    block.contains("playlog_fsplus.png", ignoreCase = true) ||
                    block.contains("music_icon_fsp.png", ignoreCase = true) -> "fsp"
                block.contains("/playlog/fs.png", ignoreCase = true) ||
                    block.contains("playlog_fs.png", ignoreCase = true) ||
                    block.contains("music_icon_fs.png", ignoreCase = true) -> "fs"
                else -> ""
            }

            val dxStar = parseDxStarFromBlock(block)

            val rawCover = COVER_IMG_REGEX.find(block)?.groupValues?.get(1)?.trim().orEmpty()
            val coverUrl = when {
                rawCover.isBlank() -> ""
                rawCover.startsWith("http", ignoreCase = true) -> rawCover
                rawCover.startsWith("/maimai-mobile/") -> "$NET_HOST_BASE$rawCover"
                rawCover.startsWith("/") -> "$NET_HOST_BASE/maimai-mobile$rawCover"
                else -> "$NET_HOST_BASE/maimai-mobile/$rawCover"
            }

            val playDate = PLAY_DATE_REGEX.find(block)?.groupValues?.get(1)
                ?.replace(WHITESPACE_REGEX, " ")
                .orEmpty()
            val playedAtMillis = parseWahlapDateMillis(playDate)

            result.add(
                ParsedPlayRecord(
                    title = cleanedTitle,
                    levelIndex = levelIndex,
                    level = parsedLevel,
                    chartType = chartType,
                    achievements = achievements,
                    dxStar = dxStar,
                    fc = fc,
                    fs = fs,
                    coverUrl = coverUrl,
                    playDate = playDate,
                    playedAtMillis = playedAtMillis
                )
            )
        }

        return result
    }

    fun parseWahlapDateMillis(playDate: String): Long {
        if (playDate.isBlank()) return 0L
        return runCatching {
            LocalDateTime.parse(playDate.trim(), PLAY_DATE_FORMATTER)
                .atZone(CHINA_ZONE)
                .toInstant()
                .toEpochMilli()
        }.getOrDefault(0L)
    }

    /**
     * 按舞萌 DX 官方阈值由 DX 分与满分计算星数（85% / 90% / 93% / 95% / 97% 对应 1~5★）。
     */
    fun computeDxStar(dxScore: Int, maxDxScore: Int): Int {
        if (dxScore <= 0 || maxDxScore <= 0) return 0
        val ratio = dxScore.toDouble() / maxDxScore.toDouble()
        return when {
            ratio >= 0.97 -> 5
            ratio >= 0.95 -> 4
            ratio >= 0.93 -> 3
            ratio >= 0.90 -> 2
            ratio >= 0.85 -> 1
            else -> 0
        }
    }

    private fun parseDxStarFromBlock(block: String): Int {
        DX_STAR_IMG_REGEX.find(block)?.groupValues?.get(1)?.toIntOrNull()?.let { star ->
            if (star in 1..5) return star
        }
        val ratioMatch = DX_SCORE_RATIO_REGEX.find(block) ?: return 0
        val current = ratioMatch.groupValues[1].replace(",", "").toIntOrNull() ?: return 0
        val max = ratioMatch.groupValues[2].replace(",", "").toIntOrNull() ?: return 0
        return computeDxStar(current, max)
    }

    @JvmStatic
    fun saveFromRecordHtml(netHttpClient: OkHttpClient, html: String) {
        val parsedList = parse(html, MAX_RECENT_ITEMS)
        Log.d(TAG, "Parsed ${parsedList.size} recent play records from Wahlap /record/")
        if (parsedList.isEmpty()) return

        val app = MaimaiDataApplication.instance
        val allSongs = runCatching {
            AppDataBase.getInstance().songWithChartDao().getAllSongsWithChartsSync()
        }.getOrDefault(emptyList())
        val songsByExactTitle = allSongs.groupBy { it.songData.title }
        val songsByLowerTitle = allSongs.groupBy { it.songData.title.trim().lowercase(Locale.ROOT) }
        val songsByImageName = allSongs
            .filter { it.songData.imageUrl.isNotBlank() }
            .groupBy { it.songData.imageUrl.substringAfterLast('/').lowercase(Locale.ROOT) }

        val itemsWithCoverUrls = parsedList.map { rec ->
            val coverFileName = rec.coverUrl.substringAfterLast('/').substringBefore('?').lowercase(Locale.ROOT)
            val candidates = songsByExactTitle[rec.title]
                ?: songsByLowerTitle[rec.title.trim().lowercase(Locale.ROOT)]
                ?: songsByImageName[coverFileName]
                ?: emptyList()
            val matchedSong = matchSong(candidates, rec)
            val matchedChart = matchedSong?.charts?.firstOrNull {
                it.difficultyType == levelIndexToDifficultyType(rec.levelIndex)
            }
            val songId = matchedSong?.songData?.id ?: 0
            val isUtage = rec.levelIndex == LxnsHtmlUploader.UTAGE_DIFFICULTY ||
                matchedSong?.songData?.genre == Constants.GENRE_UTAGE ||
                songId >= Constants.UTAGE_ID_THRESHOLD

            val fallbackImageUrl = when {
                matchedSong != null && matchedSong.songData.imageUrl.isNotBlank() ->
                    MaimaiDataClient.IMAGE_BASE_URL + matchedSong.songData.imageUrl
                !isUtage && songId > 0 ->
                    "${LxnsClient.COVER_URL}${songId % 10000}.png"
                else -> rec.coverUrl
            }

            val existingCache = existingCoverFileIfPresent(app, songId, rec.title)
            val item = RecentScoreItem(
                title = rec.title,
                songId = songId,
                levelIndex = rec.levelIndex,
                chartType = rec.chartType,
                ds = matchedChart?.ds ?: 0.0,
                level = matchedChart?.level?.takeIf { it.isNotBlank() } ?: rec.level,
                achievements = rec.achievements,
                dxStar = rec.dxStar,
                fc = rec.fc,
                fs = rec.fs,
                imageUrl = fallbackImageUrl.ifBlank { rec.coverUrl },
                localCoverPath = existingCache?.absolutePath.orEmpty(),
                playDate = rec.playDate,
                playedAtMillis = rec.playedAtMillis,
                source = RecentScoreItem.SOURCE_WAHLAP
            )
            Triple(item, rec.coverUrl.ifBlank { fallbackImageUrl }, fallbackImageUrl)
        }

        // 先立即保存解析结果（不阻塞传分主链路），再异步并行下载缺失的曲绘
        val baseItems = itemsWithCoverUrls.map { it.first }
        val saved = LxnsRecentScoreHelper.saveIfBetterOrNewer(app, baseItems)
        if (saved === baseItems) {
            CrawlerCaller.writeLog("已记录最近游玩的 ${baseItems.size} 首单局成绩至桌面小组件")
            prefetchCoversAsync(app, netHttpClient, itemsWithCoverUrls)
        }
    }

    private fun prefetchCoversAsync(
        app: MaimaiDataApplication,
        netHttpClient: OkHttpClient,
        itemsWithCoverUrls: List<Triple<RecentScoreItem, String, String>>
    ) {
        val missingAny = itemsWithCoverUrls.any { it.first.localCoverPath.isBlank() }
        if (!missingAny) return

        val shortTimeoutClient = netHttpClient.newBuilder()
            .connectTimeout(COVER_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(COVER_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(COVER_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()

        CoroutineScope(Dispatchers.IO).launch {
            val updatedItems = itemsWithCoverUrls.map { (item, primaryUrl, fallbackUrl) ->
                async {
                    if (item.localCoverPath.isNotBlank()) {
                        item
                    } else {
                        val path = cacheCoverLocally(app, shortTimeoutClient, primaryUrl, fallbackUrl, item.songId, item.title)
                        if (path != null) item.copy(localCoverPath = path) else item
                    }
                }
            }.awaitAll()

            // 仅当最新缓存仍是本次写入的同一批数据时回填本地曲绘路径
            val current = RecentScoreStore.getRecentScores(app)
            if (current.firstOrNull()?.playedAtMillis == updatedItems.firstOrNull()?.playedAtMillis &&
                current.firstOrNull()?.source == RecentScoreItem.SOURCE_WAHLAP
            ) {
                RecentScoreStore.saveRecentScores(app, updatedItems)
                ScoreWidgetProvider.refreshAll(app)
            }
        }
    }

    private fun matchSong(
        candidates: List<SongWithChartsEntity>,
        rec: ParsedPlayRecord
    ): SongWithChartsEntity? {
        if (candidates.isEmpty()) return null
        if (rec.levelIndex == LxnsHtmlUploader.UTAGE_DIFFICULTY) {
            return candidates.firstOrNull { it.songData.genre == Constants.GENRE_UTAGE }
                ?: candidates.first()
        }
        val nonUtage = candidates.filter { it.songData.genre != Constants.GENRE_UTAGE }
        return nonUtage.firstOrNull { it.songData.type.equals(rec.chartType, ignoreCase = true) }
            ?: nonUtage.firstOrNull()
            ?: candidates.first()
    }

    private fun levelIndexToDifficultyType(levelIndex: Int): DifficultyType = when (levelIndex) {
        0 -> DifficultyType.BASIC
        1 -> DifficultyType.ADVANCED
        2 -> DifficultyType.EXPERT
        3 -> DifficultyType.MASTER
        4 -> DifficultyType.REMASTER
        LxnsHtmlUploader.UTAGE_DIFFICULTY -> DifficultyType.UTAGE
        else -> DifficultyType.UNKNOWN
    }

    private fun existingCoverFileIfPresent(app: MaimaiDataApplication, songId: Int, title: String): File? {
        val key = if (songId > 0) "song_$songId" else "title_${title.hashCode().toUInt()}"
        val file = File(RecentScoreStore.getCoverDir(app), "$key.png")
        return file.takeIf { it.exists() && it.length() > 0L }
    }

    private fun cacheCoverLocally(
        app: MaimaiDataApplication,
        httpClient: OkHttpClient,
        primaryUrl: String,
        fallbackUrl: String,
        songId: Int,
        title: String
    ): String? {
        val key = if (songId > 0) "song_$songId" else "title_${title.hashCode().toUInt()}"
        val targetFile = File(RecentScoreStore.getCoverDir(app), "$key.png")
        if (targetFile.exists() && targetFile.length() > 0L) {
            return targetFile.absolutePath
        }

        val urls = listOf(primaryUrl, fallbackUrl).filter { it.isNotBlank() }.distinct()
        for (url in urls) {
            val saved = runCatching {
                val request = Request.Builder()
                    .url(url)
                    .header("Referer", RECORD_URL)
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    val contentType = response.header("Content-Type").orEmpty()
                    val bytes = response.body?.bytes()
                    if (!response.isSuccessful || bytes == null || bytes.isEmpty() ||
                        contentType.startsWith("text/html", ignoreCase = true)
                    ) {
                        return@use false
                    }
                    RecentScoreStore.writeCoverBytesAtomically(targetFile, bytes)
                }
            }.getOrDefault(false)
            if (saved) return targetFile.absolutePath
        }
        return null
    }

    private fun unescapeHtml(raw: String): String {
        var result = raw
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace("&middot;", "·")
            .replace("&ndash;", "–")
            .replace("&mdash;", "—")
        result = NUMERIC_ENTITY_REGEX.replace(result) { match ->
            val token = match.groupValues[1]
            val code = if (token.startsWith("x", ignoreCase = true)) {
                token.drop(1).toIntOrNull(16)
            } else {
                token.toIntOrNull()
            }
            if (code != null && Character.isValidCodePoint(code)) {
                String(Character.toChars(code))
            } else {
                match.value
            }
        }
        return result
    }
}

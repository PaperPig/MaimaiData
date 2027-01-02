package com.paperpig.maimaidata.shared.songdetail

import kotlin.math.roundToInt
import kotlin.math.sqrt

object SongDetailCalculator {
    private val DX_STAR_THRESHOLDS = listOf(85, 90, 93, 95, 97)
    private const val NOTE_CATEGORY_COUNT = 6
    private const val HEADER_GENRE_BLEND_RATIO = 0.13f

    fun tabTitles(chartCount: Int): List<String> = when (chartCount) {
        0 -> emptyList()
        1 -> listOf("宴会場")
        2 -> listOf("1p", "2p")
        4 -> listOf("MAS", "EXP", "ADV", "BAS")
        else -> listOf("Re:MAS", "MAS", "EXP", "ADV", "BAS").take(chartCount.coerceAtLeast(0))
    }

    fun chartIndexForPage(chartCount: Int, pageIndex: Int): Int {
        if (chartCount <= 0) return 0
        return (chartCount - 1 - pageIndex).coerceIn(0, chartCount - 1)
    }

    fun pageIndexForChart(chartCount: Int, chartIndex: Int): Int {
        return if (chartIndex in 0 until chartCount) chartCount - 1 - chartIndex else 0
    }

    fun resolveGenreAccentArgb(genre: String): Long = when (genre) {
        "流行&动漫" -> 0xFFFF9C24
        "niconico & VOCALOID" -> 0xFF12B4FF
        "东方Project" -> 0xFFCA6FEB
        "其他游戏" -> 0xFF6AE03F
        "舞萌" -> 0xFFFF4646
        "宴会場" -> 0xFFDC39B8
        else -> 0xFF319DF8
    }

    fun resolveHeaderBackgroundArgb(genre: String): Long {
        val accent = resolveGenreAccentArgb(genre)
        val inverse = 1f - HEADER_GENRE_BLEND_RATIO
        val r = (255f * inverse + ((accent ushr 16) and 0xFFL).toFloat() * HEADER_GENRE_BLEND_RATIO)
            .roundToInt().coerceIn(0, 255)
        val g = (255f * inverse + ((accent ushr 8) and 0xFFL).toFloat() * HEADER_GENRE_BLEND_RATIO)
            .roundToInt().coerceIn(0, 255)
        val b = (255f * inverse + (accent and 0xFFL).toFloat() * HEADER_GENRE_BLEND_RATIO)
            .roundToInt().coerceIn(0, 255)
        return (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
    }

    fun resolveJpVersionLogoKey(versionCode: String): String? = when {
        versionCode.startsWith("100") -> "maimai"
        versionCode.startsWith("110") -> "maimai_plus"
        versionCode.startsWith("120") -> "maimai_green"
        versionCode.startsWith("130") -> "maimai_green_plus"
        versionCode.startsWith("140") -> "maimai_orange"
        versionCode.startsWith("150") -> "maimai_orange_plus"
        versionCode.startsWith("160") -> "maimai_pink"
        versionCode.startsWith("170") -> "maimai_pink_plus"
        versionCode.startsWith("180") -> "maimai_murasaki"
        versionCode.startsWith("185") -> "maimai_murasaki_plus"
        versionCode.startsWith("190") -> "maimai_milk"
        versionCode.startsWith("195") -> "maimai_milk_plus"
        versionCode.startsWith("199") -> "maimai_finale"
        versionCode.startsWith("200") -> "maimaidx"
        versionCode.startsWith("205") -> "maimaidx_plus"
        versionCode.startsWith("210") -> "maimaidx_splash"
        versionCode.startsWith("215") -> "maimaidx_splash_plus"
        versionCode.startsWith("220") -> "maimaidx_universe"
        versionCode.startsWith("225") -> "maimaidx_universe_plus"
        versionCode.startsWith("230") -> "maimaidx_festival"
        versionCode.startsWith("235") -> "maimaidx_festival_plus"
        versionCode.startsWith("240") -> "maimaidx_buddies"
        versionCode.startsWith("245") -> "maimaidx_buddies_plus"
        versionCode.startsWith("250") -> "maimaidx_prism"
        versionCode.startsWith("255") -> "maimaidx_prism_plus"
        versionCode.startsWith("260") -> "maimaidx_circle"
        versionCode.startsWith("265") -> "maimaidx_circle_plus"
        versionCode.startsWith("270") -> "maimaidx_magical"
        else -> null
    }

    fun resolveCnVersionLogoKey(cnVersion: String): String? = when (cnVersion) {
        "舞萌DX" -> "maimaidx_cn"
        "舞萌DX 2021" -> "maimaidx_2021"
        "舞萌DX 2022" -> "maimaidx_2022"
        "舞萌DX 2023" -> "maimaidx_2023"
        "舞萌DX 2024" -> "maimaidx_2024"
        "舞萌DX 2025" -> "maimaidx_2025"
        "舞萌DX 2026" -> "maimaidx_2026"
        "舞萌DX 2027" -> "maimaidx_2027"
        else -> null
    }

    fun calculateDxScore(
        isBuddy: Boolean,
        chartNotesTotal: Int,
        allChartNotesTotals: List<Int>,
        dxScore: Int
    ): DxScoreDisplay {
        val noteCount = if (isBuddy) {
            allChartNotesTotals.takeIf { it.size == 2 && it.all { n -> n > 0 } }?.sum() ?: 0
        } else {
            chartNotesTotal
        }
        val maxDxScore = noteCount * 3
        val stars = if (dxScore in 1..maxDxScore) {
            val percentage = dxScore * 100L / maxDxScore
            DX_STAR_THRESHOLDS.count { percentage >= it }
        } else {
            0
        }
        return DxScoreDisplay(
            scoreText = dxScore.takeIf { it > 0 }?.toString(),
            maxScoreText = maxDxScore.takeIf { it > 0 }?.toString(),
            stars = stars
        )
    }

    fun formatDsChange(ds: Double, oldDs: Double?): DsDisplay {
        if (oldDs == null) {
            return DsDisplay(
                direction = DsChangeDirection.NONE,
                currentText = ds.toString(),
                oldText = null
            )
        }
        val formattedOld = "(${formatFixedHalfUp(oldDs, 1)})"
        return when {
            oldDs < ds -> DsDisplay(
                direction = DsChangeDirection.UP,
                currentText = "${formatFixedHalfUp(ds, 1)}↑",
                oldText = formattedOld
            )
            oldDs > ds -> DsDisplay(
                direction = DsChangeDirection.DOWN,
                currentText = "${formatFixedHalfUp(ds, 1)}↓",
                oldText = formattedOld
            )
            else -> DsDisplay(
                direction = DsChangeDirection.UNCHANGED,
                currentText = ds.toString(),
                oldText = formattedOld
            )
        }
    }

    fun formatFitDiff(fitDiff: Double?): String? = fitDiff?.let { formatFixedHalfUp(it, 2) }

    fun formatAchievement(achievements: Double): String = "${formatFixedHalfUp(achievements, 4)}%"

    fun formatFriendAchievement(achievementScaled: Int): String {
        val negative = achievementScaled < 0
        val absValue = if (negative) -achievementScaled.toLong() else achievementScaled.toLong()
        val integerPart = absValue / 10_000L
        val fractionalPart = (absValue % 10_000L).toString().padStart(4, '0')
        val sign = if (negative) "-" else ""
        return "$sign$integerPart.$fractionalPart%"
    }

    fun formatRankContentDescription(rate: String): String =
        rate.uppercase().replace('P', '+')

    fun formatFcContentDescription(fc: String): String? = when (fc) {
        "fcp" -> "FC+"
        "app" -> "AP+"
        else -> fc.uppercase().ifBlank { null }
    }

    fun formatFsContentDescription(fs: String): String? =
        fs.uppercase().replace('P', '+').ifBlank { null }

    fun calculateFinaleTheoreticalAchievement(
        notesTap: Int,
        notesHold: Int,
        notesSlide: Int,
        notesBreak: Int
    ): String? {
        val base = notesTap * 500L + notesHold * 1000L + notesSlide * 1500L + notesBreak * 2500L
        if (base <= 0L) return null
        val max = notesTap * 500L + notesHold * 1000L + notesSlide * 1500L + notesBreak * 2600L
        // Truncates toward zero to match BigDecimal.setScale(2, RoundingMode.DOWN).
        val scaledHundredths = (max * 10_000L) / base
        val integerPart = scaledHundredths / 100L
        val fractionalPart = (scaledHundredths % 100L).toString().padStart(2, '0')
        return "$integerPart.$fractionalPart%"
    }

    fun resolveScopeBarData(
        noteValues: List<Int>,
        scope: NoteRankScope,
        canToggleLevelScope: Boolean,
        allRank: ChartNoteRankData?,
        sameLevelRank: ChartNoteRankData?,
        defaultMaxValues: List<Int>
    ): ScopeBarData {
        val stats = if (scope == NoteRankScope.SAME_LEVEL && canToggleLevelScope) {
            sameLevelRank
        } else {
            allRank
        }
        val ranks = List(NOTE_CATEGORY_COUNT) { i ->
            (stats?.ranks?.getOrNull(i) ?: 0).coerceAtLeast(0)
        }
        val effectiveMax = stats?.maxValues?.takeIf { values -> values.any { it > 0 } }
            ?: if (scope == NoteRankScope.ALL) defaultMaxValues else emptyList()
        val maxValues = List(NOTE_CATEGORY_COUNT) { i ->
            (effectiveMax.getOrNull(i) ?: 0).coerceAtLeast(0)
        }
        val ratios = List(NOTE_CATEGORY_COUNT) { i ->
            val v = (noteValues.getOrNull(i) ?: 0).coerceAtLeast(0)
            val m = maxValues[i]
            if (v > 0 && m > 0) (v.toFloat() / m).coerceIn(0f, 1f) else 0f
        }
        return ScopeBarData(
            ranks = ranks,
            maxValues = maxValues,
            ratios = ratios
        )
    }

    fun computeShareScale(
        width: Int,
        height: Int,
        maxEdge: Int = 8192,
        maxPixels: Int = 8_000_000
    ): Float {
        if (width <= 0 || height <= 0 || maxEdge <= 0 || maxPixels <= 0) return 0f
        return minOf(
            1f,
            maxEdge.toFloat() / maxOf(width, height),
            sqrt(maxPixels / (width.toDouble() * height)).toFloat()
        )
    }

    internal fun formatFixedHalfUp(value: Double, decimals: Int): String {
        require(decimals >= 0) { "decimals must be non-negative" }
        if (!value.isFinite()) return value.toString()

        val raw = value.toString()
        val negative = raw.startsWith('-')
        val unsigned = if (negative || raw.startsWith('+')) raw.substring(1) else raw

        val expIndex = unsigned.indexOfFirst { it == 'E' || it == 'e' }
        val mantissa = if (expIndex >= 0) unsigned.substring(0, expIndex) else unsigned
        val exponent = if (expIndex >= 0) unsigned.substring(expIndex + 1).toInt() else 0

        val dotIndex = mantissa.indexOf('.')
        val rawDigits = if (dotIndex >= 0) {
            mantissa.substring(0, dotIndex) + mantissa.substring(dotIndex + 1)
        } else {
            mantissa
        }
        val fracLength = if (dotIndex >= 0) mantissa.length - dotIndex - 1 else 0
        // Position of decimal point counting from the start of rawDigits.
        val decimalPos = rawDigits.length - fracLength + exponent

        // Index in rawDigits of the last digit we keep.
        val keepCount = decimalPos + decimals
        val resultDigits = if (keepCount <= 0) {
            StringBuilder("0")
        } else {
            val sb = StringBuilder()
            for (i in 0 until keepCount) {
                sb.append(if (i < rawDigits.length) rawDigits[i] else '0')
            }
            sb
        }

        val nextDigit = when {
            keepCount < 0 -> '0'
            keepCount < rawDigits.length -> rawDigits[keepCount]
            else -> '0'
        }
        if (nextDigit >= '5') {
            var carry = 1
            for (i in resultDigits.length - 1 downTo 0) {
                if (carry == 0) break
                val sum = (resultDigits[i] - '0') + carry
                if (sum >= 10) {
                    resultDigits[i] = '0'
                    carry = 1
                } else {
                    resultDigits[i] = ('0' + sum)
                    carry = 0
                }
            }
            if (carry > 0) {
                resultDigits.insert(0, '1')
            }
        }

        val padded = resultDigits.toString().padStart(decimals + 1, '0')
        val intPartRaw = padded.substring(0, padded.length - decimals)
        val intPart = intPartRaw.trimStart('0').ifEmpty { "0" }
        val fracPart = if (decimals > 0) padded.substring(padded.length - decimals) else ""

        val isZero = intPart == "0" && fracPart.all { it == '0' }
        val sign = if (negative && !isZero) "-" else ""
        return if (decimals > 0) "$sign$intPart.$fracPart" else "$sign$intPart"
    }
}

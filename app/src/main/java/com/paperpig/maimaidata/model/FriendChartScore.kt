package com.paperpig.maimaidata.model

import kotlin.math.roundToInt

/** Provider response before matching against MaimaiData's actual local catalogue. */
data class FriendRawScore(val songId: Int, val type: String, val levelIndex: Int, val achievements: Double)

/** Existing local song ID plus difficulty; SD and DX are different local song IDs. */
data class FriendChartKey(val songId: Int, val levelIndex: Int) {
    companion object {
        fun fromCatalog(songId: Int, difficulty: DifficultyType): FriendChartKey? =
            difficultyIndex(difficulty)?.let { FriendChartKey(songId, it) }

        private fun difficultyIndex(difficulty: DifficultyType): Int? = when (difficulty) {
            DifficultyType.BASIC -> 0
            DifficultyType.ADVANCED -> 1
            DifficultyType.EXPERT -> 2
            DifficultyType.MASTER -> 3
            DifficultyType.REMASTER -> 4
            DifficultyType.UTAGE, DifficultyType.UTAGE_PLAYER2 -> 0 // buddy uses the same total score
            else -> null
        }
    }
}

/** Projection of the local catalogue, not a second song database. */
data class FriendCatalogChart(val songId: Int, val chartType: String, val difficultyType: DifficultyType)

/** Only the three score fields; friend_id is supplied by the local store. achievement = percent × 10,000. */
data class FriendChartScore(val key: FriendChartKey, val achievement: Int)

data class FriendScoreSnapshot(
    val source: FriendSource,
    val displayName: String,
    val identifier: String,
    val rating: Int,
    val syncedAt: Long,
    val rawRecords: List<FriendRawScore>
)

data class FriendRanking(val friend: FriendAccount, val achievement: Int, val rank: Int)

/** Match only existing local chart IDs and types/difficulties; no title guesses or fabricated IDs. */
class FriendCatalogMatcher(catalog: List<FriendCatalogChart>) {
    private val ordinary = catalog.filter {
        it.difficultyType !in setOf(DifficultyType.UTAGE, DifficultyType.UTAGE_PLAYER2, DifficultyType.UNKNOWN)
    }
    private val exact = ordinary.groupBy { Triple(it.chartType, it.songId, FriendChartKey.fromCatalog(it.songId, it.difficultyType)?.levelIndex) }
    private val byBase = ordinary.groupBy { Triple(it.chartType, baseId(it.songId), FriendChartKey.fromCatalog(it.songId, it.difficultyType)?.levelIndex) }
    private val utageIds = catalog.filter { it.difficultyType == DifficultyType.UTAGE }.map { it.songId }.toSet()

    fun map(records: List<FriendRawScore>): List<FriendChartScore> {
        val scores = mutableMapOf<FriendChartKey, FriendChartScore>()
        records.forEach { raw ->
            val key = match(raw) ?: return@forEach
            val achievement = (raw.achievements * 10000).roundToInt()
            val score = FriendChartScore(key, achievement)
            if (achievement > (scores[key]?.achievement ?: -1)) scores[key] = score
        }
        return scores.values.toList()
    }

    private fun match(raw: FriendRawScore): FriendChartKey? {
        val type = raw.type.trim().lowercase()
        if (type == "utage" || raw.songId >= 100000) {
            return if (raw.songId in utageIds) FriendChartKey(raw.songId, 0) else null
        }
        val localType = when (type) {
            "sd", "standard" -> "SD"
            "dx" -> "DX"
            else -> return null
        }
        if (raw.levelIndex !in 0..4) return null
        val direct = exact[Triple(localType, raw.songId, raw.levelIndex)].orEmpty()
        if (direct.size == 1) return FriendChartKey(direct.single().songId, raw.levelIndex)
        if (direct.size > 1) return null
        val candidates = byBase[Triple(localType, baseId(raw.songId), raw.levelIndex)].orEmpty()
        val candidate = candidates.singleOrNull() ?: return null
        return FriendChartKey(candidate.songId, raw.levelIndex)
    }

    private fun baseId(id: Int): Int = if (id in 10000 until 20000) id - 10000 else id
}

fun rankFriendScores(scores: List<Pair<FriendAccount, Int>>): List<FriendRanking> {
    var prior: Int? = null
    var rank = 0
    return scores.sortedWith(compareByDescending<Pair<FriendAccount, Int>> { it.second }
        .thenBy { it.first.effectiveDisplayName }.thenBy { it.first.id })
        .mapIndexed { index, (friend, achievement) ->
            if (achievement != prior) rank = index + 1
            prior = achievement
            FriendRanking(friend, achievement, rank)
        }
}

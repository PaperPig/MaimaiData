package com.paperpig.maimaidata.shared.friend

import com.paperpig.maimaidata.shared.songdetail.SongDetailCalculator
import com.paperpig.maimaidata.shared.songdetail.SongDetailFriendRanking
import kotlinx.coroutines.CancellationException
import kotlin.math.roundToInt

enum class SharedFriendDifficulty {
    BASIC,
    ADVANCED,
    EXPERT,
    MASTER,
    REMASTER,
    UTAGE,
    UTAGE_PLAYER2,
    UNKNOWN;

    fun toLevelIndex(): Int? = when (this) {
        BASIC -> 0
        ADVANCED -> 1
        EXPERT -> 2
        MASTER -> 3
        REMASTER -> 4
        UTAGE, UTAGE_PLAYER2 -> 0
        UNKNOWN -> null
    }
}

data class SharedFriendChartKey(
    val songId: Int,
    val levelIndex: Int
) {
    companion object {
        fun fromCatalog(songId: Int, difficulty: SharedFriendDifficulty): SharedFriendChartKey? =
            difficulty.toLevelIndex()?.let { SharedFriendChartKey(songId, it) }
    }
}

data class SharedFriendCatalogChart(
    val songId: Int,
    val chartType: String,
    val difficulty: SharedFriendDifficulty
)

data class SharedFriendRawScore(
    val songId: Int,
    val type: String,
    val levelIndex: Int,
    val achievements: Double
)

data class SharedFriendChartScore(
    val key: SharedFriendChartKey,
    val achievement: Int
)

data class SharedCachedFriendScore(
    val friendId: String,
    val achievement: Int
)

data class SharedFriendRankingEntry(
    val friend: SharedFriendAccount,
    val achievement: Int,
    val rank: Int
)

class SharedFriendCatalogMatcher(catalog: List<SharedFriendCatalogChart>) {
    private val ordinary = catalog.filter {
        it.difficulty !in setOf(
            SharedFriendDifficulty.UTAGE,
            SharedFriendDifficulty.UTAGE_PLAYER2,
            SharedFriendDifficulty.UNKNOWN
        )
    }
    private val exact = ordinary.groupBy {
        Triple(
            it.chartType,
            it.songId,
            SharedFriendChartKey.fromCatalog(it.songId, it.difficulty)?.levelIndex
        )
    }
    private val byBase = ordinary.groupBy {
        Triple(
            it.chartType,
            baseId(it.songId),
            SharedFriendChartKey.fromCatalog(it.songId, it.difficulty)?.levelIndex
        )
    }
    private val utageIds = catalog
        .filter { it.difficulty == SharedFriendDifficulty.UTAGE }
        .map { it.songId }
        .toSet()

    fun map(records: List<SharedFriendRawScore>): List<SharedFriendChartScore> {
        val scores = mutableMapOf<SharedFriendChartKey, SharedFriendChartScore>()
        records.forEach { raw ->
            val key = match(raw) ?: return@forEach
            val achievement = (raw.achievements * 10000).roundToInt()
            val score = SharedFriendChartScore(key, achievement)
            if (achievement > (scores[key]?.achievement ?: -1)) {
                scores[key] = score
            }
        }
        return scores.values.toList()
    }

    private fun match(raw: SharedFriendRawScore): SharedFriendChartKey? {
        val type = raw.type.trim().lowercase()
        if (type == "utage" || raw.songId >= 100000) {
            return if (raw.songId in utageIds) SharedFriendChartKey(raw.songId, 0) else null
        }
        val localType = when (type) {
            "sd", "standard" -> "SD"
            "dx" -> "DX"
            else -> return null
        }
        if (raw.levelIndex !in 0..4) return null
        val direct = exact[Triple(localType, raw.songId, raw.levelIndex)].orEmpty()
        if (direct.size == 1) return SharedFriendChartKey(direct.single().songId, raw.levelIndex)
        if (direct.size > 1) return null
        val candidates = byBase[Triple(localType, baseId(raw.songId), raw.levelIndex)].orEmpty()
        val candidate = candidates.singleOrNull() ?: return null
        return SharedFriendChartKey(candidate.songId, raw.levelIndex)
    }

    private fun baseId(id: Int): Int = if (id in 10000 until 20000) id - 10000 else id
}

object FriendRankingRules {
    fun isEligibleForRanking(friend: SharedFriendAccount): Boolean =
        friend.viewToken.isNotBlank() &&
            !friend.scoreAccessRevoked &&
            friend.scoreSyncedAtEpochMs > 0L

    fun rankFriendScores(scores: List<Pair<SharedFriendAccount, Int>>): List<SharedFriendRankingEntry> {
        var prior: Int? = null
        var rank = 0
        return scores
            .sortedWith(
                compareByDescending<Pair<SharedFriendAccount, Int>> { it.second }
                    .thenBy { it.first.effectiveDisplayName }
                    .thenBy { it.first.id }
            )
            .mapIndexed { index, (friend, achievement) ->
                if (achievement != prior) {
                    rank = index + 1
                }
                prior = achievement
                SharedFriendRankingEntry(friend, achievement, rank)
            }
    }

    fun buildChartRankings(
        friends: List<SharedFriendAccount>,
        cachedScores: List<SharedCachedFriendScore>
    ): List<SharedFriendRankingEntry> {
        val eligibleFriendsById = friends
            .filter(::isEligibleForRanking)
            .associateBy { it.id }
        val pairedScores = cachedScores.mapNotNull { cached ->
            val friend = eligibleFriendsById[cached.friendId] ?: return@mapNotNull null
            friend to cached.achievement
        }
        return rankFriendScores(pairedScores)
    }

    fun toSongDetailRankings(entries: List<SharedFriendRankingEntry>): List<SongDetailFriendRanking> =
        entries.map { entry ->
            SongDetailFriendRanking(
                rank = entry.rank,
                displayName = entry.friend.effectiveDisplayName,
                formattedAchievement = SongDetailCalculator.formatFriendAchievement(entry.achievement)
            )
        }
}

fun interface FriendChartRankingSource {
    suspend fun loadChartRankings(key: SharedFriendChartKey): List<SharedFriendRankingEntry>
}

class SongDetailFriendRankingLoader(
    private val source: FriendChartRankingSource
) {
    suspend fun loadByChartIndex(
        songId: Int,
        chartDifficulties: List<SharedFriendDifficulty>
    ): Map<Int, List<SongDetailFriendRanking>> {
        val cachedByKey = mutableMapOf<SharedFriendChartKey, List<SongDetailFriendRanking>>()
        val result = mutableMapOf<Int, List<SongDetailFriendRanking>>()

        for (index in chartDifficulties.indices) {
            val key = SharedFriendChartKey.fromCatalog(songId, chartDifficulties[index])
                ?: continue
            val rankings = cachedByKey.getOrPut(key) {
                val entries = try {
                    source.loadChartRankings(key)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    emptyList()
                }
                FriendRankingRules.toSongDetailRankings(entries)
            }
            if (rankings.isNotEmpty()) {
                result[index] = rankings
            }
        }
        return result
    }
}

package com.paperpig.maimaidata.model

import com.paperpig.maimaidata.shared.friend.FriendRankingRules
import com.paperpig.maimaidata.shared.friend.SharedFriendCatalogChart
import com.paperpig.maimaidata.shared.friend.SharedFriendCatalogMatcher
import com.paperpig.maimaidata.shared.friend.SharedFriendChartKey
import com.paperpig.maimaidata.shared.friend.SharedFriendDifficulty
import com.paperpig.maimaidata.shared.friend.SharedFriendRawScore
import com.paperpig.maimaidata.ui.maimaidxprober.toSharedModel

/** Provider response before matching against MaimaiData's actual local catalogue. */
data class FriendRawScore(val songId: Int, val type: String, val levelIndex: Int, val achievements: Double)

/** Existing local song ID plus difficulty; SD and DX are different local song IDs. */
data class FriendChartKey(val songId: Int, val levelIndex: Int) {
    companion object {
        fun fromCatalog(songId: Int, difficulty: DifficultyType): FriendChartKey? =
            SharedFriendChartKey.fromCatalog(songId, difficulty.toSharedFriendDifficulty())
                ?.let { FriendChartKey(it.songId, it.levelIndex) }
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
    private val delegate = SharedFriendCatalogMatcher(
        catalog.map { chart ->
            SharedFriendCatalogChart(
                songId = chart.songId,
                chartType = chart.chartType,
                difficulty = chart.difficultyType.toSharedFriendDifficulty()
            )
        }
    )

    fun map(records: List<FriendRawScore>): List<FriendChartScore> {
        val sharedScores = delegate.map(
            records.map { raw ->
                SharedFriendRawScore(
                    songId = raw.songId,
                    type = raw.type,
                    levelIndex = raw.levelIndex,
                    achievements = raw.achievements
                )
            }
        )
        return sharedScores.map { score ->
            FriendChartScore(
                key = FriendChartKey(score.key.songId, score.key.levelIndex),
                achievement = score.achievement
            )
        }
    }
}

fun rankFriendScores(scores: List<Pair<FriendAccount, Int>>): List<FriendRanking> {
    val friendById = scores.associate { (friend, _) -> friend.id to friend }
    return FriendRankingRules
        .rankFriendScores(scores.map { (friend, achievement) -> friend.toSharedModel() to achievement })
        .mapNotNull { entry ->
            val friend = friendById[entry.friend.id] ?: return@mapNotNull null
            FriendRanking(friend = friend, achievement = entry.achievement, rank = entry.rank)
        }
}

internal fun DifficultyType.toSharedFriendDifficulty(): SharedFriendDifficulty = when (this) {
    DifficultyType.BASIC -> SharedFriendDifficulty.BASIC
    DifficultyType.ADVANCED -> SharedFriendDifficulty.ADVANCED
    DifficultyType.EXPERT -> SharedFriendDifficulty.EXPERT
    DifficultyType.MASTER -> SharedFriendDifficulty.MASTER
    DifficultyType.REMASTER -> SharedFriendDifficulty.REMASTER
    DifficultyType.UTAGE -> SharedFriendDifficulty.UTAGE
    DifficultyType.UTAGE_PLAYER2 -> SharedFriendDifficulty.UTAGE_PLAYER2
    DifficultyType.UNKNOWN -> SharedFriendDifficulty.UNKNOWN
}

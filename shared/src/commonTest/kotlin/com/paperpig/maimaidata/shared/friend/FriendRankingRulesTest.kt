package com.paperpig.maimaidata.shared.friend

import com.paperpig.maimaidata.shared.songdetail.SongDetailFriendRanking
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class FriendRankingRulesTest {

    private fun friend(
        id: String,
        displayName: String = id,
        source: SharedFriendSource = SharedFriendSource.LXNS,
        viewToken: String = "token-$id",
        scoreSyncedAtEpochMs: Long = 100L,
        scoreAccessRevoked: Boolean = false
    ) = SharedFriendAccount(
        id = id,
        source = source,
        displayName = displayName,
        identifier = id,
        viewToken = viewToken,
        scoreSyncedAtEpochMs = scoreSyncedAtEpochMs,
        scoreAccessRevoked = scoreAccessRevoked
    )

    @Test
    fun chartKeyFromCatalog_mapsDifficultiesAndUtage() {
        val sd = SharedFriendChartKey.fromCatalog(411, SharedFriendDifficulty.MASTER)
        val dx = SharedFriendChartKey.fromCatalog(10411, SharedFriendDifficulty.MASTER)
        assertEquals(SharedFriendChartKey(411, 3), sd)
        assertEquals(SharedFriendChartKey(10411, 3), dx)
        assertNotEquals(sd, dx)
        assertEquals(
            SharedFriendChartKey(100001, 0),
            SharedFriendChartKey.fromCatalog(100001, SharedFriendDifficulty.UTAGE)
        )
        assertEquals(
            SharedFriendChartKey(100001, 0),
            SharedFriendChartKey.fromCatalog(100001, SharedFriendDifficulty.UTAGE_PLAYER2)
        )
        assertNull(SharedFriendChartKey.fromCatalog(411, SharedFriendDifficulty.UNKNOWN))
    }

    @Test
    fun matcher_strictlyIsolatesChartTypesHandlesBaseIdAndAmbiguity() {
        val matcher = SharedFriendCatalogMatcher(
            listOf(
                SharedFriendCatalogChart(411, "SD", SharedFriendDifficulty.MASTER),
                SharedFriendCatalogChart(10411, "DX", SharedFriendDifficulty.MASTER),
                SharedFriendCatalogChart(10411, "DX", SharedFriendDifficulty.REMASTER),
                SharedFriendCatalogChart(500, "DX", SharedFriendDifficulty.EXPERT),
                SharedFriendCatalogChart(10500, "DX", SharedFriendDifficulty.EXPERT),
                SharedFriendCatalogChart(100001, "DX", SharedFriendDifficulty.UTAGE),
                SharedFriendCatalogChart(100001, "DX", SharedFriendDifficulty.UTAGE_PLAYER2)
            )
        )

        val mapped = matcher.map(
            listOf(
                SharedFriendRawScore(411, "standard", 3, 99.1),
                SharedFriendRawScore(411, "SD", 3, 99.5), // duplicate takes higher
                SharedFriendRawScore(411, "dx", 3, 100.0), // baseId -> 10411
                SharedFriendRawScore(10411, "DX", 3, 100.5), // duplicate takes higher
                SharedFriendRawScore(411, "DX", 4, 98.2),
                SharedFriendRawScore(411, "SD", 4, 100.5), // missing local SD Re:MASTER
                SharedFriendRawScore(20500, "DX", 2, 99.0), // ambiguous baseId
                SharedFriendRawScore(99999, "DX", 3, 100.5), // unknown ID
                SharedFriendRawScore(100001, "utage", 5, 98.1),
                SharedFriendRawScore(100002, "utage", 0, 99.0) // missing utage ID
            )
        ).associate { it.key to it.achievement }

        assertEquals(
            mapOf(
                SharedFriendChartKey(411, 3) to 995000,
                SharedFriendChartKey(10411, 3) to 1005000,
                SharedFriendChartKey(10411, 4) to 982000,
                SharedFriendChartKey(100001, 0) to 981000
            ),
            mapped
        )
    }

    @Test
    fun rankingRules_filterEligibleSortTiesAndTieBreakDeterministically() {
        val a = friend("id-a", displayName = "Alice")
        val b = friend("id-b", displayName = "Bob")
        val c = friend("id-c", displayName = "Charlie")
        val d = friend("id-d", displayName = "Alice")
        val revoked = friend("id-revoked", scoreAccessRevoked = true)
        val unsynced = friend("id-unsynced", scoreSyncedAtEpochMs = 0L)
        val noToken = friend("id-notoken", viewToken = "  ")

        assertTrue(FriendRankingRules.isEligibleForRanking(a))
        assertFalse(FriendRankingRules.isEligibleForRanking(revoked))
        assertFalse(FriendRankingRules.isEligibleForRanking(unsynced))
        assertFalse(FriendRankingRules.isEligibleForRanking(noToken))

        val rankings = FriendRankingRules.buildChartRankings(
            friends = listOf(c, d, a, b, revoked, unsynced, noToken),
            cachedScores = listOf(
                SharedCachedFriendScore("id-c", 995000),
                SharedCachedFriendScore("id-d", 1005000),
                SharedCachedFriendScore("id-a", 1005000),
                SharedCachedFriendScore("id-b", 995000),
                SharedCachedFriendScore("id-revoked", 1010000),
                SharedCachedFriendScore("id-unsynced", 1010000),
                SharedCachedFriendScore("id-notoken", 1010000)
            )
        )

        assertEquals(listOf("id-a", "id-d", "id-b", "id-c"), rankings.map { it.friend.id })
        assertEquals(listOf(1, 1, 3, 3), rankings.map { it.rank })
    }

    @Test
    fun loader_deduplicatesUtageKeysIsolatesErrorsAndFormatsAchievement() = runTest {
        val queries = mutableListOf<SharedFriendChartKey>()
        val loader = SongDetailFriendRankingLoader { key ->
            queries.add(key)
            when (key.levelIndex) {
                0 -> listOf(
                    SharedFriendRankingEntry(friend("a", "Alice"), 1005000, 1)
                )
                1 -> throw IllegalStateException("cache corrupted")
                else -> emptyList()
            }
        }

        val loaded = loader.loadByChartIndex(
            songId = 100001,
            chartDifficulties = listOf(
                SharedFriendDifficulty.UTAGE,
                SharedFriendDifficulty.UTAGE_PLAYER2,
                SharedFriendDifficulty.ADVANCED,
                SharedFriendDifficulty.EXPERT,
                SharedFriendDifficulty.UNKNOWN
            )
        )

        assertEquals(
            listOf(
                SharedFriendChartKey(100001, 0),
                SharedFriendChartKey(100001, 1),
                SharedFriendChartKey(100001, 2)
            ),
            queries
        )
        assertEquals(
            mapOf(
                0 to listOf(SongDetailFriendRanking(1, "Alice", "100.5000%")),
                1 to listOf(SongDetailFriendRanking(1, "Alice", "100.5000%"))
            ),
            loaded
        )
    }

    @Test
    fun loader_rethrowsCancellationException() = runTest {
        val loader = SongDetailFriendRankingLoader {
            throw CancellationException("cancelled")
        }
        assertFailsWith<CancellationException> {
            loader.loadByChartIndex(411, listOf(SharedFriendDifficulty.MASTER))
        }
    }
}

package com.paperpig.maimaidata.utils

import com.paperpig.maimaidata.model.DifficultyType
import com.paperpig.maimaidata.model.FriendAccount
import com.paperpig.maimaidata.model.FriendCatalogChart
import com.paperpig.maimaidata.model.FriendCatalogMatcher
import com.paperpig.maimaidata.model.FriendRawScore
import com.paperpig.maimaidata.model.FriendChartKey
import com.paperpig.maimaidata.model.FriendChartScore
import com.paperpig.maimaidata.model.FriendScoreSnapshot
import com.paperpig.maimaidata.model.FriendSource
import com.paperpig.maimaidata.network.friend.FriendRelayClient
import com.paperpig.maimaidata.network.friend.FriendRelayException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class FriendScoreTest {
    private class MemoryBackend : FriendStorageBackend {
        var friends = "[]"
        var owners = "[]"
        override fun readFriendsJson() = friends
        override fun writeFriendsJson(json: String) { friends = json }
        override fun readOwnerGrantsJson() = owners
        override fun writeOwnerGrantsJson(json: String) { owners = json }
    }

    private class MemoryScores : FriendScoreStorage {
        val rows = mutableMapOf<String, List<FriendChartScore>>()
        override fun replace(friendId: String, scores: List<FriendChartScore>) {
            rows[friendId] = scores
        }
        override fun remove(friendId: String) { rows.remove(friendId) }
        override fun query(key: FriendChartKey): List<CachedFriendChartScore> = rows.flatMap { (id, entry) ->
            entry.filter { it.key == key }.map { CachedFriendChartScore(id, it.achievement) }
        }
    }

    private val backend = MemoryBackend()
    private val scoreStorage = MemoryScores()
    private val cipher = object : TokenCipher {
        override fun encrypt(plainText: String) = "fake:$plainText"
        override fun decrypt(cipherText: String) = cipherText.removePrefix("fake:")
    }
    private val friendStore = FriendStore(backend, cipher, scoreStorage)

    private val sd = FriendChartKey(411, 3)
    private val dx = FriendChartKey(10411, 3)
    private val rem = FriendChartKey(10411, 4)

    private fun friend(id: String, source: FriendSource = FriendSource.LXNS, token: String = "token-$id") =
        FriendAccount(id, source, id, id, viewToken = token)
    private fun score(key: FriendChartKey, achievement: Double) =
        FriendChartScore(key, kotlin.math.round(achievement * 10000).toInt())
    private fun save(friend: FriendAccount, time: Long, vararg scores: FriendChartScore) =
        friendStore.saveScoreSnapshot(friend, FriendScoreSnapshot(friend.source, friend.displayName, friend.identifier, 15000, time, emptyList()), scores.toList())

    @Test fun keyKeepsChartTypeDifficultyAndUtageIdentity() {
        assertEquals(sd, FriendChartKey.fromCatalog(411, DifficultyType.MASTER))
        assertEquals(dx, FriendChartKey.fromCatalog(10411, DifficultyType.MASTER))
        assertEquals(rem, FriendChartKey.fromCatalog(10411, DifficultyType.REMASTER))
        assertEquals(FriendChartKey(100001, 0),
            FriendChartKey.fromCatalog(100001, DifficultyType.UTAGE_PLAYER2))
        assertNotEquals(sd, dx)
    }

    @Test fun mapsBothProviderIdsOnlyToExistingLocalCharts() {
        val matcher = FriendCatalogMatcher(listOf(
            FriendCatalogChart(411, "SD", DifficultyType.MASTER),
            FriendCatalogChart(10411, "DX", DifficultyType.MASTER),
            FriendCatalogChart(10411, "DX", DifficultyType.REMASTER),
            FriendCatalogChart(100001, "DX", DifficultyType.UTAGE),
            FriendCatalogChart(100001, "DX", DifficultyType.UTAGE_PLAYER2)
        ))
        val mapped = matcher.map(listOf(
            FriendRawScore(411, "standard", 3, 99.1),
            FriendRawScore(411, "dx", 3, 100.0),
            FriendRawScore(10411, "DX", 3, 100.5),
            FriendRawScore(411, "DX", 4, 98.2),
            FriendRawScore(411, "SD", 4, 100.5), // no local SD ReMASTER
            FriendRawScore(12345, "DX", 3, 100.5), // unknown song ID
            FriendRawScore(100001, "utage", 5, 98.1)
        )).associate { it.key to it.achievement }
        assertEquals(mapOf(sd to 991000, dx to 1005000, rem to 982000, FriendChartKey(100001, 0) to 981000), mapped)

        // The old SD row is not a fallback for a DX score when the DX chart is absent.
        val stale = FriendCatalogMatcher(listOf(FriendCatalogChart(411, "SD", DifficultyType.MASTER)))
        assertTrue(stale.map(listOf(FriendRawScore(411, "dx", 3, 100.5))).isEmpty())
    }

    @Test fun ranksDescendingAndTieRanksAndDoesNotMixChartTypes() {
        val a = friendStore.upsert(friend("A"))
        val b = friendStore.upsert(friend("B", FriendSource.DIVING_FISH))
        val c = friendStore.upsert(friend("C"))
        save(a, 1, score(dx, 100.5), score(sd, 101.0))
        save(b, 1, score(dx, 99.5), score(rem, 100.5))
        save(c, 1, score(dx, 100.5))
        assertEquals(listOf("A", "C", "B"), friendStore.getChartRankings(dx).map { it.friend.id })
        assertEquals(listOf(1, 1, 3), friendStore.getChartRankings(dx).map { it.rank })
        assertEquals(listOf("A"), friendStore.getChartRankings(sd).map { it.friend.id })
        assertEquals(listOf("B"), friendStore.getChartRankings(rem).map { it.friend.id })
    }

    // 刷新较早添加的好友时，好友列表仍按原来的添加时间排列。
    @Test fun friendOrderStaysTheSameAfterRefreshingOlderFriend() {
        val older = friendStore.upsert(friend("older").copy(addedAtEpochMs = 100L))
        val newer = friendStore.upsert(friend("newer").copy(addedAtEpochMs = 200L))
        save(newer, 250L, score(dx, 99.0))
        val expectedOrder = listOf(newer.id, older.id)
        assertEquals(expectedOrder, friendStore.getAll().map { it.id })

        save(older, 300L, score(dx, 100.5))

        assertEquals(300L, friendStore.findById(older.id)!!.lastSyncedAtEpochMs)
        assertEquals(expectedOrder, friendStore.getAll().map { it.id })
    }

    @Test fun completeRefreshReplacesSnapshotAndRejectsOlderResponse() {
        val a = friendStore.upsert(friend("A"))
        save(a, 10, score(dx, 100.0), score(sd, 98.0))
        save(a, 11, score(dx, 100.5))
        save(a, 9, score(sd, 99.0))
        assertEquals(1, friendStore.findById(a.id)!!.recordCount)
        assertEquals(1005000, friendStore.getChartRankings(dx).single().achievement)
        assertTrue(friendStore.getChartRankings(sd).isEmpty())
        // A real successful empty response is different from an incomplete/failed response.
        save(a, 12)
        assertEquals(12L, friendStore.findById(a.id)!!.scoreSyncedAtEpochMs)
        assertTrue(friendStore.getChartRankings(dx).isEmpty())
    }

    // 验证曲库尚未收录任何一条新成绩时，原榜单和同步时间仍可用。
    @Test fun unmatchedSnapshotKeepsLastSuccessfulScores() {
        val a = friendStore.upsert(friend("A"))
        save(a, 10, score(dx, 100.5))
        val snapshot = FriendScoreSnapshot(a.source, a.displayName, a.identifier, 15000, 11,
            listOf(FriendRawScore(9999, "DX", 3, 99.0)))

        assertThrows(IllegalArgumentException::class.java) {
            friendStore.saveScoreSnapshot(a, snapshot, emptyList())
        }
        assertEquals(10L, friendStore.findById(a.id)!!.scoreSyncedAtEpochMs)
        assertEquals(1005000, friendStore.getChartRankings(dx).single().achievement)
    }

    @Test fun revokeRemoveAndNewGrantPreventStaleCallbackResurrection() {
        val a = friendStore.upsert(friend("A"))
        save(a, 1, score(dx, 100.0))
        friendStore.clearRevokedScores(a)
        assertTrue(friendStore.findById(a.id)!!.scoreAccessRevoked)
        assertTrue(friendStore.getChartRankings(dx).isEmpty())
        assertNull(save(a, 2, score(dx, 101.0)))
        val renewed = friendStore.upsert(friend("A", token = "new-token"))
        assertNull(save(a, 20, score(dx, 101.0)))
        save(renewed, 2, score(dx, 99.0))
        friendStore.remove(renewed.id)
        assertNull(save(renewed, 3, score(dx, 100.0)))
        assertTrue(friendStore.getChartRankings(dx).isEmpty())
        assertTrue(scoreStorage.rows.isEmpty())
    }

    // 验证完整成绩接口限流时，上层能读取等待时间并沿用原来的失败处理。
    @Test fun rateLimitedScoreRequestExposesRetryTime() {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(429).message("Too Many Requests").header("Retry-After", "23")
                .body("""{"error":"records_refresh_cooldown"}""".toResponseBody("application/json".toMediaType()))
                .build()
        }.build()
        val error = assertThrows(FriendRelayException::class.java) {
            FriendRelayClient(http).fetchFriendRecords("https://example.invalid", "fake")
        }
        assertEquals(429, error.statusCode)
        assertEquals("records_refresh_cooldown", error.errorCode)
        assertEquals(23, error.retryAfterSeconds)
    }

    @Test fun malformedNetworkResponseDoesNotBecomeAnEmptySnapshot() {
        var body = """{"provider":"lxns","identifier":"A","synced_at":1,"record_count":1,"records":[{"song_id":411,"type":"DX","level_index":3,"achievements":100.5}]}"""
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            assertEquals("/api/friends/records", chain.request().url.encodedPath)
            assertEquals("Bearer fake", chain.request().header("Authorization"))
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(body.toResponseBody("application/json".toMediaType())).build()
        }.build()
        val client = FriendRelayClient(http)
        val result = client.fetchFriendRecords("https://example.invalid", "fake")
        assertEquals(FriendRawScore(411, "DX", 3, 100.5), result.rawRecords.single())
        body = """{"provider":"lxns","identifier":"A","synced_at":2,"record_count":0}"""
        assertThrows(IOException::class.java) { client.fetchFriendRecords("https://example.invalid", "fake") }
        body = """{"provider":"lxns","identifier":"A","synced_at":2,"record_count":1,"records":[{"song_id":411,"type":"DX","level_index":3}]}"""
        assertThrows(IOException::class.java) { client.fetchFriendRecords("https://example.invalid", "fake") }
    }
}

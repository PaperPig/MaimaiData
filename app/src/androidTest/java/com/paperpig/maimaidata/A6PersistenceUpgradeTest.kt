package com.paperpig.maimaidata

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.db.entity.AliasEntity
import com.paperpig.maimaidata.db.entity.ChartEntity
import com.paperpig.maimaidata.db.entity.ChartStatsEntity
import com.paperpig.maimaidata.db.entity.PlayerProfileEntity
import com.paperpig.maimaidata.db.entity.RecordEntity
import com.paperpig.maimaidata.db.entity.SongDataEntity
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.model.DifficultyType
import com.paperpig.maimaidata.model.FriendAccount
import com.paperpig.maimaidata.model.FriendSource
import com.paperpig.maimaidata.model.OwnerShareGrant
import com.paperpig.maimaidata.utils.CreateBest50
import com.paperpig.maimaidata.utils.FriendStore
import com.paperpig.maimaidata.utils.SpUtil
import com.paperpig.maimaidata.widgets.ProberUploadTarget
import com.paperpig.maimaidata.widgets.Settings
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class A6PersistenceUpgradeTest {

    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var testDb: AppDataBase

    @Before
    fun setUp() {
        check(context.packageName == "com.paperpig.maimaidata.debug")
        testDb = Room.inMemoryDatabaseBuilder(context, AppDataBase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        testDb.close()
        // Ensure debug userInfo and temporary prefs stay clean for DivingFishAccountTest
        context.getSharedPreferences("userInfo", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("songInfo", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("searchHistory", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("version", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)
            .edit().clear().commit()
        val friendStore = FriendStore.getInstance()
        friendStore.getAll().forEach { friendStore.remove(it.id) }
        FriendSource.entries.forEach { source ->
            friendStore.getOwnerGrant(source)?.let { grant ->
                friendStore.removeOwnerGrant(source, grant.ownerToken)
            }
        }
    }

    @Test
    fun roomV4AllSixTables_insertQueryAndTransactionRollbackPreserveExistingData() {
        val song = SongDataEntity(
            id = 1001,
            title = "Test Song",
            titleKana = "テスト",
            artist = "Test Artist",
            imageUrl = "1001.png",
            genre = "舞萌",
            catCode = "舞萌",
            bpm = 180,
            from = "舞萌DX 2025",
            type = "DX",
            version = "25000",
            isNew = true,
            kanji = null,
            comment = null,
            buddy = null,
            reading = "テストソング",
            isLatestUpdate = true
        )
        val chart = ChartEntity(
            songId = 1001,
            difficultyType = DifficultyType.MASTER,
            type = "DX",
            ds = 13.8,
            oldDs = 13.5,
            level = "13+",
            charter = "Tester",
            notesTap = 400,
            notesHold = 50,
            notesSlide = 60,
            notesTouch = 40,
            notesBreak = 50,
            notesTotal = 600
        )
        val alias = AliasEntity(songId = 1001, alias = "TS")
        val record = RecordEntity(
            achievements = 100.5,
            ds = 13.8,
            dxScore = 1750,
            fc = "ap",
            fs = "fsd",
            level = "13+",
            levelIndex = 3,
            levelLabel = "Master",
            ra = 310,
            rate = "sssp",
            songId = 1001,
            title = "Test Song",
            type = "DX"
        )
        val stats = ChartStatsEntity(
            songId = 1001,
            cnt = 1000.0,
            diff = "13+",
            levelIndex = 3,
            fitDiff = 13.9,
            avg = 99.2,
            avgDx = 1600.0,
            stdDev = 1.2,
            dist = listOf(1, 2, 3),
            fcDist = listOf(4, 5, 6)
        )
        val profile = PlayerProfileEntity(
            name = "TestPlayer",
            rating = 15200,
            friendCode = 123456L,
            courseRank = 5,
            classRank = 3,
            star = 12,
            trophyName = "Test Trophy",
            trophyColor = "Gold",
            iconUrl = null,
            updatedAt = 1000L
        )

        testDb.songWithChartDao().replaceAllSongsAndCharts(
            listOf(song),
            listOf(chart),
            listOf(alias)
        )
        testDb.recordDao().insertAllRecord(listOf(record))
        testDb.chartStatsDao().insertAllChartStats(listOf(stats))
        testDb.playerProfileDao().upsertProfile(profile)

        // Verify all 6 tables readable
        val db = testDb.openHelper.readableDatabase
        val tableCounts = listOf("song_data", "chart", "alias", "record", "chart_stats", "player_profile")
            .associateWith { table ->
                db.query("SELECT COUNT(*) FROM $table").use { cursor ->
                    cursor.moveToFirst()
                    cursor.getInt(0)
                }
            }
        tableCounts.forEach { (table, count) ->
            assertEquals("Expected 1 row in $table", 1, count)
        }
        assertEquals("TestPlayer", testDb.playerProfileDao().getProfileOnce()?.name)
        db.query("SELECT title, reading, is_latest_update FROM song_data WHERE id = 1001").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Test Song", cursor.getString(0))
            assertEquals("テストソング", cursor.getString(1))
            assertEquals(1, cursor.getInt(2))
        }
        val catalog = testDb.songWithChartDao().getFriendChartCatalog()
        assertEquals(1, catalog.size)
        assertEquals(1001, catalog.single().songId)

        // Simulate failed replacement transaction (duplicate PK inside songs list)
        val duplicateFailure = runCatching {
            testDb.songWithChartDao().replaceAllSongsAndCharts(
                listOf(song, song),
                listOf(chart),
                listOf(alias)
            )
        }
        assertTrue("Expected transaction failure on duplicate PK", duplicateFailure.isFailure)
        // Original song must remain intact after rollback
        db.query("SELECT COUNT(*), title FROM song_data").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
            assertEquals("Test Song", cursor.getString(1))
        }
    }

    @Test
    fun preferencesAndEncryptedFriendStore_roundTripSafely() {
        SpUtil.setFavorite("1001", true)
        SpUtil.saveSearchHistory("测试关键词")
        SpUtil.setDataVersion("v-test-42")
        SpUtil.putLoginInfo("fake-df-user", "fake-df-pass", "fake-df-cookie")
        SpUtil.saveLxnsAccount("fake-lxns-token", 999999L, "FakeLxns", 14500)
        Settings.setNickname("BenchUser")
        Settings.setEnableAliasSearch(false)
        Settings.setProberUploadTarget(ProberUploadTarget.BOTH)
        Settings.setUpdateDifficulty(setOf(2, 3, 4))

        assertTrue(SpUtil.isFavorite("1001"))
        assertEquals(listOf("测试关键词"), SpUtil.getSearchHistory())
        assertEquals("v-test-42", SpUtil.getDataVersion())
        assertEquals("fake-df-user", SpUtil.getUserName())
        assertEquals("FakeLxns", SpUtil.getLxnsPlayerName())
        assertEquals("BenchUser", Settings.getNickname())
        assertEquals(false, Settings.getEnableAliasSearch())
        assertEquals(ProberUploadTarget.BOTH, Settings.getProberUploadTarget())
        assertEquals(setOf(2, 3, 4), Settings.getUpdateDifficulty())

        val friendStore = FriendStore.getInstance()
        val savedFriend = friendStore.upsert(
            FriendAccount(
                id = "a6-test-friend",
                source = FriendSource.LXNS,
                displayName = "FakeFriend",
                identifier = "112233",
                rating = 15000,
                recordCount = 10,
                viewToken = "fake-view-token",
                addedAtEpochMs = 1000L
            )
        )
        val loadedFriend = friendStore.findById(savedFriend.id)
        assertNotNull(loadedFriend)
        assertEquals("fake-view-token", loadedFriend?.viewToken)

        friendStore.saveOwnerGrant(
            OwnerShareGrant(
                source = FriendSource.DIVING_FISH,
                ownerToken = "fake-owner-token",
                displayName = "FakeOwner",
                identifier = "fake-owner-id"
            )
        )
        assertEquals("fake-owner-token", friendStore.getOwnerGrant(FriendSource.DIVING_FISH)?.ownerToken)
    }

    @Test
    fun benchmarkBest50Export_renders50SyntheticCardsAndLogsDuration() = runBlocking {
        val songs = (1..50).map { idx ->
            val id = if (idx <= 35) idx else 10000 + idx
            val isNew = idx > 35
            val song = SongDataEntity(
                id = id,
                title = "Bench Song $idx",
                titleKana = "bench $idx",
                artist = "Bench Artist",
                imageUrl = "",
                genre = "舞萌",
                catCode = "舞萌",
                bpm = 150 + idx,
                from = if (isNew) "舞萌DX 2025" else "maimai",
                type = if (isNew) "DX" else "SD",
                version = if (isNew) "25000" else "10000",
                isNew = isNew,
                kanji = null,
                comment = null,
                buddy = null
            )
            val chart = ChartEntity(
                songId = id,
                difficultyType = DifficultyType.MASTER,
                type = song.type,
                ds = 13.0 + (idx % 10) * 0.1,
                oldDs = null,
                level = "13",
                charter = "Bench",
                notesTap = 300,
                notesHold = 50,
                notesSlide = 50,
                notesTouch = 50,
                notesBreak = 50,
                notesTotal = 500
            )
            SongWithChartsEntity(song, listOf(chart))
        }
        val records = songs.mapIndexed { idx, swc ->
            RecordEntity(
                achievements = 100.5 - (idx % 5) * 0.1,
                ds = swc.charts.first().ds,
                dxScore = 1400,
                fc = if (idx % 2 == 0) "ap" else "fc",
                fs = "fsd",
                level = "13",
                levelIndex = 3,
                levelLabel = "Master",
                ra = 300 - idx,
                rate = "sssp",
                songId = swc.songData.id,
                title = swc.songData.title,
                type = swc.songData.type
            )
        }
        val old35 = records.take(35)
        val new15 = records.drop(35)

        val startMs = SystemClock.elapsedRealtime()
        var renderedCount = 0
        val bitmap = CreateBest50.createBest50Bitmap(
            context = context,
            dataList = songs,
            old = old35,
            new = new15,
            preferredNickname = "A6Benchmark"
        ) { renderedCount = it }
        val elapsedMs = SystemClock.elapsedRealtime() - startMs

        assertEquals(50, renderedCount)
        assertTrue(bitmap.width > 0 && bitmap.height > 0)
        Log.i("A6Benchmark", "Best50 export (50 synthetic cards): ${elapsedMs}ms (${bitmap.width}x${bitmap.height})")
        bitmap.recycle()
    }
}

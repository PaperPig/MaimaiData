package com.paperpig.maimaidata.utils

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.paperpig.maimaidata.model.FriendChartKey
import com.paperpig.maimaidata.model.FriendChartScore
import java.io.File

data class CachedFriendChartScore(val friendId: String, val achievement: Int)

interface FriendScoreStorage {
    fun replace(friendId: String, scores: List<FriendChartScore>)
    fun remove(friendId: String)
    fun query(key: FriendChartKey): List<CachedFriendChartScore>
}

/** Four fields in a separate private cache; neither personal records nor catalogue updates can erase it. */
class SqliteFriendScoreStorage(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    File(context.noBackupFilesDir, "maimai_friend_scores.db").absolutePath,
    null,
    1
), FriendScoreStorage {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE friend_scores (
                friend_id TEXT NOT NULL,
                song_id INTEGER NOT NULL,
                level_index INTEGER NOT NULL,
                achievement INTEGER NOT NULL,
                PRIMARY KEY(friend_id, song_id, level_index)
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX friend_scores_chart ON friend_scores(song_id, level_index, achievement DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    override fun replace(friendId: String, scores: List<FriendChartScore>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("friend_scores", "friend_id = ?", arrayOf(friendId))
            for (score in scores) {
                val values = ContentValues().apply {
                    put("friend_id", friendId)
                    put("song_id", score.key.songId)
                    put("level_index", score.key.levelIndex)
                    put("achievement", score.achievement)
                }
                db.insertOrThrow("friend_scores", null, values)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    override fun remove(friendId: String) {
        writableDatabase.delete("friend_scores", "friend_id = ?", arrayOf(friendId))
    }

    override fun query(key: FriendChartKey): List<CachedFriendChartScore> =
        readableDatabase.query(
            "friend_scores",
            arrayOf("friend_id", "achievement"),
            "song_id = ? AND level_index = ?",
            arrayOf(key.songId.toString(), key.levelIndex.toString()),
            null, null, "achievement DESC"
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(CachedFriendChartScore(cursor.getString(0), cursor.getInt(1)))
                }
            }
        }
}

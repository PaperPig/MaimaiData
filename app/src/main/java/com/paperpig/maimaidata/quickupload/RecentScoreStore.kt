package com.paperpig.maimaidata.quickupload

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File

data class RecentScoreItem(
    val title: String,
    val songId: Int = 0,
    val levelIndex: Int = 3,
    val chartType: String = "DX",
    val ds: Double = 0.0,
    val level: String = "",
    val achievements: Double = 0.0,
    val dxStar: Int = 0,
    val fc: String = "",
    val fs: String = "",
    val imageUrl: String = "",
    val localCoverPath: String = "",
    val playDate: String = "",
    val playedAtMillis: Long = 0L,
    val source: String = SOURCE_WAHLAP
) {
    companion object {
        const val SOURCE_WAHLAP = "wahlap_record"
        const val SOURCE_LXNS_HISTORY = "lxns_history"
        const val SOURCE_LXNS = "lxns_api"

        fun isSinglePlaySource(source: String?): Boolean {
            return source == SOURCE_WAHLAP || source == SOURCE_LXNS_HISTORY
        }
    }
}

object RecentScoreStore {
    private const val PREF_NAME = "quick_upload_recent_scores"
    private const val KEY_SCORES_JSON = "recent_scores_json"
    private const val KEY_UPDATED_AT = "recent_scores_updated_at"
    private const val MAX_STORED_SCORES = 5
    private const val MAX_CACHED_COVERS = 12
    private const val MAX_COVER_BYTES = 2 * 1024 * 1024
    private const val COVER_DIR_NAME = "widget_covers"

    private val gson = Gson()
    private val lock = Any()

    fun saveRecentScores(context: Context, scores: List<RecentScoreItem>) {
        synchronized(lock) {
            val trimmed = scores.take(MAX_STORED_SCORES)
            val json = gson.toJson(trimmed)
            context.applicationContext
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SCORES_JSON, json)
                .putLong(KEY_UPDATED_AT, System.currentTimeMillis())
                .apply()
            pruneCoverCache(
                context,
                trimmed.mapNotNull { it.localCoverPath.takeIf(String::isNotBlank) }.toSet()
            )
        }
    }

    fun getRecentScores(context: Context): List<RecentScoreItem> {
        synchronized(lock) {
            val json = context.applicationContext
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .getString(KEY_SCORES_JSON, null)
                .orEmpty()
            if (json.isBlank()) return emptyList()
            return runCatching {
                val type = object : TypeToken<List<RecentScoreItem>>() {}.type
                gson.fromJson<List<RecentScoreItem>>(json, type).orEmpty()
            }.getOrDefault(emptyList())
        }
    }

    fun getUpdatedAt(context: Context): Long {
        return context.applicationContext
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_UPDATED_AT, 0L)
    }

    /**
     * 解绑落雪账号时清理来自落雪的近期成绩，避免桌面小组件继续展示旧账号数据。
     */
    fun clearLxnsScores(context: Context) {
        synchronized(lock) {
            val current = getRecentScores(context)
            val remaining = current.filter { it.source == RecentScoreItem.SOURCE_WAHLAP }
            if (remaining.size == current.size) return
            val editor = context.applicationContext
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
            if (remaining.isEmpty()) {
                editor.remove(KEY_SCORES_JSON).remove(KEY_UPDATED_AT).apply()
            } else {
                editor.putString(KEY_SCORES_JSON, gson.toJson(remaining))
                    .putLong(KEY_UPDATED_AT, System.currentTimeMillis())
                    .apply()
            }
        }
    }

    fun getCoverDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, COVER_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun writeCoverBytesAtomically(targetFile: File, bytes: ByteArray): Boolean {
        if (bytes.isEmpty() || bytes.size > MAX_COVER_BYTES) return false
        return runCatching {
            val tmpFile = File(targetFile.parentFile, "${targetFile.name}.${Thread.currentThread().id}.tmp")
            tmpFile.writeBytes(bytes)
            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }
            targetFile.exists() && targetFile.length() > 0L
        }.getOrDefault(false)
    }

    private fun pruneCoverCache(context: Context, keepPaths: Set<String>) {
        runCatching {
            val dir = getCoverDir(context)
            val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
            if (files.size <= MAX_CACHED_COVERS) return
            files.drop(MAX_CACHED_COVERS).forEach { file ->
                if (file.absolutePath !in keepPaths) {
                    file.delete()
                }
            }
        }
    }
}

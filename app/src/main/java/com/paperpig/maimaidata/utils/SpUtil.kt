package com.paperpig.maimaidata.utils

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.paperpig.maimaidata.shared.account.DivingFishAccountRules
import com.paperpig.maimaidata.shared.account.DivingFishCredentials
import com.paperpig.maimaidata.shared.account.RemoveDivingFishAccountResult
import com.paperpig.maimaidata.shared.songlist.SongSearchRules

object SpUtil {
    private lateinit var application: Application

    private val userInfoPrefs: SharedPreferences by lazy {
        getSharedPreferences(PREF_USER_INFO)
    }

    private val versionPrefs: SharedPreferences by lazy {
        getSharedPreferences(PREF_VERSION)
    }

    private val songInfoPrefs: SharedPreferences by lazy {
        getSharedPreferences(PREF_SONG_INFO)
    }

    private val searchHistoryPrefs: SharedPreferences by lazy {
        getSharedPreferences(PREF_SEARCH_HISTORY)
    }

    // 常量定义
    private const val PREF_USER_INFO = "userInfo"
    private const val PREF_VERSION = "version"
    private const val PREF_SONG_INFO = "songInfo"
    private const val PREF_SEARCH_HISTORY = "searchHistory"

    private const val KEY_USERNAME = "username"
    private const val KEY_PASSWORD = "password"
    private const val KEY_COOKIE = "cookie"
    private const val KEY_ACCOUNT_HISTORY = "account_history"
    private const val KEY_LAST_QUERY_LEVEL = "last_query_level"
    private const val KEY_LAST_QUERY_VERSION = "last_query_version"
    private const val KEY_DIVING_FISH_NICKNAME = "diving_fish_nickname"
    private const val KEY_LXNS_USER_TOKEN = "lxns_user_token"
    private const val KEY_LXNS_FRIEND_CODE = "lxns_friend_code"
    private const val KEY_LXNS_PLAYER_NAME = "lxns_player_name"
    private const val KEY_LXNS_RATING = "lxns_rating"

    private const val KEY_VERSION = "db_version"
    private const val KEY_LAST_UPDATE_TIME = "chart_stats_db_last_update_time"
    private const val KEY_IGNORED_APP_VERSIONS = "ignored_app_versions"

    private const val KEY_SEARCH_HISTORY = "search_history"
    private const val KEY_SONG_LIST_COMPACT_MODE = "song_list_compact_mode"
    private const val KEY_PRIORITIZE_NEW_SONGS = "prioritize_new_songs"

    fun init(appContext: Application) {
        application = appContext
    }

    private fun checkInitialization() {
        if (!::application.isInitialized) {
            throw IllegalStateException("SpUtil is not initialized, please call init() method first")
        }
    }

    private fun getSharedPreferences(name: String): SharedPreferences {
        checkInitialization()
        return application.getSharedPreferences(name, Context.MODE_PRIVATE)
    }

    // ================= USER INFO =================

    fun getUserName(): String = userInfoPrefs.getString(KEY_USERNAME, "") ?: ""

    fun getPassword(): String = userInfoPrefs.getString(KEY_PASSWORD, "") ?: ""

    fun getCookie(): String = userInfoPrefs.getString(KEY_COOKIE, "") ?: ""

    private fun SharedPreferences.Editor.removeDivingFishSession() {
        remove(KEY_USERNAME)
        remove(KEY_PASSWORD)
        remove(KEY_COOKIE)
        remove(KEY_DIVING_FISH_NICKNAME)
    }

    fun putLoginInfo(username: String, password: String, cookie: String) {
        userInfoPrefs.edit {
            putString(KEY_USERNAME, username)
            putString(KEY_PASSWORD, password)
            putString(KEY_COOKIE, cookie)
        }
        saveAccountToHistory(username, password)
    }

    fun saveAccountToHistory(username: String, password: String) {
        val updated = DivingFishAccountRules.addAccountToHistory(
            history = getAccountHistory().map { DivingFishCredentials(it.first, it.second) },
            username = username,
            password = password
        )
        val serialized = updated.map { Pair(it.username, it.password) }
        userInfoPrefs.edit { putString(KEY_ACCOUNT_HISTORY, Gson().toJson(serialized)) }
    }

    fun getAccountHistory(): List<Pair<String, String>> {
        val json = userInfoPrefs.getString(KEY_ACCOUNT_HISTORY, "[]") ?: "[]"
        val type = object : TypeToken<List<Pair<String, String>>>() {}.type
        return Gson().fromJson<List<Pair<String, String>>>(json, type).orEmpty()
    }

    /** Include the current account even if an older app deleted its saved history. */
    fun getManagedDivingFishUsernames(): List<String> {
        return DivingFishAccountRules.buildManagedAccounts(
            currentUsername = getUserName(),
            savedAccounts = getAccountHistory().map { DivingFishCredentials(it.first, it.second) }
        ).map { it.username }
    }

    /** Removes the local account and reports whether it was deleted and/or signed out. */
    fun removeDivingFishAccount(username: String): RemoveDivingFishAccountResult {
        val (updatedHistory, result) = DivingFishAccountRules.removeAccount(
            currentUsername = getUserName(),
            history = getAccountHistory().map { DivingFishCredentials(it.first, it.second) },
            targetUsername = username
        )
        if (!result.removed) return result

        val serialized = updatedHistory.map { Pair(it.username, it.password) }
        userInfoPrefs.edit {
            putString(KEY_ACCOUNT_HISTORY, Gson().toJson(serialized))
            if (result.signedOut) removeDivingFishSession()
        }
        return result
    }

    /** Removes the local account and returns whether its current session was cleared. */
    fun removeAccount(username: String): Boolean =
        removeDivingFishAccount(username).signedOut

    fun saveLastQueryLevel(level: Float) {
        userInfoPrefs.edit { putFloat(KEY_LAST_QUERY_LEVEL, level) }
    }

    fun getLastQueryLevel(): Float = userInfoPrefs.getFloat(KEY_LAST_QUERY_LEVEL, 18f)

    fun saveLastQueryVersion(version: Int) {
        userInfoPrefs.edit { putInt(KEY_LAST_QUERY_VERSION, version) }
    }

    fun getLastQueryVersion(): Int = userInfoPrefs.getInt(KEY_LAST_QUERY_VERSION, 0)

    fun saveDivingFishNickname(nickname: String) {
        userInfoPrefs.edit { putString(KEY_DIVING_FISH_NICKNAME, nickname) }
    }


    fun getDivingFishNickname(): String = userInfoPrefs.getString(KEY_DIVING_FISH_NICKNAME, "") ?: ""

    // ================= LXNS PROBER INFO =================

    fun getLxnsUserToken(): String = userInfoPrefs.getString(KEY_LXNS_USER_TOKEN, "")?.trim() ?: ""

    fun getLxnsFriendCode(): Long = userInfoPrefs.getLong(KEY_LXNS_FRIEND_CODE, 0L)

    fun getLxnsPlayerName(): String = userInfoPrefs.getString(KEY_LXNS_PLAYER_NAME, "") ?: ""

    fun getLxnsRating(): Int = userInfoPrefs.getInt(KEY_LXNS_RATING, 0)

    fun hasLxnsBound(): Boolean = getLxnsUserToken().isNotBlank()

    fun saveLxnsAccount(userToken: String, friendCode: Long, playerName: String, rating: Int) {
        userInfoPrefs.edit {
            putString(KEY_LXNS_USER_TOKEN, userToken.trim())
            putLong(KEY_LXNS_FRIEND_CODE, friendCode)
            putString(KEY_LXNS_PLAYER_NAME, playerName)
            putInt(KEY_LXNS_RATING, rating)
        }
    }

    fun clearLxnsAccount() {
        userInfoPrefs.edit {
            remove(KEY_LXNS_USER_TOKEN)
            remove(KEY_LXNS_FRIEND_CODE)
            remove(KEY_LXNS_PLAYER_NAME)
            remove(KEY_LXNS_RATING)
        }
    }

    // ================= SONG INFO =================

    fun isFavorite(id: String): Boolean = songInfoPrefs.getBoolean(id, false)

    fun setFavorite(id: String, isFav: Boolean) {
        songInfoPrefs.edit { putBoolean(id, isFav) }
    }

    fun getFavIds(): List<String> {
        return songInfoPrefs.all
            .filter { it.value == true }
            .keys.toList()
    }

    fun isSongListCompact(): Boolean = songInfoPrefs.getBoolean(KEY_SONG_LIST_COMPACT_MODE, false)

    fun setSongListCompact(compact: Boolean) {
        songInfoPrefs.edit { putBoolean(KEY_SONG_LIST_COMPACT_MODE, compact) }
    }

    fun isPrioritizeNewSongs(): Boolean = songInfoPrefs.getBoolean(KEY_PRIORITIZE_NEW_SONGS, false)

    fun setPrioritizeNewSongs(prioritize: Boolean) {
        songInfoPrefs.edit { putBoolean(KEY_PRIORITIZE_NEW_SONGS, prioritize) }
    }

    // ================= VERSION INFO =================

    fun getDataVersion(): String = versionPrefs.getString(KEY_VERSION, "0") ?: "0"

    fun setDataVersion(version: String) {
        versionPrefs.edit { putString(KEY_VERSION, version) }
    }

    /** 只检查指定的新版本是否曾被用户选择忽略。 */
    fun isAppVersionIgnored(version: String): Boolean =
        version in versionPrefs.getStringSet(KEY_IGNORED_APP_VERSIONS, emptySet()).orEmpty()

    /** 记录被忽略的版本，供后续自动检查时跳过提醒。 */
    fun ignoreAppVersion(version: String) {
        val ignored = versionPrefs.getStringSet(KEY_IGNORED_APP_VERSIONS, emptySet()).orEmpty()
        versionPrefs.edit { putStringSet(KEY_IGNORED_APP_VERSIONS, ignored + version) }
    }

    fun saveLastUpdateChartStats(time: Long) {
        versionPrefs.edit { putLong(KEY_LAST_UPDATE_TIME, time) }
    }

    fun getLastUpdateChartStats(): Long = versionPrefs.getLong(KEY_LAST_UPDATE_TIME, 0)

    // ================= SEARCH HISTORY =================

    fun saveSearchHistory(query: String) {
        if (query.isEmpty()) return
        val history = SongSearchRules.addSearchHistory(getSearchHistory(), query)
        searchHistoryPrefs.edit { putString(KEY_SEARCH_HISTORY, Gson().toJson(history)) }
    }

    fun getSearchHistory(): List<String> {
        val json = searchHistoryPrefs.getString(KEY_SEARCH_HISTORY, "[]") ?: "[]"
        val type = object : TypeToken<List<String>>() {}.type
        return Gson().fromJson(json, type)
    }

    fun clearSearchHistory() {
        searchHistoryPrefs.edit { clear() }
    }
}

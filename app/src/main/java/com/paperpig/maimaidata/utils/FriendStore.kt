package com.paperpig.maimaidata.utils

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import com.paperpig.maimaidata.model.FriendAccount
import com.paperpig.maimaidata.model.FriendChartKey
import com.paperpig.maimaidata.model.FriendChartScore
import com.paperpig.maimaidata.model.FriendRanking
import com.paperpig.maimaidata.model.FriendScoreSnapshot
import com.paperpig.maimaidata.model.rankFriendScores
import com.paperpig.maimaidata.model.FriendSource
import com.paperpig.maimaidata.model.OwnerShareGrant

interface FriendStorageBackend {
    fun readFriendsJson(): String
    fun writeFriendsJson(json: String)
    fun readOwnerGrantsJson(): String
    fun writeOwnerGrantsJson(json: String)
    fun readOAuthNoticeDismissed(): Boolean = false
    fun writeOAuthNoticeDismissed(dismissed: Boolean) = Unit
}

enum class OwnerReauthorizationResult {
    SAVED,
    ACCOUNT_MISMATCH,
    ACCOUNT_UNVERIFIED,
    ORIGINAL_GRANT_CHANGED
}

private class SharedPrefsFriendStorageBackend(
    private val prefs: SharedPreferences
) : FriendStorageBackend {
    override fun readFriendsJson(): String = prefs.getString(KEY_FRIENDS_JSON, "[]") ?: "[]"

    override fun writeFriendsJson(json: String) {
        prefs.edit { putString(KEY_FRIENDS_JSON, json) }
    }

    override fun readOwnerGrantsJson(): String = prefs.getString(KEY_OWNER_GRANTS_JSON, "[]") ?: "[]"

    override fun writeOwnerGrantsJson(json: String) {
        prefs.edit { putString(KEY_OWNER_GRANTS_JSON, json) }
    }

    override fun readOAuthNoticeDismissed(): Boolean =
        prefs.getBoolean(KEY_OAUTH_NOTICE_DISMISSED, false)

    override fun writeOAuthNoticeDismissed(dismissed: Boolean) {
        prefs.edit { putBoolean(KEY_OAUTH_NOTICE_DISMISSED, dismissed) }
    }

    companion object {
        private const val KEY_FRIENDS_JSON = "friends_json"
        private const val KEY_OWNER_GRANTS_JSON = "owner_grants_json"
        private const val KEY_OAUTH_NOTICE_DISMISSED = "oauth_notice_dismissed"
    }
}

private data class StoredFriendAccount(
    @SerializedName("id") val id: String = "",
    @SerializedName("source") val source: String = FriendSource.LXNS.name,
    @SerializedName("display_name") val displayName: String = "",
    @SerializedName("identifier") val identifier: String = "",
    @SerializedName("rating") val rating: Int = 0,
    @SerializedName("record_count") val recordCount: Int = 0,
    @SerializedName("view_token_enc") val viewTokenEnc: String = "",
    @SerializedName("added_at_epoch_ms") val addedAtEpochMs: Long = 0L,
    @SerializedName("last_synced_at_epoch_ms") val lastSyncedAtEpochMs: Long = 0L,
    @SerializedName("score_synced_at_epoch_ms") val scoreSyncedAtEpochMs: Long = 0L,
    @SerializedName("score_access_revoked") val scoreAccessRevoked: Boolean = false
)

private data class StoredOwnerShareGrant(
    @SerializedName("source") val source: String = FriendSource.LXNS.name,
    @SerializedName("owner_token_enc") val ownerTokenEnc: String = "",
    @SerializedName("display_name") val displayName: String = "",
    @SerializedName("identifier") val identifier: String = "",
    @SerializedName("rating") val rating: Int = 0,
    @SerializedName("record_count") val recordCount: Int = 0,
    @SerializedName("updated_at_epoch_ms") val updatedAtEpochMs: Long = 0L
)

/**
 * 统一本地好友与分享凭证仓库：
 * - 查看方仅加密存储轻后端签发的 view_token
 * - 被查看方仅加密存储轻后端签发的 owner_token
 */
class FriendStore(
    private val backend: FriendStorageBackend,
    private val cipher: TokenCipher,
    private val scoreStorage: FriendScoreStorage? = null
) {
    private val gson = Gson()
    private val friendsListType = object : TypeToken<List<StoredFriendAccount>>() {}.type
    private val ownersListType = object : TypeToken<List<StoredOwnerShareGrant>>() {}.type

    @Synchronized
    fun getAll(): List<FriendAccount> {
        return readRawFriends()
            .mapNotNull { stored ->
                val source = runCatching { FriendSource.valueOf(stored.source) }.getOrNull()
                    ?: return@mapNotNull null
                val token = decryptSafely(stored.viewTokenEnc)
                FriendAccount(
                    id = stored.id,
                    source = source,
                    displayName = stored.displayName,
                    identifier = stored.identifier,
                    rating = stored.rating,
                    recordCount = stored.recordCount,
                    viewToken = token,
                    addedAtEpochMs = stored.addedAtEpochMs,
                    lastSyncedAtEpochMs = stored.lastSyncedAtEpochMs,
                    scoreSyncedAtEpochMs = stored.scoreSyncedAtEpochMs,
                    scoreAccessRevoked = stored.scoreAccessRevoked
                )
            }
            // 好友列表按添加时间固定顺序，同步成绩时保持位置稳定。
            .sortedByDescending { it.addedAtEpochMs }
    }

    @Synchronized
    fun findById(id: String): FriendAccount? = getAll().firstOrNull { it.id == id }

    @Synchronized
    fun upsert(friend: FriendAccount): FriendAccount {
        val current = readRawFriends().toMutableList()
        val existingIndex = current.indexOfFirst { existing -> isSameFriend(existing, friend) }

        val merged = if (existingIndex >= 0) {
            val existing = current[existingIndex]
            val sameGrant = decryptSafely(existing.viewTokenEnc) == friend.viewToken
            if (!sameGrant) scoreStorage?.remove(existing.id)
            friend.copy(
                id = existing.id,
                addedAtEpochMs = if (existing.addedAtEpochMs > 0L) existing.addedAtEpochMs else friend.addedAtEpochMs,
                scoreSyncedAtEpochMs = if (sameGrant) friend.scoreSyncedAtEpochMs else 0L,
                scoreAccessRevoked = if (sameGrant) friend.scoreAccessRevoked else false
            )
        } else {
            friend
        }

        val stored = StoredFriendAccount(
            id = merged.id,
            source = merged.source.name,
            displayName = merged.displayName,
            identifier = merged.identifier,
            rating = merged.rating,
            recordCount = merged.recordCount,
            viewTokenEnc = if (merged.viewToken.isNotEmpty()) cipher.encrypt(merged.viewToken) else "",
            addedAtEpochMs = merged.addedAtEpochMs,
            lastSyncedAtEpochMs = merged.lastSyncedAtEpochMs,
            scoreSyncedAtEpochMs = merged.scoreSyncedAtEpochMs,
            scoreAccessRevoked = merged.scoreAccessRevoked
        )

        if (existingIndex >= 0) {
            current[existingIndex] = stored
        } else {
            current.add(stored)
        }
        backend.writeFriendsJson(gson.toJson(current))
        return merged
    }

    @Synchronized
    fun remove(friendId: String): Boolean {
        val current = readRawFriends().toMutableList()
        val removed = current.removeAll { it.id == friendId }
        if (removed) {
            scoreStorage?.remove(friendId)
            backend.writeFriendsJson(gson.toJson(current))
        }
        return removed
    }

    /** Update metadata and all scores only if this is still the same local authorization. */
    @Synchronized
    fun saveScoreSnapshot(expected: FriendAccount, snapshot: FriendScoreSnapshot, scores: List<FriendChartScore>): FriendAccount? {
        val current = findById(expected.id) ?: return null
        if (current.viewToken.isBlank() || current.viewToken != expected.viewToken ||
            (current.scoreAccessRevoked && !expected.scoreAccessRevoked)) return null
        if (current.source != snapshot.source ||
            (current.identifier.isNotBlank() && !current.identifier.equals(snapshot.identifier, ignoreCase = true))) {
            throw IllegalArgumentException("好友对应账号不一致，已保留原成绩")
        }
        if (snapshot.syncedAt < current.scoreSyncedAtEpochMs) return current
        // 全部匹配失败时保留旧成绩，只有上游确认无成绩才允许保存空榜单。
        require(snapshot.rawRecords.isEmpty() || scores.isNotEmpty()) { "好友成绩未匹配到本地谱面，请更新曲库后重试" }
        val storage = requireNotNull(scoreStorage) { "好友成绩存储未初始化" }
        storage.replace(current.id, scores)
        return upsert(current.copy(
            displayName = snapshot.displayName.ifBlank { current.displayName },
            identifier = snapshot.identifier,
            rating = snapshot.rating,
            recordCount = scores.size,
            lastSyncedAtEpochMs = snapshot.syncedAt,
            scoreSyncedAtEpochMs = snapshot.syncedAt,
            scoreAccessRevoked = false
        ))
    }

    @Synchronized
    fun clearRevokedScores(expected: FriendAccount) {
        val current = findById(expected.id) ?: return
        if (current.viewToken != expected.viewToken) return
        upsert(current.copy(recordCount = 0, scoreSyncedAtEpochMs = 0L, scoreAccessRevoked = true))
        scoreStorage?.remove(current.id)
    }

    @Synchronized
    fun getChartRankings(key: FriendChartKey): List<FriendRanking> {
        val friends = getAll().filter { it.viewToken.isNotBlank() && !it.scoreAccessRevoked && it.scoreSyncedAtEpochMs > 0L }
            .associateBy { it.id }
        val storage = scoreStorage ?: return emptyList()
        return rankFriendScores(storage.query(key).mapNotNull { cached ->
            val friend = friends[cached.friendId] ?: return@mapNotNull null
            friend to cached.achievement
        })
    }

    @Synchronized
    fun count(): Int = getAll().size

    @Synchronized
    fun getAllOwnerGrants(): List<OwnerShareGrant> {
        return readRawOwners().mapNotNull { stored ->
            val source = runCatching { FriendSource.valueOf(stored.source) }.getOrNull()
                ?: return@mapNotNull null
            val token = decryptSafely(stored.ownerTokenEnc)
            if (token.isBlank()) return@mapNotNull null
            OwnerShareGrant(
                source = source,
                ownerToken = token,
                displayName = stored.displayName,
                identifier = stored.identifier,
                rating = stored.rating,
                recordCount = stored.recordCount,
                updatedAtEpochMs = stored.updatedAtEpochMs
            )
        }
    }

    @Synchronized
    fun getOwnerGrant(source: FriendSource): OwnerShareGrant? =
        getAllOwnerGrants().firstOrNull { it.source == source }

    @Synchronized
    fun saveOwnerGrant(grant: OwnerShareGrant) {
        val current = readRawOwners().toMutableList()
        current.removeAll { it.source == grant.source.name }
        current.add(
            StoredOwnerShareGrant(
                source = grant.source.name,
                ownerTokenEnc = if (grant.ownerToken.isNotEmpty()) cipher.encrypt(grant.ownerToken) else "",
                displayName = grant.displayName,
                identifier = grant.identifier,
                rating = grant.rating,
                recordCount = grant.recordCount,
                updatedAtEpochMs = grant.updatedAtEpochMs
            )
        )
        backend.writeOwnerGrantsJson(gson.toJson(current))
    }

    @Synchronized
    fun replaceReauthorizedOwnerGrant(
        original: OwnerShareGrant,
        replacement: OwnerShareGrant
    ): OwnerReauthorizationResult {
        val current = getOwnerGrant(original.source)
        if (current == null || current.ownerToken != original.ownerToken) {
            return OwnerReauthorizationResult.ORIGINAL_GRANT_CHANGED
        }
        if (current.identifier.isBlank() || replacement.identifier.isBlank()) {
            return OwnerReauthorizationResult.ACCOUNT_UNVERIFIED
        }
        if (current.source != replacement.source || current.identifier != replacement.identifier) {
            return OwnerReauthorizationResult.ACCOUNT_MISMATCH
        }
        saveOwnerGrant(replacement)
        return OwnerReauthorizationResult.SAVED
    }

    @Synchronized
    fun removeOwnerGrant(source: FriendSource, ownerToken: String): Boolean {
        val current = readRawOwners().toMutableList()
        val removed = current.removeAll {
            it.source == source.name && decryptSafely(it.ownerTokenEnc) == ownerToken
        }
        if (removed) {
            backend.writeOwnerGrantsJson(gson.toJson(current))
        }
        return removed
    }

    @Synchronized
    fun isOAuthNoticeDismissed(): Boolean = backend.readOAuthNoticeDismissed()

    @Synchronized
    fun setOAuthNoticeDismissed(dismissed: Boolean) = backend.writeOAuthNoticeDismissed(dismissed)

    fun getRelayBaseUrl(): String = DEFAULT_RELAY_BASE_URL

    private fun isSameFriend(existing: StoredFriendAccount, candidate: FriendAccount): Boolean {
        if (existing.source != candidate.source.name) return false
        if (existing.id == candidate.id) return true
        return candidate.identifier.isNotBlank() &&
            existing.identifier.equals(candidate.identifier, ignoreCase = true)
    }

    private fun readRawFriends(): List<StoredFriendAccount> {
        val json = backend.readFriendsJson()
        if (json.isBlank()) return emptyList()
        return runCatching {
            gson.fromJson<List<StoredFriendAccount>>(json, friendsListType) ?: emptyList()
        }.getOrDefault(emptyList())
    }

    private fun readRawOwners(): List<StoredOwnerShareGrant> {
        val json = backend.readOwnerGrantsJson()
        if (json.isBlank()) return emptyList()
        return runCatching {
            gson.fromJson<List<StoredOwnerShareGrant>>(json, ownersListType) ?: emptyList()
        }.getOrDefault(emptyList())
    }

    private fun decryptSafely(cipherText: String): String {
        if (cipherText.isEmpty()) return ""
        return runCatching { cipher.decrypt(cipherText) }.getOrDefault("")
    }

    companion object {
        private const val PREF_NAME = "maimai_friends"
        const val DEFAULT_RELAY_BASE_URL = "https://maimai-oauth.pppg.site"

        fun normalizeRelayBaseUrl(raw: String): String {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isEmpty()) return ""
            val lower = trimmed.lowercase()
            return if (lower.startsWith("https://") || lower.startsWith("http://")) {
                trimmed
            } else {
                ""
            }
        }

        @Volatile
        private var instance: FriendStore? = null

        fun init(application: Application) {
            if (instance != null) return
            synchronized(this) {
                if (instance == null) {
                    val prefs = application.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    instance = FriendStore(
                        backend = SharedPrefsFriendStorageBackend(prefs),
                        cipher = AndroidKeystoreTokenCipher(),
                        scoreStorage = SqliteFriendScoreStorage(application)
                    )
                }
            }
        }

        fun getInstance(): FriendStore {
            return instance ?: throw IllegalStateException(
                "FriendStore is not initialized, please call init() first"
            )
        }
    }
}

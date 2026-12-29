package com.paperpig.maimaidata.utils

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import com.paperpig.maimaidata.model.FriendAccount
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
    @SerializedName("last_synced_at_epoch_ms") val lastSyncedAtEpochMs: Long = 0L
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
    private val cipher: TokenCipher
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
                    lastSyncedAtEpochMs = stored.lastSyncedAtEpochMs
                )
            }
            .sortedByDescending { it.lastSyncedAtEpochMs }
    }

    @Synchronized
    fun findById(id: String): FriendAccount? = getAll().firstOrNull { it.id == id }

    @Synchronized
    fun upsert(friend: FriendAccount): FriendAccount {
        val current = readRawFriends().toMutableList()
        val existingIndex = current.indexOfFirst { existing -> isSameFriend(existing, friend) }

        val merged = if (existingIndex >= 0) {
            val existing = current[existingIndex]
            friend.copy(
                id = existing.id,
                addedAtEpochMs = if (existing.addedAtEpochMs > 0L) existing.addedAtEpochMs else friend.addedAtEpochMs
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
            lastSyncedAtEpochMs = merged.lastSyncedAtEpochMs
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
            backend.writeFriendsJson(gson.toJson(current))
        }
        return removed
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
                        cipher = AndroidKeystoreTokenCipher()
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

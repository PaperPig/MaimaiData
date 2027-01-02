package com.paperpig.maimaidata.shared.friend

enum class SharedFriendSource(val wireKey: String) {
    DIVING_FISH("diving_fish"),
    LXNS("lxns");

    val displayLabel: String
        get() = if (this == LXNS) "落雪" else "水鱼"

    companion object {
        fun fromWireKey(raw: String?): SharedFriendSource? {
            val normalized = raw?.trim()?.lowercase() ?: return null
            return entries.firstOrNull { it.wireKey == normalized }
        }
    }
}

data class SharedOwnerShareGrant(
    val source: SharedFriendSource,
    val ownerToken: String,
    val displayName: String = "",
    val identifier: String = "",
    val rating: Int = 0,
    val recordCount: Int = 0,
    val updatedAtEpochMs: Long = 0L
) {
    val effectiveDisplayName: String
        get() = displayName.ifBlank {
            identifier.ifBlank {
                if (source == SharedFriendSource.LXNS) "我的落雪账号" else "我的水鱼账号"
            }
        }
}

data class SharedFriendAccount(
    val id: String,
    val source: SharedFriendSource,
    val displayName: String,
    val identifier: String,
    val rating: Int = 0,
    val recordCount: Int = 0,
    val viewToken: String = "",
    val addedAtEpochMs: Long = 0L,
    val lastSyncedAtEpochMs: Long = 0L,
    val scoreSyncedAtEpochMs: Long = 0L,
    val scoreAccessRevoked: Boolean = false
) {
    val effectiveDisplayName: String
        get() = displayName.ifBlank {
            identifier.ifBlank {
                if (source == SharedFriendSource.LXNS) "落雪好友" else "水鱼好友"
            }
        }
}

data class SharedOwnerViewer(
    val id: String,
    val label: String,
    val createdAt: Long,
    val lastUsedAt: Long
)

data class SharedOwnerProfile(
    val source: SharedFriendSource?,
    val displayName: String,
    val identifier: String,
    val rating: Int,
    val recordCount: Int
)

data class SharedRedeemResult(
    val viewToken: String,
    val source: SharedFriendSource?,
    val displayName: String,
    val identifier: String,
    val rating: Int,
    val recordCount: Int,
    val syncedAt: Long
)

enum class SharedOwnerReauthResult {
    SAVED,
    ACCOUNT_MISMATCH,
    ACCOUNT_UNVERIFIED,
    ORIGINAL_GRANT_CHANGED
}

data class RelayErrorInfo(
    val statusCode: Int,
    val errorCode: String?,
    val message: String,
    val retryAfterSeconds: Int? = null
)

sealed interface RelayCallResult<out T> {
    data class Success<T>(val value: T) : RelayCallResult<T>
    data class Failure(val error: RelayErrorInfo) : RelayCallResult<Nothing>
}

sealed interface FriendRefreshResult {
    data class Updated(val friend: SharedFriendAccount) : FriendRefreshResult
    data object Skipped : FriendRefreshResult
    data class Failed(val error: RelayErrorInfo) : FriendRefreshResult
}

enum class FriendLoadingKind {
    VERIFY_OWNER,
    CREATE_INVITE,
    VIEWERS,
    REVOKE_VIEWER,
    UNBIND,
    REDEEM,
    REFRESH
}

data class OwnerShareCardState(
    val source: SharedFriendSource,
    val grant: SharedOwnerShareGrant?,
    val isReauthorizationRequired: Boolean,
    val accountPrimary: String,
    val accountDetail: String
)

data class FriendCardState(
    val friend: SharedFriendAccount,
    val formattedLastSync: String,
    val isBusy: Boolean
)

sealed interface FriendManageDialog {
    data class OAuthNotice(
        val source: SharedFriendSource,
        val dontShowAgain: Boolean = false
    ) : FriendManageDialog

    data class OwnerAuthExpired(val source: SharedFriendSource) : FriendManageDialog

    data class WrongOwnerAccount(
        val expectedIdentifier: String,
        val actualIdentifier: String
    ) : FriendManageDialog

    data class CreateInvite(
        val source: SharedFriendSource,
        val label: String = ""
    ) : FriendManageDialog

    data class InviteResult(val code: String) : FriendManageDialog

    data class ViewersEmpty(val source: SharedFriendSource) : FriendManageDialog

    data class ViewersList(
        val source: SharedFriendSource,
        val ownerToken: String,
        val viewers: List<SharedOwnerViewer>
    ) : FriendManageDialog

    data class ConfirmRevokeViewer(
        val source: SharedFriendSource,
        val ownerToken: String,
        val viewers: List<SharedOwnerViewer>,
        val target: SharedOwnerViewer
    ) : FriendManageDialog

    data class ConfirmUnbindOwner(
        val source: SharedFriendSource,
        val accountLabel: String
    ) : FriendManageDialog

    data class UnbindFailedReauthorize(val source: SharedFriendSource) : FriendManageDialog

    data class RedeemCode(val code: String = "") : FriendManageDialog

    data class ConfirmRemoveFriend(val friend: SharedFriendAccount) : FriendManageDialog
}

data class FriendManageUiState(
    val ownerCards: List<OwnerShareCardState> = emptyList(),
    val friends: List<FriendCardState> = emptyList(),
    val activeDialog: FriendManageDialog? = null,
    val loading: FriendLoadingKind? = null
)

sealed interface FriendManageMessage {
    data class OwnerAuthSuccess(val source: SharedFriendSource) : FriendManageMessage
    data class OwnerAuthFailed(val error: String) : FriendManageMessage
    data object VerifyOwnerFailed : FriendManageMessage
    data object OwnerIdentifierMissing : FriendManageMessage
    data class CreateInviteFailed(val error: String?) : FriendManageMessage
    data class LoadViewersFailed(val error: String?) : FriendManageMessage
    data class ViewerRevoked(val name: String) : FriendManageMessage
    data class RevokeViewerFailed(val error: String?) : FriendManageMessage
    data class UnbindSuccess(val source: SharedFriendSource) : FriendManageMessage
    data object UnbindRetry : FriendManageMessage
    data object MissingInviteCodeInput : FriendManageMessage
    data class RedeemFailed(val error: String?) : FriendManageMessage
    data class RedeemSuccess(val name: String, val recordCount: Int) : FriendManageMessage
    data class RedeemScoreSyncFailed(val detail: String?, val retryAfterSeconds: Int?) : FriendManageMessage
    data class RefreshSuccess(val name: String, val recordCount: Int) : FriendManageMessage
    data class RefreshFailed(val detail: String?, val retryAfterSeconds: Int?) : FriendManageMessage
    data class FriendRemoved(val name: String) : FriendManageMessage
    data class RemoveFriendFailed(val error: String?) : FriendManageMessage
    data class RawError(val message: String) : FriendManageMessage
}

sealed interface FriendManageEffect {
    data class OpenUrl(val url: String) : FriendManageEffect
    data class CopyInviteCode(val code: String) : FriendManageEffect
    data class ShareInviteCode(val code: String) : FriendManageEffect
    data class ShowMessage(val message: FriendManageMessage) : FriendManageEffect
}

interface FriendManageStore {
    fun getAllFriends(): List<SharedFriendAccount>
    fun upsertFriend(friend: SharedFriendAccount): SharedFriendAccount
    suspend fun removeFriend(friendId: String): Boolean
    fun getOwnerGrant(source: SharedFriendSource): SharedOwnerShareGrant?
    fun saveOwnerGrant(grant: SharedOwnerShareGrant)
    fun replaceReauthorizedOwnerGrant(
        original: SharedOwnerShareGrant,
        replacement: SharedOwnerShareGrant
    ): SharedOwnerReauthResult

    fun removeOwnerGrant(source: SharedFriendSource, ownerToken: String): Boolean
    fun isOAuthNoticeDismissed(): Boolean
    fun setOAuthNoticeDismissed(dismissed: Boolean)
}

interface FriendRelayGateway {
    fun buildOAuthStartUrl(source: SharedFriendSource): RelayCallResult<String>
    suspend fun fetchOwnerProfile(ownerToken: String): RelayCallResult<SharedOwnerProfile>
    suspend fun createInviteCode(ownerToken: String, label: String): RelayCallResult<String>
    suspend fun listOwnerViewers(ownerToken: String): RelayCallResult<List<SharedOwnerViewer>>
    suspend fun revokeViewer(ownerToken: String, viewerId: String): RelayCallResult<Unit>
    suspend fun revokeOwnerGrant(ownerToken: String): RelayCallResult<Unit>
    suspend fun redeemInviteCode(code: String): RelayCallResult<SharedRedeemResult>
    suspend fun refreshFriendScores(friend: SharedFriendAccount): FriendRefreshResult
}

interface FriendTimeFormatter {
    fun formatTimestamp(epochMs: Long): String
}

package com.paperpig.maimaidata.ui.maimaidxprober

import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.model.FriendAccount
import com.paperpig.maimaidata.model.FriendCatalogMatcher
import com.paperpig.maimaidata.model.FriendSource
import com.paperpig.maimaidata.model.OwnerShareGrant
import com.paperpig.maimaidata.network.friend.FriendRelayClient
import com.paperpig.maimaidata.network.friend.FriendRelayException
import com.paperpig.maimaidata.shared.friend.FriendManageRules
import com.paperpig.maimaidata.shared.friend.FriendManageStore
import com.paperpig.maimaidata.shared.friend.FriendRefreshResult
import com.paperpig.maimaidata.shared.friend.FriendRelayGateway
import com.paperpig.maimaidata.shared.friend.FriendTimeFormatter
import com.paperpig.maimaidata.shared.friend.RelayCallResult
import com.paperpig.maimaidata.shared.friend.RelayErrorInfo
import com.paperpig.maimaidata.shared.friend.SharedFriendAccount
import com.paperpig.maimaidata.shared.friend.SharedFriendSource
import com.paperpig.maimaidata.shared.friend.SharedOwnerProfile
import com.paperpig.maimaidata.shared.friend.SharedOwnerReauthResult
import com.paperpig.maimaidata.shared.friend.SharedOwnerShareGrant
import com.paperpig.maimaidata.shared.friend.SharedOwnerViewer
import com.paperpig.maimaidata.shared.friend.SharedRedeemResult
import com.paperpig.maimaidata.utils.FriendStore
import com.paperpig.maimaidata.utils.OwnerReauthorizationResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AndroidFriendManageStore(
    private val friendStore: FriendStore = FriendStore.getInstance(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : FriendManageStore {
    override fun getAllFriends(): List<SharedFriendAccount> =
        friendStore.getAll().map { it.toSharedModel() }

    override fun upsertFriend(friend: SharedFriendAccount): SharedFriendAccount =
        friendStore.upsert(friend.toAndroidModel()).toSharedModel()

    override suspend fun removeFriend(friendId: String): Boolean =
        withContext(ioDispatcher) {
            friendStore.remove(friendId)
        }

    override fun getOwnerGrant(source: SharedFriendSource): SharedOwnerShareGrant? =
        friendStore.getOwnerGrant(source.toAndroidSource())?.toSharedModel()

    override fun saveOwnerGrant(grant: SharedOwnerShareGrant) {
        friendStore.saveOwnerGrant(grant.toAndroidModel())
    }

    override fun replaceReauthorizedOwnerGrant(
        original: SharedOwnerShareGrant,
        replacement: SharedOwnerShareGrant
    ): SharedOwnerReauthResult {
        return when (
            friendStore.replaceReauthorizedOwnerGrant(
                original.toAndroidModel(),
                replacement.toAndroidModel()
            )
        ) {
            OwnerReauthorizationResult.SAVED -> SharedOwnerReauthResult.SAVED
            OwnerReauthorizationResult.ACCOUNT_MISMATCH -> SharedOwnerReauthResult.ACCOUNT_MISMATCH
            OwnerReauthorizationResult.ACCOUNT_UNVERIFIED -> SharedOwnerReauthResult.ACCOUNT_UNVERIFIED
            OwnerReauthorizationResult.ORIGINAL_GRANT_CHANGED -> SharedOwnerReauthResult.ORIGINAL_GRANT_CHANGED
        }
    }

    override fun removeOwnerGrant(source: SharedFriendSource, ownerToken: String): Boolean =
        friendStore.removeOwnerGrant(source.toAndroidSource(), ownerToken)

    override fun isOAuthNoticeDismissed(): Boolean = friendStore.isOAuthNoticeDismissed()

    override fun setOAuthNoticeDismissed(dismissed: Boolean) {
        friendStore.setOAuthNoticeDismissed(dismissed)
    }
}

class AndroidFriendRelayGateway(
    private val relayClient: FriendRelayClient = FriendRelayClient.instance,
    private val friendStore: FriendStore = FriendStore.getInstance(),
    private val relayBaseUrl: String = FriendStore.DEFAULT_RELAY_BASE_URL,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val catalogNotReadyMessage: String
) : FriendRelayGateway {

    override fun buildOAuthStartUrl(source: SharedFriendSource): RelayCallResult<String> {
        return try {
            RelayCallResult.Success(
                relayClient.buildOAuthStartUrl(relayBaseUrl, source.toAndroidSource())
            )
        } catch (e: Exception) {
            RelayCallResult.Failure(e.toRelayErrorInfo())
        }
    }

    override suspend fun fetchOwnerProfile(ownerToken: String): RelayCallResult<SharedOwnerProfile> =
        executeCall {
            val dto = relayClient.fetchOwnerProfile(relayBaseUrl, ownerToken)
            SharedOwnerProfile(
                source = dto.toFriendSource()?.toSharedSource(),
                displayName = dto.displayName,
                identifier = dto.identifier,
                rating = dto.rating,
                recordCount = dto.recordCount
            )
        }

    override suspend fun createInviteCode(ownerToken: String, label: String): RelayCallResult<String> =
        executeCall {
            relayClient.createInviteCode(relayBaseUrl, ownerToken, label).code
        }

    override suspend fun listOwnerViewers(ownerToken: String): RelayCallResult<List<SharedOwnerViewer>> =
        executeCall {
            relayClient.listOwnerViewers(relayBaseUrl, ownerToken).map { viewer ->
                SharedOwnerViewer(
                    id = viewer.id,
                    label = viewer.label,
                    createdAt = viewer.createdAt,
                    lastUsedAt = viewer.lastUsedAt
                )
            }
        }

    override suspend fun revokeViewer(ownerToken: String, viewerId: String): RelayCallResult<Unit> =
        executeCall {
            relayClient.revokeViewer(relayBaseUrl, ownerToken, viewerId)
        }

    override suspend fun revokeOwnerGrant(ownerToken: String): RelayCallResult<Unit> =
        executeCall {
            relayClient.revokeOwnerGrant(relayBaseUrl, ownerToken)
        }

    override suspend fun redeemInviteCode(code: String): RelayCallResult<SharedRedeemResult> =
        executeCall {
            val result = relayClient.redeemInviteCode(relayBaseUrl, code)
            SharedRedeemResult(
                viewToken = result.viewToken,
                source = result.friend.toFriendSource()?.toSharedSource(),
                displayName = result.friend.displayName,
                identifier = result.friend.identifier,
                rating = result.friend.rating,
                recordCount = result.friend.recordCount,
                syncedAt = result.friend.syncedAt
            )
        }

    override suspend fun refreshFriendScores(friend: SharedFriendAccount): FriendRefreshResult =
        withContext(ioDispatcher) {
            val androidFriend = friend.toAndroidModel()
            try {
                val snapshot = relayClient.fetchFriendRecords(
                    baseUrl = relayBaseUrl,
                    viewToken = androidFriend.viewToken,
                    force = true
                )
                val catalogue = AppDataBase.getInstance().songWithChartDao().getFriendChartCatalog()
                if (catalogue.isEmpty() && snapshot.rawRecords.isNotEmpty()) {
                    throw IOException(catalogNotReadyMessage)
                }
                val scores = FriendCatalogMatcher(catalogue).map(snapshot.rawRecords)
                val updated = friendStore.saveScoreSnapshot(androidFriend, snapshot, scores)
                if (updated != null) {
                    FriendRefreshResult.Updated(updated.toSharedModel())
                } else {
                    FriendRefreshResult.Skipped
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: FriendRelayException) {
                if (FriendManageRules.isViewerScoreRevokedError(e.errorCode)) {
                    friendStore.clearRevokedScores(androidFriend)
                }
                FriendRefreshResult.Failed(e.toRelayErrorInfo())
            } catch (e: Throwable) {
                FriendRefreshResult.Failed(e.toRelayErrorInfo())
            }
        }

    private suspend fun <T> executeCall(block: () -> T): RelayCallResult<T> =
        withContext(ioDispatcher) {
            try {
                RelayCallResult.Success(block())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                RelayCallResult.Failure(e.toRelayErrorInfo())
            }
        }

    private fun Throwable.toRelayErrorInfo(): RelayErrorInfo = when (this) {
        is FriendRelayException -> RelayErrorInfo(
            statusCode = statusCode,
            errorCode = errorCode,
            message = message.orEmpty(),
            retryAfterSeconds = retryAfterSeconds
        )

        else -> RelayErrorInfo(
            statusCode = 0,
            errorCode = null,
            message = message.orEmpty()
        )
    }
}

class AndroidFriendTimeFormatter : FriendTimeFormatter {
    private val formatter = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    }

    override fun formatTimestamp(epochMs: Long): String =
        formatter.get()?.format(Date(epochMs)).orEmpty()
}

private fun FriendSource.toSharedSource(): SharedFriendSource = when (this) {
    FriendSource.DIVING_FISH -> SharedFriendSource.DIVING_FISH
    FriendSource.LXNS -> SharedFriendSource.LXNS
}

private fun SharedFriendSource.toAndroidSource(): FriendSource = when (this) {
    SharedFriendSource.DIVING_FISH -> FriendSource.DIVING_FISH
    SharedFriendSource.LXNS -> FriendSource.LXNS
}

internal fun FriendAccount.toSharedModel(): SharedFriendAccount = SharedFriendAccount(
    id = id,
    source = source.toSharedSource(),
    displayName = displayName,
    identifier = identifier,
    rating = rating,
    recordCount = recordCount,
    viewToken = viewToken,
    addedAtEpochMs = addedAtEpochMs,
    lastSyncedAtEpochMs = lastSyncedAtEpochMs,
    scoreSyncedAtEpochMs = scoreSyncedAtEpochMs,
    scoreAccessRevoked = scoreAccessRevoked
)

private fun SharedFriendAccount.toAndroidModel(): FriendAccount = FriendAccount(
    id = id,
    source = source.toAndroidSource(),
    displayName = displayName,
    identifier = identifier,
    rating = rating,
    recordCount = recordCount,
    viewToken = viewToken,
    addedAtEpochMs = addedAtEpochMs,
    lastSyncedAtEpochMs = lastSyncedAtEpochMs,
    scoreSyncedAtEpochMs = scoreSyncedAtEpochMs,
    scoreAccessRevoked = scoreAccessRevoked
)

private fun OwnerShareGrant.toSharedModel(): SharedOwnerShareGrant = SharedOwnerShareGrant(
    source = source.toSharedSource(),
    ownerToken = ownerToken,
    displayName = displayName,
    identifier = identifier,
    rating = rating,
    recordCount = recordCount,
    updatedAtEpochMs = updatedAtEpochMs
)

private fun SharedOwnerShareGrant.toAndroidModel(): OwnerShareGrant = OwnerShareGrant(
    source = source.toAndroidSource(),
    ownerToken = ownerToken,
    displayName = displayName,
    identifier = identifier,
    rating = rating,
    recordCount = recordCount,
    updatedAtEpochMs = updatedAtEpochMs
)

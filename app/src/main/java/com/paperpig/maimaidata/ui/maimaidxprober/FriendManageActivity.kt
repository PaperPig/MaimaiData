package com.paperpig.maimaidata.ui.maimaidxprober

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.shared.friend.FriendManageCoordinator
import com.paperpig.maimaidata.shared.friend.FriendManageEffect
import com.paperpig.maimaidata.shared.friend.FriendManageMessage
import com.paperpig.maimaidata.shared.friend.FriendManageScreen
import com.paperpig.maimaidata.utils.enableAppEdgeToEdge
import java.util.UUID

/**
 * 统一好友管理页（仅 OAuth 中继方案）：
 * - 作为被查看方 B：通过轻后端完成落雪 / 水鱼 OAuth 授权，生成 10 分钟一次性好友码，随时按人撤权或解绑
 * - 作为查看方 A：输入一次性好友码兑换专属只读 view_token，添加后同步并保存 B 的全曲成绩
 */
class FriendManageActivity : AppCompatActivity() {

    private lateinit var coordinator: FriendManageCoordinator

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableAppEdgeToEdge(
            lightNavigationBar = true,
            lightStatusBar = false
        )

        coordinator = FriendManageCoordinator(
            store = AndroidFriendManageStore(),
            relay = AndroidFriendRelayGateway(
                catalogNotReadyMessage = getString(R.string.friend_catalog_not_ready)
            ),
            timeFormatter = AndroidFriendTimeFormatter(),
            nowEpochMs = System::currentTimeMillis,
            generateId = { UUID.randomUUID().toString() }
        )

        setContent {
            val state by coordinator.uiState.collectAsState()
            FriendManageScreen(
                state = state,
                formatViewerTimestamp = coordinator::formatViewerTimestamp,
                onOwnerPrimaryAction = { source ->
                    coordinator.onOwnerPrimaryAction(source, ::handleEffect)
                },
                onOwnerViewersClick = { source ->
                    coordinator.openViewers(lifecycleScope, source, ::handleEffect)
                },
                onOwnerUnbindClick = coordinator::requestUnbindOwner,
                onOpenRedeemCode = coordinator::openRedeemCode,
                onRefreshFriend = { friend ->
                    coordinator.refreshFriend(lifecycleScope, friend, firstSync = false, ::handleEffect)
                },
                onRemoveFriend = coordinator::requestRemoveFriend,
                onDismissDialog = coordinator::dismissDialog,
                onToggleOAuthNoticeDontShowAgain = coordinator::toggleOAuthNoticeDontShowAgain,
                onConfirmOAuthNotice = { coordinator.confirmOAuthNotice(::handleEffect) },
                onRequestReauthorize = { source ->
                    coordinator.requestOwnerOAuth(source, ::handleEffect)
                },
                onStartReauthorizeDirect = { source ->
                    coordinator.startOwnerOAuthDirect(source, ::handleEffect)
                },
                onInviteLabelChange = coordinator::updateInviteLabel,
                onSubmitCreateInvite = {
                    coordinator.submitCreateInvite(lifecycleScope, ::handleEffect)
                },
                onCopyInviteCode = { code ->
                    coordinator.copyInviteCode(code, ::handleEffect)
                },
                onShareInviteCode = { code ->
                    coordinator.shareInviteCode(code, ::handleEffect)
                },
                onRequestRevokeViewer = coordinator::requestRevokeViewer,
                onCancelRevokeViewer = coordinator::cancelRevokeViewer,
                onConfirmRevokeViewer = {
                    coordinator.confirmRevokeViewer(lifecycleScope, ::handleEffect)
                },
                onConfirmUnbindOwner = {
                    coordinator.confirmUnbindOwner(lifecycleScope, ::handleEffect)
                },
                onRedeemCodeChange = coordinator::updateRedeemCode,
                onSubmitRedeemCode = {
                    coordinator.submitRedeemCode(lifecycleScope, ::handleEffect)
                },
                onConfirmRemoveFriend = {
                    coordinator.confirmRemoveFriend(lifecycleScope, ::handleEffect)
                },
                onNavigateBack = { finish() }
            )
        }

        handleOAuthCallbackIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOAuthCallbackIntent(intent)
    }

    private fun handleOAuthCallbackIntent(incomingIntent: Intent?) {
        val data = incomingIntent?.data ?: return
        val queryParams = data.queryParameterNames.associateWith { key -> data.getQueryParameter(key) }
        coordinator.handleOAuthCallback(
            scope = lifecycleScope,
            scheme = data.scheme,
            host = data.host,
            queryParams = queryParams,
            onConsumed = { incomingIntent.data = null },
            onEffect = ::handleEffect
        )
    }

    private fun handleEffect(effect: FriendManageEffect) {
        if (isFinishing || isDestroyed) return
        when (effect) {
            is FriendManageEffect.OpenUrl -> {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(effect.url)))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(this, R.string.open_browser_failed, Toast.LENGTH_SHORT).show()
                }
            }

            is FriendManageEffect.CopyInviteCode -> {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("maimai_friend_code", effect.code))
                Toast.makeText(
                    this,
                    getString(R.string.friends_invite_copied, effect.code),
                    Toast.LENGTH_SHORT
                ).show()
            }

            is FriendManageEffect.ShareInviteCode -> {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, getString(R.string.friends_invite_share_text, effect.code))
                }
                try {
                    startActivity(Intent.createChooser(shareIntent, getString(R.string.friends_invite_share)))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(this, R.string.open_browser_failed, Toast.LENGTH_SHORT).show()
                }
            }

            is FriendManageEffect.ShowMessage -> showMessage(effect.message)
        }
    }

    private fun showMessage(message: FriendManageMessage) {
        val (text, duration) = when (message) {
            is FriendManageMessage.OwnerAuthSuccess ->
                getString(R.string.friends_share_auth_success, message.source.displayLabel) to Toast.LENGTH_LONG

            is FriendManageMessage.OwnerAuthFailed ->
                getString(R.string.friends_share_auth_failed, message.error) to Toast.LENGTH_LONG

            FriendManageMessage.VerifyOwnerFailed ->
                getString(R.string.friends_share_verify_owner_failed) to Toast.LENGTH_LONG

            FriendManageMessage.OwnerIdentifierMissing ->
                getString(R.string.friends_share_owner_identifier_missing) to Toast.LENGTH_LONG

            is FriendManageMessage.CreateInviteFailed ->
                (message.error?.takeIf { it.isNotBlank() } ?: "生成好友码失败") to Toast.LENGTH_LONG

            is FriendManageMessage.LoadViewersFailed ->
                (message.error?.takeIf { it.isNotBlank() } ?: "加载查看方列表失败") to Toast.LENGTH_LONG

            is FriendManageMessage.ViewerRevoked ->
                getString(R.string.friends_viewers_revoked, message.name) to Toast.LENGTH_SHORT

            is FriendManageMessage.RevokeViewerFailed ->
                (message.error?.takeIf { it.isNotBlank() } ?: "撤权失败") to Toast.LENGTH_LONG

            is FriendManageMessage.UnbindSuccess ->
                getString(R.string.friends_unbind_success, message.source.displayLabel) to Toast.LENGTH_SHORT

            FriendManageMessage.UnbindRetry ->
                getString(R.string.friends_unbind_retry) to Toast.LENGTH_LONG

            FriendManageMessage.MissingInviteCodeInput ->
                "请输入一次性好友码" to Toast.LENGTH_SHORT

            is FriendManageMessage.RedeemFailed ->
                (message.error?.takeIf { it.isNotBlank() } ?: "添加好友失败") to Toast.LENGTH_LONG

            is FriendManageMessage.RedeemSuccess ->
                getString(R.string.friends_redeem_success, message.name, message.recordCount) to Toast.LENGTH_SHORT

            is FriendManageMessage.RedeemScoreSyncFailed -> {
                val detail = formatRefreshError(message.detail, message.retryAfterSeconds)
                getString(R.string.friends_redeem_score_sync_failed, detail) to Toast.LENGTH_LONG
            }

            is FriendManageMessage.RefreshSuccess ->
                getString(R.string.friend_refresh_success, message.name, message.recordCount) to Toast.LENGTH_SHORT

            is FriendManageMessage.RefreshFailed ->
                formatRefreshError(message.detail, message.retryAfterSeconds) to Toast.LENGTH_LONG

            is FriendManageMessage.FriendRemoved ->
                getString(R.string.friend_removed, message.name) to Toast.LENGTH_SHORT

            is FriendManageMessage.RemoveFriendFailed ->
                (message.error?.takeIf { it.isNotBlank() } ?: getString(R.string.friend_score_sync_error)) to Toast.LENGTH_LONG

            is FriendManageMessage.RawError ->
                message.message to Toast.LENGTH_LONG
        }
        Toast.makeText(this, text, duration).show()
    }

    private fun formatRefreshError(detail: String?, retryAfterSeconds: Int?): String {
        return if (retryAfterSeconds != null) {
            getString(R.string.friend_score_retry_after, retryAfterSeconds)
        } else {
            detail?.takeIf { it.isNotBlank() } ?: getString(R.string.friend_score_sync_error)
        }
    }
}

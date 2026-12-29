package com.paperpig.maimaidata.ui.maimaidxprober

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.ActivityFriendManageBinding
import com.paperpig.maimaidata.databinding.DialogFriendOauthNoticeBinding
import com.paperpig.maimaidata.databinding.ItemFriendViewerBinding
import com.paperpig.maimaidata.databinding.ItemOwnerShareAccountBinding
import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.model.FriendAccount
import com.paperpig.maimaidata.model.FriendCatalogMatcher
import com.paperpig.maimaidata.model.FriendSource
import com.paperpig.maimaidata.model.OwnerShareGrant
import com.paperpig.maimaidata.network.friend.FriendRelayClient
import com.paperpig.maimaidata.network.friend.FriendRelayException
import com.paperpig.maimaidata.network.friend.OwnerViewerItem
import com.paperpig.maimaidata.ui.BaseActivity
import com.paperpig.maimaidata.utils.FriendStore
import com.paperpig.maimaidata.utils.OwnerReauthorizationResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * 统一好友管理页（仅 OAuth 中继方案）：
 * - 作为被查看方 B：通过轻后端完成落雪 / 水鱼 OAuth 授权，生成 10 分钟一次性好友码，随时按人撤权或解绑
 * - 作为查看方 A：输入一次性好友码兑换专属只读 view_token，添加后同步并保存 B 的全曲成绩
 */
class FriendManageActivity : BaseActivity<ActivityFriendManageBinding>() {

    private val friendStore by lazy { FriendStore.getInstance() }
    private val relayClient = FriendRelayClient.instance
    private val relayBaseUrl = FriendStore.DEFAULT_RELAY_BASE_URL
    private val dateFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    private lateinit var adapter: FriendAdapter
    private var activeLoadingCount = 0
    private val ownerReauthorizationRequired = mutableSetOf<FriendSource>()

    override fun inflateBinding() = ActivityFriendManageBinding.inflate(layoutInflater)

    override fun topInsetTargetView(): View = binding.toolbarLayout.toolbar

    override fun bottomInsetTargetView(): View = binding.friendsScroll

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setSupportActionBar(binding.toolbarLayout.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
            setTitle(R.string.friends_manage_title)
        }

        setupViews()
        renderAll()
        handleOAuthCallbackIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOAuthCallbackIntent(intent)
    }

    private fun isOwnerAuthorizationExpiredError(error: Throwable): Boolean =
        error is FriendRelayException &&
            error.statusCode == 401 &&
            error.errorCode in setOf("invalid_owner_token", "upstream_revoked", "upstream_unauthorized")

    private fun handleOwnerAuthorizationExpired(source: FriendSource, ownerToken: String) {
        if (friendStore.getOwnerGrant(source)?.ownerToken != ownerToken) return
        if (ownerReauthorizationRequired.add(source)) {
            renderOwnerCards()
        }
        val sourceLabel = if (source == FriendSource.LXNS) "落雪" else "水鱼"
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.friends_share_authorization_expired)
            .setMessage(getString(R.string.friends_share_reauthorize_message, sourceLabel))
            .setPositiveButton(R.string.friends_share_action_reauthorize) { _, _ ->
                requestOwnerOAuth(source)
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun setupViews() {
        setupOwnerAccount(FriendSource.DIVING_FISH, binding.shareDfAccount)
        setupOwnerAccount(FriendSource.LXNS, binding.shareLxnsAccount)

        binding.addFriendByCodeBtn.setOnClickListener { showRedeemCodeDialog() }

        adapter = FriendAdapter(
            onRefreshClick = { friend -> refreshFriend(friend) },
            onRemoveClick = { friend -> confirmRemoveFriend(friend) }
        )
        binding.friendsRv.apply {
            layoutManager = LinearLayoutManager(this@FriendManageActivity)
            adapter = this@FriendManageActivity.adapter
        }
    }

    private fun setupOwnerAccount(source: FriendSource, row: ItemOwnerShareAccountBinding) = with(row) {
        accountTitle.setText(
            if (source == FriendSource.LXNS) R.string.friends_share_lxns_title
            else R.string.friends_share_df_title
        )
        accountDetailLabel.setText(
            if (source == FriendSource.LXNS) R.string.friends_share_lxns_id_label
            else R.string.friends_share_df_nickname_label
        )
        viewersButton.setOnClickListener { showViewersDialog(source) }
        unbindButton.setOnClickListener { confirmUnbindOwner(source) }
    }

    private fun renderAll() {
        renderOwnerCards()
        val list = friendStore.getAll()
        adapter.submitList(list)
        binding.friendsEmptyTv.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun renderOwnerCards() {
        renderOwnerAccount(FriendSource.DIVING_FISH, binding.shareDfAccount)
        renderOwnerAccount(FriendSource.LXNS, binding.shareLxnsAccount)
    }

    private fun renderOwnerAccount(source: FriendSource, row: ItemOwnerShareAccountBinding) = with(row) {
        val grant = friendStore.getOwnerGrant(source)
        val reauthorizationRequired = grant != null && source in ownerReauthorizationRequired
        accountInfo.isVisible = grant != null
        if (grant != null) {
            val missingValue = getString(R.string.friends_share_value_missing)
            val detail = if (source == FriendSource.LXNS) grant.identifier else grant.displayName
            accountName.text = ownerAccountName(grant).ifBlank { missingValue }
            accountDetail.text = detail.ifBlank { missingValue }
        }
        accountStatus.setText(
            when {
                grant == null -> R.string.friends_share_not_authorized
                reauthorizationRequired -> R.string.friends_share_authorization_expired
                else -> R.string.friends_share_authorized
            }
        )
        primaryActionButton.setText(
            when {
                grant == null -> R.string.friends_share_action_authorize
                reauthorizationRequired -> R.string.friends_share_action_reauthorize
                else -> R.string.friends_share_action_invite
            }
        )
        primaryActionButton.setOnClickListener {
            if (grant == null || reauthorizationRequired) requestOwnerOAuth(source)
            else showCreateInviteDialog(source)
        }
        secondaryActions.isVisible = grant != null
    }

    private fun ownerAccountName(grant: OwnerShareGrant): String =
        if (grant.source == FriendSource.LXNS) grant.displayName else grant.identifier

    private fun handleOAuthCallbackIntent(incomingIntent: Intent?) {
        val data = incomingIntent?.data ?: return
        if (data.scheme != "maimaidata" || data.host != "friend-oauth") return

        val error = data.getQueryParameter("error")?.takeIf { it.isNotBlank() }
        val source = FriendSource.fromWireKey(data.getQueryParameter("provider"))
        val ownerToken = data.getQueryParameter("owner_token")?.trim().orEmpty()
        if (error != null || source == null || ownerToken.isEmpty()) {
            incomingIntent.data = null
            if (error != null) {
                Toast.makeText(this, getString(R.string.friends_share_auth_failed, error), Toast.LENGTH_LONG).show()
            }
            return
        }

        val originalGrant = friendStore.getOwnerGrant(source)
        if (originalGrant != null) {
            verifyReauthorizedOwner(originalGrant, ownerToken, incomingIntent)
            return
        }

        incomingIntent.data = null
        val grant = OwnerShareGrant(
            source = source,
            ownerToken = ownerToken,
            displayName = data.getQueryParameter("display_name").orEmpty(),
            identifier = data.getQueryParameter("identifier").orEmpty(),
            rating = data.getQueryParameter("rating")?.toIntOrNull() ?: 0,
            recordCount = data.getQueryParameter("record_count")?.toIntOrNull() ?: 0,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        friendStore.saveOwnerGrant(grant)
        showOwnerAuthorizationSuccess(grant)
    }

    private fun verifyReauthorizedOwner(originalGrant: OwnerShareGrant, ownerToken: String, incomingIntent: Intent) {
        lifecycleScope.launch {
            val profile = try {
                withLoading(R.string.friends_loading_verify_owner) {
                    withContext(Dispatchers.IO) { relayClient.fetchOwnerProfile(relayBaseUrl, ownerToken) }
                }
            } catch (_: IOException) {
                null
            }
            incomingIntent.data = null
            val provider = profile?.toFriendSource()
            if (profile == null || provider == null) {
                Toast.makeText(
                    this@FriendManageActivity, R.string.friends_share_verify_owner_failed, Toast.LENGTH_LONG
                ).show()
                return@launch
            }
            val replacement = OwnerShareGrant(
                source = provider,
                ownerToken = ownerToken,
                displayName = profile.displayName.orEmpty(),
                identifier = profile.identifier.orEmpty(),
                rating = profile.rating,
                recordCount = profile.recordCount,
                updatedAtEpochMs = System.currentTimeMillis()
            )

            when (friendStore.replaceReauthorizedOwnerGrant(originalGrant, replacement)) {
                OwnerReauthorizationResult.SAVED -> showOwnerAuthorizationSuccess(replacement)
                OwnerReauthorizationResult.ACCOUNT_MISMATCH -> {
                    MaterialAlertDialogBuilder(this@FriendManageActivity)
                        .setTitle(R.string.friends_share_wrong_owner_title)
                        .setMessage(getString(
                            R.string.friends_share_wrong_owner_message,
                            originalGrant.identifier,
                            replacement.identifier
                        ))
                        .setPositiveButton(android.R.string.ok, null)
                        .show()
                }
                OwnerReauthorizationResult.ACCOUNT_UNVERIFIED -> Toast.makeText(
                    this@FriendManageActivity, R.string.friends_share_owner_identifier_missing, Toast.LENGTH_LONG
                ).show()
                OwnerReauthorizationResult.ORIGINAL_GRANT_CHANGED -> Unit
            }
        }
    }

    private fun showOwnerAuthorizationSuccess(grant: OwnerShareGrant) {
        ownerReauthorizationRequired.remove(grant.source)
        renderAll()

        val sourceLabel = if (grant.source == FriendSource.LXNS) "落雪" else "水鱼"
        Toast.makeText(
            this,
            getString(R.string.friends_share_auth_success, sourceLabel),
            Toast.LENGTH_LONG
        ).show()
    }

    private fun requestOwnerOAuth(source: FriendSource) {
        if (friendStore.isOAuthNoticeDismissed()) {
            startOwnerOAuth(source)
            return
        }
        val sourceLabel = if (source == FriendSource.LXNS) "落雪" else "水鱼"
        val dialogBinding = DialogFriendOauthNoticeBinding.inflate(layoutInflater)
        dialogBinding.oauthNoticeMessageTv.text = getString(R.string.friends_oauth_notice_message, sourceLabel)
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.friends_oauth_notice_title, sourceLabel))
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.friends_oauth_notice_continue) { _, _ ->
                if (dialogBinding.oauthNoticeDontShowCb.isChecked) {
                    friendStore.setOAuthNoticeDismissed(true)
                }
                startOwnerOAuth(source)
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun startOwnerOAuth(source: FriendSource) {
        val startUrl = try {
            relayClient.buildOAuthStartUrl(relayBaseUrl, source)
        } catch (e: Exception) {
            Toast.makeText(this, e.message, Toast.LENGTH_LONG).show()
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(startUrl)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.open_browser_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun showCreateInviteDialog(source: FriendSource) {
        val grant = friendStore.getOwnerGrant(source) ?: return

        val input = EditText(this).apply {
            hint = getString(R.string.friends_invite_label_hint)
            textSize = 15f
            filters = arrayOf(InputFilter.LengthFilter(32))
            setSingleLine(true)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.friends_invite_dialog_title)
            .setMessage(R.string.friends_invite_dialog_message)
            .setView(wrapDialogInput(input))
            .setPositiveButton(R.string.friends_invite_generate) { _, _ ->
                val label = input.text?.toString()?.trim().orEmpty()
                lifecycleScope.launch {
                    try {
                        val invite = withLoading(R.string.friends_loading_create_invite) {
                            withContext(Dispatchers.IO) {
                                relayClient.createInviteCode(relayBaseUrl, grant.ownerToken, label)
                            }
                        }
                        if (ownerReauthorizationRequired.remove(source)) renderOwnerCards()
                        showInviteResultDialog(invite.code)
                    } catch (e: Exception) {
                        if (isOwnerAuthorizationExpiredError(e)) {
                            handleOwnerAuthorizationExpired(source, grant.ownerToken)
                        } else {
                            Toast.makeText(this@FriendManageActivity, e.message ?: "生成好友码失败", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun showInviteResultDialog(code: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.friends_invite_result_title)
            .setMessage(getString(R.string.friends_invite_result_message, code))
            .setPositiveButton(R.string.friends_invite_copy) { _, _ ->
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("maimai_friend_code", code))
                Toast.makeText(this, getString(R.string.friends_invite_copied, code), Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton(R.string.friends_invite_share) { _, _ ->
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, getString(R.string.friends_invite_share_text, code))
                }
                startActivity(Intent.createChooser(intent, getString(R.string.friends_invite_share)))
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun showViewersDialog(source: FriendSource) {
        val grant = friendStore.getOwnerGrant(source) ?: return

        lifecycleScope.launch {
            try {
                val viewers = withLoading(R.string.friends_loading_viewers) {
                    withContext(Dispatchers.IO) {
                        relayClient.listOwnerViewers(relayBaseUrl, grant.ownerToken)
                    }
                }
                if (ownerReauthorizationRequired.remove(source)) renderOwnerCards()
                val sourceLabel = if (source == FriendSource.LXNS) "落雪" else "水鱼"
                if (viewers.isEmpty()) {
                    MaterialAlertDialogBuilder(this@FriendManageActivity)
                        .setTitle(getString(R.string.friends_viewers_dialog_title, sourceLabel))
                        .setMessage(R.string.friends_viewers_empty)
                        .setPositiveButton(android.R.string.ok, null)
                        .show()
                    return@launch
                }
                showViewerPickerDialog(source, sourceLabel, relayBaseUrl, grant.ownerToken, viewers)
            } catch (e: Exception) {
                if (isOwnerAuthorizationExpiredError(e)) {
                    handleOwnerAuthorizationExpired(source, grant.ownerToken)
                } else {
                    Toast.makeText(this@FriendManageActivity, e.message ?: "加载查看方列表失败", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun showViewerPickerDialog(
        source: FriendSource,
        sourceLabel: String,
        baseUrl: String,
        ownerToken: String,
        viewers: List<OwnerViewerItem>
    ) {
        val density = resources.displayMetrics.density
        val horizontalPadding = (20 * density).toInt()
        val topPadding = (12 * density).toInt()
        val bottomPadding = (4 * density).toInt()

        lateinit var listDialog: AlertDialog
        val recyclerView = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@FriendManageActivity)
            setPadding(horizontalPadding, topPadding, horizontalPadding, bottomPadding)
            clipToPadding = false
            adapter = OwnerViewerAdapter(viewers) { target ->
                val name = target.label.ifBlank { "未命名好友" }
                MaterialAlertDialogBuilder(this@FriendManageActivity)
                    .setTitle(R.string.friends_viewers_revoke)
                    .setMessage("撤销「$name」的查看权限？")
                    .setPositiveButton(R.string.friends_viewers_revoke) { _, _ ->
                        listDialog.dismiss()
                        lifecycleScope.launch {
                            try {
                                withLoading(R.string.friends_loading_revoke_viewer) {
                                    withContext(Dispatchers.IO) {
                                        relayClient.revokeViewer(baseUrl, ownerToken, target.id)
                                    }
                                }
                                Toast.makeText(
                                    this@FriendManageActivity,
                                    getString(R.string.friends_viewers_revoked, name),
                                    Toast.LENGTH_SHORT
                                ).show()
                                showViewersDialog(source)
                            } catch (e: Exception) {
                                if (isOwnerAuthorizationExpiredError(e)) {
                                    handleOwnerAuthorizationExpired(source, ownerToken)
                                } else {
                                    Toast.makeText(this@FriendManageActivity, e.message ?: "撤权失败", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }
                    .setNegativeButton(R.string.common_cancel, null)
                    .show()
            }
        }

        listDialog = MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.friends_viewers_dialog_title, sourceLabel))
            .setView(recyclerView)
            .setNegativeButton(R.string.common_cancel, null)
            .create()
        listDialog.show()
    }

    private inner class OwnerViewerAdapter(
        private val items: List<OwnerViewerItem>,
        private val onDeleteClick: (OwnerViewerItem) -> Unit
    ) : RecyclerView.Adapter<OwnerViewerAdapter.ViewHolder>() {

        inner class ViewHolder(val binding: ItemFriendViewerBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val binding = ItemFriendViewerBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
            return ViewHolder(binding)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val viewer = items[position]
            val name = viewer.label.ifBlank { "未命名好友" }
            val created = if (viewer.createdAt > 0L) dateFormatter.format(Date(viewer.createdAt)) else "-"
            val lastUsed = if (viewer.lastUsedAt > 0L) {
                dateFormatter.format(Date(viewer.lastUsedAt))
            } else {
                getString(R.string.friends_viewers_never_used)
            }
            with(holder.binding) {
                viewerNameTv.text = name
                viewerCreatedTv.text = getString(R.string.friends_viewers_created_at, created)
                viewerLastUsedTv.text = getString(R.string.friends_viewers_last_used_at, lastUsed)
                viewerDeleteBtn.setOnClickListener { onDeleteClick(viewer) }
            }
        }
    }

    private fun confirmUnbindOwner(source: FriendSource) {
        val grant = friendStore.getOwnerGrant(source) ?: return
        val sourceLabel = if (source == FriendSource.LXNS) "落雪" else "水鱼"
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.friends_unbind_title)
            .setMessage(getString(R.string.friends_unbind_message, ownerAccountName(grant).ifBlank { sourceLabel }))
            .setPositiveButton(R.string.friends_share_action_unbind) { _, _ ->
                lifecycleScope.launch {
                    try {
                        withLoading(R.string.friends_loading_unbind) {
                            withContext(Dispatchers.IO) {
                                relayClient.revokeOwnerGrant(relayBaseUrl, grant.ownerToken)
                            }
                        }
                    } catch (e: IOException) {
                        if (e is FriendRelayException && e.statusCode == 401 && e.errorCode == "invalid_owner_token") {
                            MaterialAlertDialogBuilder(this@FriendManageActivity)
                                .setTitle(R.string.friends_unbind_failed_title)
                                .setMessage(R.string.friends_unbind_reauthorize)
                                .setPositiveButton(R.string.friends_share_action_reauthorize) { _, _ ->
                                    startOwnerOAuth(source)
                                }
                                .setNegativeButton(R.string.common_cancel, null)
                                .show()
                        } else {
                            Toast.makeText(
                                this@FriendManageActivity,
                                R.string.friends_unbind_retry,
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        return@launch
                    }
                    if (!friendStore.removeOwnerGrant(source, grant.ownerToken)) return@launch
                    ownerReauthorizationRequired.remove(source)
                    renderAll()
                    Toast.makeText(
                        this@FriendManageActivity,
                        getString(R.string.friends_unbind_success, sourceLabel),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun showRedeemCodeDialog() {
        val input = EditText(this).apply {
            hint = getString(R.string.friends_redeem_hint)
            textSize = 15f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setSingleLine(true)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.friends_redeem_dialog_title)
            .setMessage(R.string.friends_redeem_dialog_message)
            .setView(wrapDialogInput(input))
            .setPositiveButton(R.string.friends_redeem_confirm) { _, _ ->
                val code = input.text?.toString()?.trim().orEmpty()
                if (code.isEmpty()) {
                    Toast.makeText(this, "请输入一次性好友码", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                lifecycleScope.launch {
                    try {
                        val saved = withLoading(R.string.friends_loading_redeem) {
                            withContext(Dispatchers.IO) {
                                val result = relayClient.redeemInviteCode(relayBaseUrl, code)
                                val source = result.friend.toFriendSource()
                                    ?: throw IOException("好友平台无效")
                                if (result.viewToken.isBlank()) throw IOException("好友查看凭证无效")
                                friendStore.upsert(
                                    FriendAccount(
                                        id = UUID.randomUUID().toString(),
                                        source = source,
                                        displayName = result.friend.displayName,
                                        identifier = result.friend.identifier,
                                        rating = result.friend.rating,
                                        recordCount = result.friend.recordCount,
                                        viewToken = result.viewToken,
                                        addedAtEpochMs = System.currentTimeMillis(),
                                        lastSyncedAtEpochMs = result.friend.syncedAt
                                    )
                                )
                            }
                        }
                        // Keep a successfully redeemed invite even when the first score sync fails.
                        renderAll()
                        refreshFriend(saved, firstSync = true)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Toast.makeText(this@FriendManageActivity, e.message ?: "添加好友失败", Toast.LENGTH_LONG).show()
                    }
                }
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun refreshFriend(friend: FriendAccount, firstSync: Boolean = false) {
        adapter.setBusy(friend.id, true)
        lifecycleScope.launch {
            try {
                val updated = withLoading(R.string.friends_loading_refresh) {
                    withContext(Dispatchers.IO) {
                        try {
                            val snapshot = relayClient.fetchFriendRecords(relayBaseUrl, friend.viewToken, force = true)
                            val catalogue = AppDataBase.getInstance().songWithChartDao().getFriendChartCatalog()
                            if (catalogue.isEmpty() && snapshot.rawRecords.isNotEmpty()) {
                                throw IOException(getString(R.string.friend_catalog_not_ready))
                            }
                            val scores = FriendCatalogMatcher(catalogue).map(snapshot.rawRecords)
                            friendStore.saveScoreSnapshot(friend, snapshot, scores)
                        } catch (e: FriendRelayException) {
                            if (e.errorCode in setOf(
                                    "viewer_revoked", "invalid_view_token", "upstream_revoked",
                                    "upstream_unauthorized", "upstream_forbidden"
                                )) {
                                friendStore.clearRevokedScores(friend)
                            }
                            throw e
                        }
                    }
                } ?: return@launch
                renderAll()
                val messageRes = if (firstSync) R.string.friends_redeem_success else R.string.friend_refresh_success
                Toast.makeText(
                    this@FriendManageActivity,
                    getString(messageRes, updated.effectiveDisplayName, updated.recordCount),
                    Toast.LENGTH_SHORT
                ).show()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                renderAll()
                // 限流时提示等待时长，之前成功同步的成绩仍可查看。
                val retryAfterSeconds = (e as? FriendRelayException)?.retryAfterSeconds
                val detail = if (retryAfterSeconds != null) {
                    getString(R.string.friend_score_retry_after, retryAfterSeconds)
                } else {
                    e.message ?: getString(R.string.friend_score_sync_error)
                }
                val message = if (firstSync) getString(R.string.friends_redeem_score_sync_failed, detail) else detail
                Toast.makeText(this@FriendManageActivity, message, Toast.LENGTH_LONG).show()
            } finally {
                adapter.setBusy(friend.id, false)
            }
        }
    }

    private fun confirmRemoveFriend(friend: FriendAccount) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.friend_remove_title)
            .setMessage(getString(R.string.friend_remove_message, friend.effectiveDisplayName))
            .setPositiveButton(R.string.friend_action_remove) { _, _ ->
                lifecycleScope.launch {
                    try {
                        val removed = withContext(Dispatchers.IO) { friendStore.remove(friend.id) }
                        if (!removed) return@launch
                        renderAll()
                        Toast.makeText(
                            this@FriendManageActivity,
                            getString(R.string.friend_removed, friend.effectiveDisplayName),
                            Toast.LENGTH_SHORT
                        ).show()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Toast.makeText(this@FriendManageActivity, e.message ?: getString(R.string.friend_score_sync_error), Toast.LENGTH_LONG).show()
                    }
                }
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun showLoading(message: String) {
        activeLoadingCount++
        binding.loadingMessageTv.text = message
        binding.loadingOverlay.visibility = View.VISIBLE
    }

    private fun hideLoading() {
        activeLoadingCount = (activeLoadingCount - 1).coerceAtLeast(0)
        if (activeLoadingCount == 0) {
            binding.loadingOverlay.visibility = View.GONE
        }
    }

    private suspend fun <T> withLoading(@StringRes messageRes: Int, block: suspend () -> T): T {
        showLoading(getString(messageRes))
        return try {
            block()
        } finally {
            hideLoading()
        }
    }

    private fun wrapDialogInput(input: EditText): LinearLayout {
        val horizontal = (20 * resources.displayMetrics.density).toInt()
        val vertical = (8 * resources.displayMetrics.density).toInt()
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(horizontal, vertical, horizontal, 0)
            addView(input)
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}

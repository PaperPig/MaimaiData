package com.paperpig.maimaidata.ui.maimaidxprober

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.MenuItem
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.ActivityFriendManageBinding
import com.paperpig.maimaidata.model.FriendAccount
import com.paperpig.maimaidata.model.FriendSource
import com.paperpig.maimaidata.model.OwnerShareGrant
import com.paperpig.maimaidata.network.friend.FriendRelayClient
import com.paperpig.maimaidata.network.friend.OwnerViewerItem
import com.paperpig.maimaidata.ui.BaseActivity
import com.paperpig.maimaidata.utils.FriendStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * 统一好友管理页（仅 OAuth 中继方案）：
 * - 作为被查看方 B：通过轻后端完成落雪 / 水鱼 OAuth 授权，生成 10 分钟一次性好友码，随时按人撤权或解绑
 * - 作为查看方 A：输入一次性好友码兑换专属只读 view_token，随时刷新 B 最新全曲成绩摘要
 */
class FriendManageActivity : BaseActivity<ActivityFriendManageBinding>() {

    private val friendStore by lazy { FriendStore.getInstance() }
    private val relayClient = FriendRelayClient.instance
    private val dateFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    private lateinit var adapter: FriendAdapter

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

    private fun setupViews() {
        binding.relayConfigBtn.setOnClickListener { showRelayConfigDialog() }

        binding.shareLxnsAuthBtn.setOnClickListener { startOwnerOAuth(FriendSource.LXNS) }
        binding.shareLxnsInviteBtn.setOnClickListener { showCreateInviteDialog(FriendSource.LXNS) }
        binding.shareLxnsViewersBtn.setOnClickListener { showViewersDialog(FriendSource.LXNS) }
        binding.shareLxnsUnbindBtn.setOnClickListener { confirmUnbindOwner(FriendSource.LXNS) }

        binding.shareDfAuthBtn.setOnClickListener { startOwnerOAuth(FriendSource.DIVING_FISH) }
        binding.shareDfInviteBtn.setOnClickListener { showCreateInviteDialog(FriendSource.DIVING_FISH) }
        binding.shareDfViewersBtn.setOnClickListener { showViewersDialog(FriendSource.DIVING_FISH) }
        binding.shareDfUnbindBtn.setOnClickListener { confirmUnbindOwner(FriendSource.DIVING_FISH) }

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

    private fun renderAll() {
        val relayUrl = friendStore.getRelayBaseUrl()
        binding.relayUrlTv.text = relayUrl.ifBlank { getString(R.string.friends_relay_unconfigured) }

        renderOwnerCard(
            source = FriendSource.LXNS,
            titleView = binding.shareLxnsTitleTv,
            statusView = binding.shareLxnsStatusTv,
            authBtn = binding.shareLxnsAuthBtn,
            inviteBtn = binding.shareLxnsInviteBtn,
            viewersBtn = binding.shareLxnsViewersBtn,
            unbindBtn = binding.shareLxnsUnbindBtn
        )
        renderOwnerCard(
            source = FriendSource.DIVING_FISH,
            titleView = binding.shareDfTitleTv,
            statusView = binding.shareDfStatusTv,
            authBtn = binding.shareDfAuthBtn,
            inviteBtn = binding.shareDfInviteBtn,
            viewersBtn = binding.shareDfViewersBtn,
            unbindBtn = binding.shareDfUnbindBtn
        )

        val list = friendStore.getAll()
        adapter.submitList(list)
        binding.friendsEmptyTv.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun renderOwnerCard(
        source: FriendSource,
        titleView: android.widget.TextView,
        statusView: android.widget.TextView,
        authBtn: View,
        inviteBtn: View,
        viewersBtn: View,
        unbindBtn: View
    ) {
        val grant = friendStore.getOwnerGrant(source)
        val baseTitle = getString(
            if (source == FriendSource.LXNS) R.string.friends_share_lxns_title
            else R.string.friends_share_df_title
        )
        if (grant == null) {
            titleView.text = baseTitle
            statusView.setText(R.string.friends_share_not_authorized)
            authBtn.visibility = View.VISIBLE
            inviteBtn.visibility = View.GONE
            viewersBtn.visibility = View.GONE
            unbindBtn.visibility = View.GONE
        } else {
            titleView.text = "$baseTitle · ${grant.effectiveDisplayName}"
            statusView.text = getString(
                R.string.friends_share_authorized_summary,
                grant.identifier.ifBlank { "-" },
                grant.rating,
                grant.recordCount
            )
            authBtn.visibility = View.GONE
            inviteBtn.visibility = View.VISIBLE
            viewersBtn.visibility = View.VISIBLE
            unbindBtn.visibility = View.VISIBLE
        }
    }

    private fun handleOAuthCallbackIntent(incomingIntent: Intent?) {
        val data = incomingIntent?.data ?: return
        if (data.scheme != "maimaidata" || data.host != "friend-oauth") return
        // 消费后清理 data，避免配置变更重复触发
        incomingIntent.data = null

        val error = data.getQueryParameter("error")?.takeIf { it.isNotBlank() }
        if (error != null) {
            Toast.makeText(this, getString(R.string.friends_share_auth_failed, error), Toast.LENGTH_LONG).show()
            return
        }

        val source = FriendSource.fromWireKey(data.getQueryParameter("provider")) ?: return
        val ownerToken = data.getQueryParameter("owner_token")?.trim().orEmpty()
        if (ownerToken.isEmpty()) return

        val displayName = data.getQueryParameter("display_name").orEmpty()
        val identifier = data.getQueryParameter("identifier").orEmpty()
        val rating = data.getQueryParameter("rating")?.toIntOrNull() ?: 0
        val recordCount = data.getQueryParameter("record_count")?.toIntOrNull() ?: 0

        val grant = OwnerShareGrant(
            source = source,
            ownerToken = ownerToken,
            displayName = displayName,
            identifier = identifier,
            rating = rating,
            recordCount = recordCount,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        friendStore.saveOwnerGrant(grant)
        renderAll()

        val sourceLabel = if (source == FriendSource.LXNS) "落雪" else "水鱼"
        Toast.makeText(
            this,
            getString(R.string.friends_share_auth_success, sourceLabel, grant.effectiveDisplayName),
            Toast.LENGTH_LONG
        ).show()
    }

    private fun ensureRelayUrlOrPrompt(): String? {
        val url = friendStore.getRelayBaseUrl()
        if (url.isNotEmpty()) return url
        showRelayConfigDialog()
        return null
    }

    private fun showRelayConfigDialog() {
        val input = EditText(this).apply {
            hint = getString(R.string.friends_relay_dialog_hint)
            setText(friendStore.getRelayBaseUrl())
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine(true)
        }
        val container = wrapDialogInput(input)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.friends_relay_dialog_title)
            .setView(container)
            .setPositiveButton(R.string.friend_save_action) { _, _ ->
                try {
                    friendStore.setRelayBaseUrl(input.text?.toString().orEmpty())
                    renderAll()
                    Toast.makeText(this, R.string.friends_relay_saved, Toast.LENGTH_SHORT).show()
                } catch (e: IllegalArgumentException) {
                    Toast.makeText(this, e.message, Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun startOwnerOAuth(source: FriendSource) {
        val baseUrl = ensureRelayUrlOrPrompt() ?: return
        val startUrl = try {
            relayClient.buildOAuthStartUrl(baseUrl, source)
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
        val baseUrl = ensureRelayUrlOrPrompt() ?: return
        val grant = friendStore.getOwnerGrant(source) ?: return

        val input = EditText(this).apply {
            hint = getString(R.string.friends_invite_label_hint)
            setSingleLine(true)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.friends_invite_dialog_title)
            .setView(wrapDialogInput(input))
            .setPositiveButton(R.string.friends_invite_generate) { _, _ ->
                val label = input.text?.toString()?.trim().orEmpty()
                lifecycleScope.launch {
                    try {
                        val invite = withContext(Dispatchers.IO) {
                            relayClient.createInviteCode(baseUrl, grant.ownerToken, label)
                        }
                        showInviteResultDialog(invite.code)
                    } catch (e: Exception) {
                        Toast.makeText(this@FriendManageActivity, e.message ?: "生成好友码失败", Toast.LENGTH_LONG).show()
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
        val baseUrl = ensureRelayUrlOrPrompt() ?: return
        val grant = friendStore.getOwnerGrant(source) ?: return

        lifecycleScope.launch {
            try {
                val viewers = withContext(Dispatchers.IO) {
                    relayClient.listOwnerViewers(baseUrl, grant.ownerToken)
                }
                val sourceLabel = if (source == FriendSource.LXNS) "落雪" else "水鱼"
                if (viewers.isEmpty()) {
                    MaterialAlertDialogBuilder(this@FriendManageActivity)
                        .setTitle(getString(R.string.friends_viewers_dialog_title, sourceLabel))
                        .setMessage(R.string.friends_viewers_empty)
                        .setPositiveButton(android.R.string.ok, null)
                        .show()
                    return@launch
                }
                showViewerPickerDialog(source, sourceLabel, baseUrl, grant.ownerToken, viewers)
            } catch (e: Exception) {
                Toast.makeText(this@FriendManageActivity, e.message ?: "加载查看方列表失败", Toast.LENGTH_LONG).show()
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
        val labels = viewers.map { v ->
            val name = v.label.ifBlank { "未命名好友" }
            val created = if (v.createdAt > 0L) dateFormatter.format(Date(v.createdAt)) else "-"
            val lastUsed = if (v.lastUsedAt > 0L) {
                dateFormatter.format(Date(v.lastUsedAt))
            } else {
                getString(R.string.friends_viewers_never_used)
            }
            "$name（${getString(R.string.friends_viewers_item_summary, created, lastUsed)}）"
        }.toTypedArray()

        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.friends_viewers_dialog_title, sourceLabel))
            .setItems(labels) { _, which ->
                val target = viewers[which]
                val name = target.label.ifBlank { "未命名好友" }
                MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.friends_viewers_revoke)
                    .setMessage("撤销「$name」的查看权限？")
                    .setPositiveButton(R.string.friends_viewers_revoke) { _, _ ->
                        lifecycleScope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    relayClient.revokeViewer(baseUrl, ownerToken, target.id)
                                }
                                Toast.makeText(
                                    this@FriendManageActivity,
                                    getString(R.string.friends_viewers_revoked, name),
                                    Toast.LENGTH_SHORT
                                ).show()
                                showViewersDialog(source)
                            } catch (e: Exception) {
                                Toast.makeText(this@FriendManageActivity, e.message ?: "撤权失败", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                    .setNegativeButton(R.string.common_cancel, null)
                    .show()
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun confirmUnbindOwner(source: FriendSource) {
        val grant = friendStore.getOwnerGrant(source) ?: return
        val sourceLabel = if (source == FriendSource.LXNS) "落雪" else "水鱼"
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.friends_unbind_title)
            .setMessage(getString(R.string.friends_unbind_message, grant.effectiveDisplayName))
            .setPositiveButton(R.string.friends_share_action_unbind) { _, _ ->
                val baseUrl = friendStore.getRelayBaseUrl()
                lifecycleScope.launch {
                    if (baseUrl.isNotEmpty()) {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                relayClient.revokeOwnerGrant(baseUrl, grant.ownerToken)
                            }
                        }
                    }
                    friendStore.removeOwnerGrant(source)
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
        val baseUrl = ensureRelayUrlOrPrompt() ?: return
        val input = EditText(this).apply {
            hint = getString(R.string.friends_redeem_hint)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setSingleLine(true)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.friends_redeem_dialog_title)
            .setView(wrapDialogInput(input))
            .setPositiveButton(R.string.friends_redeem_confirm) { _, _ ->
                val code = input.text?.toString()?.trim().orEmpty()
                if (code.isEmpty()) {
                    Toast.makeText(this, R.string.friends_redeem_hint, Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                lifecycleScope.launch {
                    try {
                        val result = withContext(Dispatchers.IO) {
                            relayClient.redeemInviteCode(baseUrl, code)
                        }
                        val source = result.friend.toFriendSource() ?: FriendSource.LXNS
                        val now = System.currentTimeMillis()
                        val saved = friendStore.upsert(
                            FriendAccount(
                                id = UUID.randomUUID().toString(),
                                source = source,
                                displayName = result.friend.displayName,
                                identifier = result.friend.identifier,
                                rating = result.friend.rating,
                                recordCount = result.friend.recordCount,
                                viewToken = result.viewToken,
                                addedAtEpochMs = now,
                                lastSyncedAtEpochMs = if (result.friend.syncedAt > 0L) result.friend.syncedAt else now
                            )
                        )
                        renderAll()
                        Toast.makeText(
                            this@FriendManageActivity,
                            getString(R.string.friends_redeem_success, saved.effectiveDisplayName, saved.recordCount),
                            Toast.LENGTH_LONG
                        ).show()
                    } catch (e: Exception) {
                        Toast.makeText(this@FriendManageActivity, e.message ?: "兑换好友码失败", Toast.LENGTH_LONG).show()
                    }
                }
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun refreshFriend(friend: FriendAccount) {
        val baseUrl = ensureRelayUrlOrPrompt() ?: return
        adapter.setBusy(friend.id, true)
        lifecycleScope.launch {
            try {
                val summary = withContext(Dispatchers.IO) {
                    relayClient.fetchFriendSummary(baseUrl, friend.viewToken, force = true)
                }
                val updated = friendStore.upsert(
                    friend.copy(
                        displayName = summary.displayName.ifBlank { friend.displayName },
                        identifier = summary.identifier.ifBlank { friend.identifier },
                        rating = summary.rating,
                        recordCount = summary.recordCount,
                        lastSyncedAtEpochMs = if (summary.syncedAt > 0L) summary.syncedAt else System.currentTimeMillis()
                    )
                )
                renderAll()
                Toast.makeText(
                    this@FriendManageActivity,
                    getString(R.string.friend_refresh_success, updated.effectiveDisplayName, updated.recordCount),
                    Toast.LENGTH_SHORT
                ).show()
            } catch (e: Exception) {
                Toast.makeText(
                    this@FriendManageActivity,
                    e.message ?: "刷新好友摘要失败",
                    Toast.LENGTH_LONG
                ).show()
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
                friendStore.remove(friend.id)
                renderAll()
                Toast.makeText(
                    this,
                    getString(R.string.friend_removed, friend.effectiveDisplayName),
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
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

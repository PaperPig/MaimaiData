package com.paperpig.maimaidata.shared.friend

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class FriendManageCoordinator(
    private val store: FriendManageStore,
    private val relay: FriendRelayGateway,
    private val timeFormatter: FriendTimeFormatter,
    private val nowEpochMs: () -> Long,
    private val generateId: () -> String
) {
    private val ownerReauthorizationRequired = mutableSetOf<SharedFriendSource>()
    private val busyFriendIds = mutableSetOf<String>()
    private val loadingStack = mutableListOf<FriendLoadingKind>()

    private val _uiState = MutableStateFlow(FriendManageUiState())
    val uiState: StateFlow<FriendManageUiState> = _uiState.asStateFlow()

    init {
        refreshUi()
    }

    fun refreshUi() {
        val ownerCards = listOf(
            buildOwnerCard(SharedFriendSource.DIVING_FISH),
            buildOwnerCard(SharedFriendSource.LXNS)
        )
        val friends = store.getAllFriends().map { friend ->
            FriendCardState(
                friend = friend,
                formattedLastSync = if (friend.scoreSyncedAtEpochMs > 0L) {
                    timeFormatter.formatTimestamp(friend.scoreSyncedAtEpochMs)
                } else {
                    "-"
                },
                isBusy = friend.id in busyFriendIds
            )
        }
        _uiState.update { state ->
            state.copy(
                ownerCards = ownerCards,
                friends = friends,
                loading = loadingStack.lastOrNull()
            )
        }
    }

    private fun buildOwnerCard(source: SharedFriendSource): OwnerShareCardState {
        val grant = store.getOwnerGrant(source)
        return OwnerShareCardState(
            source = source,
            grant = grant,
            isReauthorizationRequired = grant != null && source in ownerReauthorizationRequired,
            accountPrimary = grant?.let { FriendManageRules.ownerAccountPrimaryValue(it) }.orEmpty(),
            accountDetail = grant?.let { FriendManageRules.ownerAccountDetailValue(it) }.orEmpty()
        )
    }

    fun formatViewerTimestamp(epochMs: Long): String =
        if (epochMs > 0L) timeFormatter.formatTimestamp(epochMs) else "-"

    fun dismissDialog() {
        _uiState.update { it.copy(activeDialog = null) }
    }

    fun handleOAuthCallback(
        scope: CoroutineScope,
        scheme: String?,
        host: String?,
        queryParams: Map<String, String?>,
        onConsumed: () -> Unit,
        onEffect: (FriendManageEffect) -> Unit
    ) {
        when (val parsed = FriendManageRules.parseOAuthCallback(scheme, host, queryParams)) {
            OAuthCallbackParseResult.Ignored -> Unit

            is OAuthCallbackParseResult.AuthError -> {
                onConsumed()
                onEffect(FriendManageEffect.ShowMessage(FriendManageMessage.OwnerAuthFailed(parsed.message)))
            }

            OAuthCallbackParseResult.Invalid -> {
                onConsumed()
            }

            is OAuthCallbackParseResult.Authorized -> {
                val originalGrant = store.getOwnerGrant(parsed.source)
                if (originalGrant != null) {
                    verifyReauthorizedOwner(scope, originalGrant, parsed.ownerToken, onConsumed, onEffect)
                } else {
                    onConsumed()
                    val grant = SharedOwnerShareGrant(
                        source = parsed.source,
                        ownerToken = parsed.ownerToken,
                        displayName = parsed.displayName,
                        identifier = parsed.identifier,
                        rating = parsed.rating,
                        recordCount = parsed.recordCount,
                        updatedAtEpochMs = nowEpochMs()
                    )
                    store.saveOwnerGrant(grant)
                    onOwnerAuthorizationSuccess(grant, onEffect)
                }
            }
        }
    }

    private fun verifyReauthorizedOwner(
        scope: CoroutineScope,
        originalGrant: SharedOwnerShareGrant,
        ownerToken: String,
        onConsumed: () -> Unit,
        onEffect: (FriendManageEffect) -> Unit
    ) {
        scope.launch {
            val result = withLoading(FriendLoadingKind.VERIFY_OWNER) {
                relay.fetchOwnerProfile(ownerToken)
            }
            onConsumed()
            val profile = (result as? RelayCallResult.Success)?.value
            val provider = profile?.source
            if (profile == null || provider == null) {
                onEffect(FriendManageEffect.ShowMessage(FriendManageMessage.VerifyOwnerFailed))
                return@launch
            }
            val replacement = SharedOwnerShareGrant(
                source = provider,
                ownerToken = ownerToken,
                displayName = profile.displayName,
                identifier = profile.identifier,
                rating = profile.rating,
                recordCount = profile.recordCount,
                updatedAtEpochMs = nowEpochMs()
            )
            when (store.replaceReauthorizedOwnerGrant(originalGrant, replacement)) {
                SharedOwnerReauthResult.SAVED -> onOwnerAuthorizationSuccess(replacement, onEffect)
                SharedOwnerReauthResult.ACCOUNT_MISMATCH -> {
                    _uiState.update {
                        it.copy(
                            activeDialog = FriendManageDialog.WrongOwnerAccount(
                                expectedIdentifier = originalGrant.identifier,
                                actualIdentifier = replacement.identifier
                            )
                        )
                    }
                }

                SharedOwnerReauthResult.ACCOUNT_UNVERIFIED -> {
                    onEffect(FriendManageEffect.ShowMessage(FriendManageMessage.OwnerIdentifierMissing))
                }

                SharedOwnerReauthResult.ORIGINAL_GRANT_CHANGED -> Unit
            }
        }
    }

    private fun onOwnerAuthorizationSuccess(
        grant: SharedOwnerShareGrant,
        onEffect: (FriendManageEffect) -> Unit
    ) {
        ownerReauthorizationRequired.remove(grant.source)
        refreshUi()
        onEffect(FriendManageEffect.ShowMessage(FriendManageMessage.OwnerAuthSuccess(grant.source)))
    }

    fun requestOwnerOAuth(
        source: SharedFriendSource,
        onEffect: (FriendManageEffect) -> Unit
    ) {
        if (store.isOAuthNoticeDismissed()) {
            startOwnerOAuthDirect(source, onEffect)
            return
        }
        _uiState.update {
            it.copy(activeDialog = FriendManageDialog.OAuthNotice(source = source))
        }
    }

    fun toggleOAuthNoticeDontShowAgain(checked: Boolean) {
        _uiState.update { state ->
            val current = state.activeDialog
            if (current is FriendManageDialog.OAuthNotice) {
                state.copy(activeDialog = current.copy(dontShowAgain = checked))
            } else {
                state
            }
        }
    }

    fun confirmOAuthNotice(onEffect: (FriendManageEffect) -> Unit) {
        val current = _uiState.value.activeDialog as? FriendManageDialog.OAuthNotice ?: return
        _uiState.update { it.copy(activeDialog = null) }
        if (current.dontShowAgain) {
            store.setOAuthNoticeDismissed(true)
        }
        startOwnerOAuthDirect(current.source, onEffect)
    }

    fun startOwnerOAuthDirect(
        source: SharedFriendSource,
        onEffect: (FriendManageEffect) -> Unit
    ) {
        when (val result = relay.buildOAuthStartUrl(source)) {
            is RelayCallResult.Success -> onEffect(FriendManageEffect.OpenUrl(result.value))
            is RelayCallResult.Failure -> onEffect(
                FriendManageEffect.ShowMessage(FriendManageMessage.RawError(result.error.message))
            )
        }
    }

    fun onOwnerPrimaryAction(
        source: SharedFriendSource,
        onEffect: (FriendManageEffect) -> Unit
    ) {
        val grant = store.getOwnerGrant(source)
        if (grant == null || source in ownerReauthorizationRequired) {
            requestOwnerOAuth(source, onEffect)
        } else {
            openCreateInvite(source)
        }
    }

    fun openCreateInvite(source: SharedFriendSource) {
        if (store.getOwnerGrant(source) == null) return
        _uiState.update {
            it.copy(activeDialog = FriendManageDialog.CreateInvite(source = source))
        }
    }

    fun updateInviteLabel(value: String) {
        val sanitized = value.take(FriendManageRules.INVITE_LABEL_MAX_LENGTH)
        _uiState.update { state ->
            val current = state.activeDialog
            if (current is FriendManageDialog.CreateInvite) {
                state.copy(activeDialog = current.copy(label = sanitized))
            } else {
                state
            }
        }
    }

    fun submitCreateInvite(
        scope: CoroutineScope,
        onEffect: (FriendManageEffect) -> Unit
    ) {
        val dialog = _uiState.value.activeDialog as? FriendManageDialog.CreateInvite ?: return
        val grant = store.getOwnerGrant(dialog.source) ?: run {
            dismissDialog()
            return
        }
        val label = FriendManageRules.sanitizeInviteLabel(dialog.label)
        dismissDialog()

        scope.launch {
            val result = withLoading(FriendLoadingKind.CREATE_INVITE) {
                relay.createInviteCode(grant.ownerToken, label)
            }
            when (result) {
                is RelayCallResult.Success -> {
                    if (ownerReauthorizationRequired.remove(dialog.source)) refreshUi()
                    _uiState.update {
                        it.copy(activeDialog = FriendManageDialog.InviteResult(code = result.value))
                    }
                }

                is RelayCallResult.Failure -> {
                    if (FriendManageRules.isOwnerAuthorizationExpiredError(
                            result.error.statusCode,
                            result.error.errorCode
                        )
                    ) {
                        handleOwnerAuthorizationExpired(dialog.source, grant.ownerToken)
                    } else {
                        onEffect(
                            FriendManageEffect.ShowMessage(
                                FriendManageMessage.CreateInviteFailed(result.error.message)
                            )
                        )
                    }
                }
            }
        }
    }

    fun copyInviteCode(code: String, onEffect: (FriendManageEffect) -> Unit) {
        dismissDialog()
        onEffect(FriendManageEffect.CopyInviteCode(code))
    }

    fun shareInviteCode(code: String, onEffect: (FriendManageEffect) -> Unit) {
        dismissDialog()
        onEffect(FriendManageEffect.ShareInviteCode(code))
    }

    fun openViewers(
        scope: CoroutineScope,
        source: SharedFriendSource,
        onEffect: (FriendManageEffect) -> Unit
    ) {
        val grant = store.getOwnerGrant(source) ?: return
        scope.launch {
            val result = withLoading(FriendLoadingKind.VIEWERS) {
                relay.listOwnerViewers(grant.ownerToken)
            }
            when (result) {
                is RelayCallResult.Success -> {
                    if (ownerReauthorizationRequired.remove(source)) refreshUi()
                    val viewers = result.value
                    _uiState.update {
                        it.copy(
                            activeDialog = if (viewers.isEmpty()) {
                                FriendManageDialog.ViewersEmpty(source)
                            } else {
                                FriendManageDialog.ViewersList(
                                    source = source,
                                    ownerToken = grant.ownerToken,
                                    viewers = viewers
                                )
                            }
                        )
                    }
                }

                is RelayCallResult.Failure -> {
                    if (FriendManageRules.isOwnerAuthorizationExpiredError(
                            result.error.statusCode,
                            result.error.errorCode
                        )
                    ) {
                        handleOwnerAuthorizationExpired(source, grant.ownerToken)
                    } else {
                        onEffect(
                            FriendManageEffect.ShowMessage(
                                FriendManageMessage.LoadViewersFailed(result.error.message)
                            )
                        )
                    }
                }
            }
        }
    }

    fun requestRevokeViewer(target: SharedOwnerViewer) {
        _uiState.update { state ->
            val listDialog = state.activeDialog as? FriendManageDialog.ViewersList ?: return@update state
            state.copy(
                activeDialog = FriendManageDialog.ConfirmRevokeViewer(
                    source = listDialog.source,
                    ownerToken = listDialog.ownerToken,
                    viewers = listDialog.viewers,
                    target = target
                )
            )
        }
    }

    fun cancelRevokeViewer() {
        _uiState.update { state ->
            val confirm = state.activeDialog as? FriendManageDialog.ConfirmRevokeViewer
                ?: return@update state
            state.copy(
                activeDialog = FriendManageDialog.ViewersList(
                    source = confirm.source,
                    ownerToken = confirm.ownerToken,
                    viewers = confirm.viewers
                )
            )
        }
    }

    fun confirmRevokeViewer(
        scope: CoroutineScope,
        onEffect: (FriendManageEffect) -> Unit
    ) {
        val confirm = _uiState.value.activeDialog as? FriendManageDialog.ConfirmRevokeViewer ?: return
        val name = FriendManageRules.viewerDisplayName(confirm.target.label)
        dismissDialog()

        scope.launch {
            val result = withLoading(FriendLoadingKind.REVOKE_VIEWER) {
                relay.revokeViewer(confirm.ownerToken, confirm.target.id)
            }
            when (result) {
                is RelayCallResult.Success -> {
                    onEffect(FriendManageEffect.ShowMessage(FriendManageMessage.ViewerRevoked(name)))
                    openViewers(scope, confirm.source, onEffect)
                }

                is RelayCallResult.Failure -> {
                    if (FriendManageRules.isOwnerAuthorizationExpiredError(
                            result.error.statusCode,
                            result.error.errorCode
                        )
                    ) {
                        handleOwnerAuthorizationExpired(confirm.source, confirm.ownerToken)
                    } else {
                        onEffect(
                            FriendManageEffect.ShowMessage(
                                FriendManageMessage.RevokeViewerFailed(result.error.message)
                            )
                        )
                    }
                }
            }
        }
    }

    fun requestUnbindOwner(source: SharedFriendSource) {
        val grant = store.getOwnerGrant(source) ?: return
        val accountLabel = FriendManageRules.ownerAccountPrimaryValue(grant)
            .ifBlank { source.displayLabel }
        _uiState.update {
            it.copy(
                activeDialog = FriendManageDialog.ConfirmUnbindOwner(
                    source = source,
                    accountLabel = accountLabel
                )
            )
        }
    }

    fun confirmUnbindOwner(
        scope: CoroutineScope,
        onEffect: (FriendManageEffect) -> Unit
    ) {
        val confirm = _uiState.value.activeDialog as? FriendManageDialog.ConfirmUnbindOwner ?: return
        val grant = store.getOwnerGrant(confirm.source) ?: run {
            dismissDialog()
            return
        }
        dismissDialog()

        scope.launch {
            val result = withLoading(FriendLoadingKind.UNBIND) {
                relay.revokeOwnerGrant(grant.ownerToken)
            }
            when (result) {
                is RelayCallResult.Failure -> {
                    if (FriendManageRules.isInvalidOwnerTokenForUnbind(
                            result.error.statusCode,
                            result.error.errorCode
                        )
                    ) {
                        _uiState.update {
                            it.copy(
                                activeDialog = FriendManageDialog.UnbindFailedReauthorize(confirm.source)
                            )
                        }
                    } else {
                        onEffect(FriendManageEffect.ShowMessage(FriendManageMessage.UnbindRetry))
                    }
                }

                is RelayCallResult.Success -> {
                    if (!store.removeOwnerGrant(confirm.source, grant.ownerToken)) return@launch
                    ownerReauthorizationRequired.remove(confirm.source)
                    refreshUi()
                    onEffect(
                        FriendManageEffect.ShowMessage(
                            FriendManageMessage.UnbindSuccess(confirm.source)
                        )
                    )
                }
            }
        }
    }

    fun openRedeemCode() {
        _uiState.update { it.copy(activeDialog = FriendManageDialog.RedeemCode()) }
    }

    fun updateRedeemCode(value: String) {
        _uiState.update { state ->
            val current = state.activeDialog
            if (current is FriendManageDialog.RedeemCode) {
                state.copy(activeDialog = current.copy(code = value))
            } else {
                state
            }
        }
    }

    fun submitRedeemCode(
        scope: CoroutineScope,
        onEffect: (FriendManageEffect) -> Unit
    ) {
        val dialog = _uiState.value.activeDialog as? FriendManageDialog.RedeemCode ?: return
        val code = dialog.code.trim()
        if (code.isEmpty()) {
            onEffect(FriendManageEffect.ShowMessage(FriendManageMessage.MissingInviteCodeInput))
            return
        }
        dismissDialog()

        scope.launch {
            val redeemResult = withLoading(FriendLoadingKind.REDEEM) {
                relay.redeemInviteCode(code)
            }
            when (redeemResult) {
                is RelayCallResult.Failure -> {
                    onEffect(
                        FriendManageEffect.ShowMessage(
                            FriendManageMessage.RedeemFailed(redeemResult.error.message)
                        )
                    )
                }

                is RelayCallResult.Success -> {
                    val data = redeemResult.value
                    val source = data.source
                    if (source == null) {
                        onEffect(
                            FriendManageEffect.ShowMessage(
                                FriendManageMessage.RedeemFailed("好友平台无效")
                            )
                        )
                        return@launch
                    }
                    if (data.viewToken.isBlank()) {
                        onEffect(
                            FriendManageEffect.ShowMessage(
                                FriendManageMessage.RedeemFailed("好友查看凭证无效")
                            )
                        )
                        return@launch
                    }
                    val saved = store.upsertFriend(
                        SharedFriendAccount(
                            id = generateId(),
                            source = source,
                            displayName = data.displayName,
                            identifier = data.identifier,
                            rating = data.rating,
                            recordCount = data.recordCount,
                            viewToken = data.viewToken,
                            addedAtEpochMs = nowEpochMs(),
                            lastSyncedAtEpochMs = data.syncedAt
                        )
                    )
                    // 兑换成功后即使首次同步失败也保留已添加的好友。
                    refreshUi()
                    refreshFriend(scope, saved, firstSync = true, onEffect = onEffect)
                }
            }
        }
    }

    fun refreshFriend(
        scope: CoroutineScope,
        friend: SharedFriendAccount,
        firstSync: Boolean = false,
        onEffect: (FriendManageEffect) -> Unit
    ) {
        busyFriendIds.add(friend.id)
        refreshUi()
        scope.launch {
            try {
                val result = withLoading(FriendLoadingKind.REFRESH) {
                    relay.refreshFriendScores(friend)
                }
                when (result) {
                    is FriendRefreshResult.Updated -> {
                        refreshUi()
                        val msg = if (firstSync) {
                            FriendManageMessage.RedeemSuccess(
                                name = result.friend.effectiveDisplayName,
                                recordCount = result.friend.recordCount
                            )
                        } else {
                            FriendManageMessage.RefreshSuccess(
                                name = result.friend.effectiveDisplayName,
                                recordCount = result.friend.recordCount
                            )
                        }
                        onEffect(FriendManageEffect.ShowMessage(msg))
                    }

                    FriendRefreshResult.Skipped -> refreshUi()

                    is FriendRefreshResult.Failed -> {
                        refreshUi()
                        val msg = if (firstSync) {
                            FriendManageMessage.RedeemScoreSyncFailed(
                                detail = result.error.message,
                                retryAfterSeconds = result.error.retryAfterSeconds
                            )
                        } else {
                            FriendManageMessage.RefreshFailed(
                                detail = result.error.message,
                                retryAfterSeconds = result.error.retryAfterSeconds
                            )
                        }
                        onEffect(FriendManageEffect.ShowMessage(msg))
                    }
                }
            } finally {
                busyFriendIds.remove(friend.id)
                refreshUi()
            }
        }
    }

    fun requestRemoveFriend(friend: SharedFriendAccount) {
        _uiState.update { it.copy(activeDialog = FriendManageDialog.ConfirmRemoveFriend(friend)) }
    }

    fun confirmRemoveFriend(
        scope: CoroutineScope,
        onEffect: (FriendManageEffect) -> Unit
    ) {
        val confirm = _uiState.value.activeDialog as? FriendManageDialog.ConfirmRemoveFriend ?: return
        dismissDialog()
        scope.launch {
            try {
                val removed = store.removeFriend(confirm.friend.id)
                if (!removed) return@launch
                refreshUi()
                onEffect(
                    FriendManageEffect.ShowMessage(
                        FriendManageMessage.FriendRemoved(confirm.friend.effectiveDisplayName)
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                onEffect(
                    FriendManageEffect.ShowMessage(
                        FriendManageMessage.RemoveFriendFailed(e.message)
                    )
                )
            }
        }
    }

    private fun handleOwnerAuthorizationExpired(source: SharedFriendSource, ownerToken: String) {
        if (store.getOwnerGrant(source)?.ownerToken != ownerToken) return
        ownerReauthorizationRequired.add(source)
        refreshUi()
        _uiState.update {
            it.copy(activeDialog = FriendManageDialog.OwnerAuthExpired(source))
        }
    }

    private suspend fun <T> withLoading(kind: FriendLoadingKind, block: suspend () -> T): T {
        loadingStack.add(kind)
        _uiState.update { it.copy(loading = loadingStack.lastOrNull()) }
        return try {
            block()
        } finally {
            val idx = loadingStack.lastIndexOf(kind)
            if (idx >= 0) {
                loadingStack.removeAt(idx)
            }
            _uiState.update { it.copy(loading = loadingStack.lastOrNull()) }
        }
    }
}

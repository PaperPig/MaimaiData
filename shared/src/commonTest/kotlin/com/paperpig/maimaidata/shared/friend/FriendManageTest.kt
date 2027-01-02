package com.paperpig.maimaidata.shared.friend

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class FriendManageTest {

    // ================= 规则测试 =================

    @Test
    fun parseOAuthCallback_handlesIgnoredErrorInvalidAndAuthorized() {
        assertEquals(
            OAuthCallbackParseResult.Ignored,
            FriendManageRules.parseOAuthCallback("https", "friend-oauth", emptyMap())
        )
        assertEquals(
            OAuthCallbackParseResult.Ignored,
            FriendManageRules.parseOAuthCallback("maimaidata", "other", emptyMap())
        )
        assertEquals(
            OAuthCallbackParseResult.AuthError("access_denied"),
            FriendManageRules.parseOAuthCallback(
                "maimaidata",
                "friend-oauth",
                mapOf("error" to "access_denied")
            )
        )
        assertEquals(
            OAuthCallbackParseResult.Invalid,
            FriendManageRules.parseOAuthCallback(
                "maimaidata",
                "friend-oauth",
                mapOf("provider" to "unknown", "owner_token" to "tok")
            )
        )
        assertEquals(
            OAuthCallbackParseResult.Invalid,
            FriendManageRules.parseOAuthCallback(
                "maimaidata",
                "friend-oauth",
                mapOf("provider" to "lxns", "owner_token" to "   ")
            )
        )
        assertEquals(
            OAuthCallbackParseResult.Authorized(
                source = SharedFriendSource.LXNS,
                ownerToken = "tok-123",
                displayName = "Alice",
                identifier = "123456",
                rating = 15200,
                recordCount = 120
            ),
            FriendManageRules.parseOAuthCallback(
                "maimaidata",
                "friend-oauth",
                mapOf(
                    "provider" to "lxns",
                    "owner_token" to " tok-123 ",
                    "display_name" to "Alice",
                    "identifier" to "123456",
                    "rating" to "15200",
                    "record_count" to "120"
                )
            )
        )
    }

    @Test
    fun errorPredicatesAndFormattingRules() {
        assertTrue(FriendManageRules.isOwnerAuthorizationExpiredError(401, "invalid_owner_token"))
        assertTrue(FriendManageRules.isOwnerAuthorizationExpiredError(401, "upstream_revoked"))
        assertTrue(FriendManageRules.isOwnerAuthorizationExpiredError(401, "upstream_unauthorized"))
        assertFalse(FriendManageRules.isOwnerAuthorizationExpiredError(403, "invalid_owner_token"))
        assertFalse(FriendManageRules.isOwnerAuthorizationExpiredError(401, "other"))

        assertTrue(FriendManageRules.isInvalidOwnerTokenForUnbind(401, "invalid_owner_token"))
        assertFalse(FriendManageRules.isInvalidOwnerTokenForUnbind(401, "upstream_revoked"))

        assertTrue(FriendManageRules.isViewerScoreRevokedError("viewer_revoked"))
        assertTrue(FriendManageRules.isViewerScoreRevokedError("upstream_forbidden"))
        assertFalse(FriendManageRules.isViewerScoreRevokedError("upstream_rate_limited"))
        assertFalse(FriendManageRules.isViewerScoreRevokedError(null))

        assertEquals(
            "https://maimai-oauth.pppg.site",
            FriendManageRules.normalizeRelayBaseUrl(" https://maimai-oauth.pppg.site/ ")
        )
        assertEquals("", FriendManageRules.normalizeRelayBaseUrl("ftp://example.com"))
        assertEquals("", FriendManageRules.normalizeRelayBaseUrl("   "))

        assertEquals(
            "一次性好友码无效、已使用或已过期（10分钟有效），请让好友重新生成",
            FriendManageRules.mapRelayErrorMessage(404, "invalid_or_expired_code", null)
        )
        assertEquals(
            "请求轻后端失败（HTTP 500）",
            FriendManageRules.mapRelayErrorMessage(500, "unknown_code", null)
        )

        val dfGrant = SharedOwnerShareGrant(SharedFriendSource.DIVING_FISH, "t", "dfNick", "dfUser")
        assertEquals("dfUser", FriendManageRules.ownerAccountPrimaryValue(dfGrant))
        assertEquals("dfNick", FriendManageRules.ownerAccountDetailValue(dfGrant))

        val lxnsGrant = SharedOwnerShareGrant(SharedFriendSource.LXNS, "t", "lxnsName", "12345")
        assertEquals("lxnsName", FriendManageRules.ownerAccountPrimaryValue(lxnsGrant))
        assertEquals("12345", FriendManageRules.ownerAccountDetailValue(lxnsGrant))

        assertEquals(32, FriendManageRules.sanitizeInviteLabel("  " + "a".repeat(40)).length)
        assertEquals("未命名好友", FriendManageRules.viewerDisplayName("   "))
    }

    // ================= 协调器测试 =================

    @Test
    fun oauthNotice_respectsDontShowAgainPreference() {
        val store = FakeFriendStore()
        val relay = FakeFriendRelay()
        val coordinator = createCoordinator(store, relay)
        val effects = mutableListOf<FriendManageEffect>()

        coordinator.requestOwnerOAuth(SharedFriendSource.LXNS) { effects.add(it) }
        val notice = assertIs<FriendManageDialog.OAuthNotice>(coordinator.uiState.value.activeDialog)
        assertEquals(SharedFriendSource.LXNS, notice.source)
        assertFalse(notice.dontShowAgain)

        coordinator.toggleOAuthNoticeDontShowAgain(true)
        coordinator.confirmOAuthNotice { effects.add(it) }
        assertTrue(store.isOAuthNoticeDismissed())
        assertEquals(
            listOf<FriendManageEffect>(FriendManageEffect.OpenUrl("https://relay/oauth/start/lxns")),
            effects
        )

        effects.clear()
        coordinator.requestOwnerOAuth(SharedFriendSource.DIVING_FISH) { effects.add(it) }
        assertNull(coordinator.uiState.value.activeDialog)
        assertEquals(
            listOf<FriendManageEffect>(FriendManageEffect.OpenUrl("https://relay/oauth/start/diving_fish")),
            effects
        )
    }

    @Test
    fun handleOAuthCallback_firstBindAndReauthorizationPaths() = runTest {
        val store = FakeFriendStore()
        val relay = FakeFriendRelay()
        val coordinator = createCoordinator(store, relay)
        val effects = mutableListOf<FriendManageEffect>()
        var consumedCount = 0

        // 首次绑定立即 consume 并保存
        coordinator.handleOAuthCallback(
            scope = this,
            scheme = "maimaidata",
            host = "friend-oauth",
            queryParams = mapOf(
                "provider" to "lxns",
                "owner_token" to "tok-1",
                "display_name" to "Player1",
                "identifier" to "1001"
            ),
            onConsumed = { consumedCount++ },
            onEffect = { effects.add(it) }
        )
        assertEquals(1, consumedCount)
        assertEquals("tok-1", store.getOwnerGrant(SharedFriendSource.LXNS)?.ownerToken)
        assertEquals(
            FriendManageEffect.ShowMessage(FriendManageMessage.OwnerAuthSuccess(SharedFriendSource.LXNS)),
            effects.last()
        )

        // 重授权：账号不一致时弹窗且保留原凭证
        relay.fetchOwnerProfileHandler = {
            RelayCallResult.Success(SharedOwnerProfile(SharedFriendSource.LXNS, "Other", "9999", 0, 0))
        }
        coordinator.handleOAuthCallback(
            scope = this,
            scheme = "maimaidata",
            host = "friend-oauth",
            queryParams = mapOf("provider" to "lxns", "owner_token" to "tok-wrong"),
            onConsumed = { consumedCount++ },
            onEffect = { effects.add(it) }
        )
        advanceUntilIdle()
        assertEquals(2, consumedCount)
        assertEquals("tok-1", store.getOwnerGrant(SharedFriendSource.LXNS)?.ownerToken)
        assertEquals(
            FriendManageDialog.WrongOwnerAccount("1001", "9999"),
            coordinator.uiState.value.activeDialog
        )

        // 重授权：同账号成功更新凭证
        relay.fetchOwnerProfileHandler = {
            RelayCallResult.Success(SharedOwnerProfile(SharedFriendSource.LXNS, "Player1New", "1001", 15000, 50))
        }
        coordinator.handleOAuthCallback(
            scope = this,
            scheme = "maimaidata",
            host = "friend-oauth",
            queryParams = mapOf("provider" to "lxns", "owner_token" to "tok-2"),
            onConsumed = { consumedCount++ },
            onEffect = { effects.add(it) }
        )
        advanceUntilIdle()
        assertEquals("tok-2", store.getOwnerGrant(SharedFriendSource.LXNS)?.ownerToken)
        assertEquals("Player1New", store.getOwnerGrant(SharedFriendSource.LXNS)?.displayName)

        // 重授权：网络失败保留原凭证并提示
        val failDeferred = CompletableDeferred<RelayCallResult<SharedOwnerProfile>>()
        relay.fetchOwnerProfileHandler = { failDeferred.await() }
        coordinator.handleOAuthCallback(
            scope = this,
            scheme = "maimaidata",
            host = "friend-oauth",
            queryParams = mapOf("provider" to "lxns", "owner_token" to "tok-net-fail"),
            onConsumed = { consumedCount++ },
            onEffect = { effects.add(it) }
        )
        runCurrent()
        // 异步核对期间不应提前 clear intent
        assertEquals(3, consumedCount)
        failDeferred.complete(RelayCallResult.Failure(RelayErrorInfo(0, null, "offline")))
        advanceUntilIdle()
        assertEquals(4, consumedCount)
        assertEquals("tok-2", store.getOwnerGrant(SharedFriendSource.LXNS)?.ownerToken)
        assertEquals(
            FriendManageEffect.ShowMessage(FriendManageMessage.VerifyOwnerFailed),
            effects.last()
        )
    }

    @Test
    fun createInvite_expiredTurnsIntoReauthDialogAndMarksCard() = runTest {
        val store = FakeFriendStore()
        store.saveOwnerGrant(SharedOwnerShareGrant(SharedFriendSource.DIVING_FISH, "owner-tok", "df", "user1"))
        val relay = FakeFriendRelay()
        relay.createInviteHandler = { _, _ ->
            RelayCallResult.Failure(RelayErrorInfo(401, "invalid_owner_token", "expired"))
        }
        val coordinator = createCoordinator(store, relay)
        val effects = mutableListOf<FriendManageEffect>()

        coordinator.openCreateInvite(SharedFriendSource.DIVING_FISH)
        coordinator.updateInviteLabel("  友人A  ")
        coordinator.submitCreateInvite(this) { effects.add(it) }
        advanceUntilIdle()

        assertEquals(
            FriendManageDialog.OwnerAuthExpired(SharedFriendSource.DIVING_FISH),
            coordinator.uiState.value.activeDialog
        )
        val dfCard = coordinator.uiState.value.ownerCards.first { it.source == SharedFriendSource.DIVING_FISH }
        assertTrue(dfCard.isReauthorizationRequired)

        // 成功后清除过期标记并显示结果弹窗
        relay.createInviteHandler = { _, _ -> RelayCallResult.Success("MAI-1234-56") }
        coordinator.openCreateInvite(SharedFriendSource.DIVING_FISH)
        coordinator.submitCreateInvite(this) { effects.add(it) }
        advanceUntilIdle()

        assertEquals(
            FriendManageDialog.InviteResult("MAI-1234-56"),
            coordinator.uiState.value.activeDialog
        )
        assertFalse(
            coordinator.uiState.value.ownerCards
                .first { it.source == SharedFriendSource.DIVING_FISH }
                .isReauthorizationRequired
        )
    }

    @Test
    fun viewers_emptyAndRevokeReloadsList() = runTest {
        val store = FakeFriendStore()
        store.saveOwnerGrant(SharedOwnerShareGrant(SharedFriendSource.LXNS, "lx-tok", "Alice", "123"))
        val relay = FakeFriendRelay()
        val viewer = SharedOwnerViewer("v1", "友人B", 100L, 200L)
        relay.listViewersHandler = { RelayCallResult.Success(listOf(viewer)) }
        relay.revokeViewerHandler = { _, _ -> RelayCallResult.Success(Unit) }

        val coordinator = createCoordinator(store, relay)
        val effects = mutableListOf<FriendManageEffect>()

        coordinator.openViewers(this, SharedFriendSource.LXNS) { effects.add(it) }
        advanceUntilIdle()
        val listDialog = assertIs<FriendManageDialog.ViewersList>(coordinator.uiState.value.activeDialog)
        assertEquals(listOf(viewer), listDialog.viewers)

        coordinator.requestRevokeViewer(viewer)
        assertIs<FriendManageDialog.ConfirmRevokeViewer>(coordinator.uiState.value.activeDialog)

        relay.listViewersHandler = { RelayCallResult.Success(emptyList()) }
        coordinator.confirmRevokeViewer(this) { effects.add(it) }
        advanceUntilIdle()

        assertEquals(
            FriendManageDialog.ViewersEmpty(SharedFriendSource.LXNS),
            coordinator.uiState.value.activeDialog
        )
        assertTrue(
            effects.contains(FriendManageEffect.ShowMessage(FriendManageMessage.ViewerRevoked("友人B")))
        )
    }

    @Test
    fun unbindOwner_handlesInvalidTokenRetryAndSuccess() = runTest {
        val store = FakeFriendStore()
        store.saveOwnerGrant(SharedOwnerShareGrant(SharedFriendSource.LXNS, "lx-tok", "Alice", "123"))
        val relay = FakeFriendRelay()
        val coordinator = createCoordinator(store, relay)
        val effects = mutableListOf<FriendManageEffect>()

        // 401 invalid_owner_token 弹出重授权引导
        relay.revokeOwnerHandler = {
            RelayCallResult.Failure(RelayErrorInfo(401, "invalid_owner_token", "expired"))
        }
        coordinator.requestUnbindOwner(SharedFriendSource.LXNS)
        coordinator.confirmUnbindOwner(this) { effects.add(it) }
        advanceUntilIdle()
        assertEquals(
            FriendManageDialog.UnbindFailedReauthorize(SharedFriendSource.LXNS),
            coordinator.uiState.value.activeDialog
        )
        assertTrue(store.getOwnerGrant(SharedFriendSource.LXNS) != null)

        // 普通错误保留本地凭证
        relay.revokeOwnerHandler = {
            RelayCallResult.Failure(RelayErrorInfo(500, "server_error", "boom"))
        }
        coordinator.requestUnbindOwner(SharedFriendSource.LXNS)
        coordinator.confirmUnbindOwner(this) { effects.add(it) }
        advanceUntilIdle()
        assertTrue(store.getOwnerGrant(SharedFriendSource.LXNS) != null)
        assertEquals(
            FriendManageEffect.ShowMessage(FriendManageMessage.UnbindRetry),
            effects.last()
        )

        // 成功解绑移除本地凭证
        relay.revokeOwnerHandler = { RelayCallResult.Success(Unit) }
        coordinator.requestUnbindOwner(SharedFriendSource.LXNS)
        coordinator.confirmUnbindOwner(this) { effects.add(it) }
        advanceUntilIdle()
        assertNull(store.getOwnerGrant(SharedFriendSource.LXNS))
        assertEquals(
            FriendManageEffect.ShowMessage(FriendManageMessage.UnbindSuccess(SharedFriendSource.LXNS)),
            effects.last()
        )
    }

    @Test
    fun redeemAndRefresh_keepsFriendOnFirstSyncFailureAndReportsRetryAfter() = runTest {
        val store = FakeFriendStore()
        val relay = FakeFriendRelay()
        val syncDeferred = CompletableDeferred<FriendRefreshResult>()
        relay.redeemHandler = {
            RelayCallResult.Success(
                SharedRedeemResult("vt-1", SharedFriendSource.LXNS, "Bob", "555", 15000, 0, 100L)
            )
        }
        relay.refreshHandler = { syncDeferred.await() }
        val coordinator = createCoordinator(store, relay)
        val effects = mutableListOf<FriendManageEffect>()

        coordinator.openRedeemCode()
        coordinator.updateRedeemCode("   ")
        coordinator.submitRedeemCode(this) { effects.add(it) }
        assertEquals(
            FriendManageEffect.ShowMessage(FriendManageMessage.MissingInviteCodeInput),
            effects.last()
        )

        coordinator.updateRedeemCode("MAI-7X9K-2P")
        coordinator.submitRedeemCode(this) { effects.add(it) }
        runCurrent()
        assertEquals(1, coordinator.uiState.value.friends.size)
        assertTrue(coordinator.uiState.value.friends.first().isBusy)
        assertEquals(FriendLoadingKind.REFRESH, coordinator.uiState.value.loading)

        syncDeferred.complete(
            FriendRefreshResult.Failed(RelayErrorInfo(429, "records_refresh_cooldown", "wait", retryAfterSeconds = 45))
        )
        advanceUntilIdle()

        assertEquals(1, coordinator.uiState.value.friends.size)
        assertFalse(coordinator.uiState.value.friends.first().isBusy)
        assertNull(coordinator.uiState.value.loading)
        assertEquals(
            FriendManageEffect.ShowMessage(FriendManageMessage.RedeemScoreSyncFailed("wait", 45)),
            effects.last()
        )

        // 移除好友
        val friend = coordinator.uiState.value.friends.first().friend
        coordinator.requestRemoveFriend(friend)
        coordinator.confirmRemoveFriend(this) { effects.add(it) }
        advanceUntilIdle()
        assertTrue(coordinator.uiState.value.friends.isEmpty())
        assertEquals(
            FriendManageEffect.ShowMessage(FriendManageMessage.FriendRemoved("Bob")),
            effects.last()
        )
    }

    private fun createCoordinator(store: FakeFriendStore, relay: FakeFriendRelay): FriendManageCoordinator {
        var nextId = 1
        return FriendManageCoordinator(
            store = store,
            relay = relay,
            timeFormatter = object : FriendTimeFormatter {
                override fun formatTimestamp(epochMs: Long): String = "T$epochMs"
            },
            nowEpochMs = { 1000L },
            generateId = { "id-${nextId++}" }
        )
    }

    private class FakeFriendStore : FriendManageStore {
        private val friends = mutableListOf<SharedFriendAccount>()
        private val owners = mutableMapOf<SharedFriendSource, SharedOwnerShareGrant>()
        private var noticeDismissed = false

        override fun getAllFriends(): List<SharedFriendAccount> = friends.toList()

        override fun upsertFriend(friend: SharedFriendAccount): SharedFriendAccount {
            friends.removeAll { it.id == friend.id }
            friends.add(friend)
            return friend
        }

        override suspend fun removeFriend(friendId: String): Boolean =
            friends.removeAll { it.id == friendId }

        override fun getOwnerGrant(source: SharedFriendSource): SharedOwnerShareGrant? = owners[source]

        override fun saveOwnerGrant(grant: SharedOwnerShareGrant) {
            owners[grant.source] = grant
        }

        override fun replaceReauthorizedOwnerGrant(
            original: SharedOwnerShareGrant,
            replacement: SharedOwnerShareGrant
        ): SharedOwnerReauthResult {
            val current = owners[original.source]
            if (current == null || current.ownerToken != original.ownerToken) {
                return SharedOwnerReauthResult.ORIGINAL_GRANT_CHANGED
            }
            if (current.identifier.isBlank() || replacement.identifier.isBlank()) {
                return SharedOwnerReauthResult.ACCOUNT_UNVERIFIED
            }
            if (current.source != replacement.source || current.identifier != replacement.identifier) {
                return SharedOwnerReauthResult.ACCOUNT_MISMATCH
            }
            owners[replacement.source] = replacement
            return SharedOwnerReauthResult.SAVED
        }

        override fun removeOwnerGrant(source: SharedFriendSource, ownerToken: String): Boolean {
            val current = owners[source] ?: return false
            if (current.ownerToken != ownerToken) return false
            owners.remove(source)
            return true
        }

        override fun isOAuthNoticeDismissed(): Boolean = noticeDismissed

        override fun setOAuthNoticeDismissed(dismissed: Boolean) {
            noticeDismissed = dismissed
        }
    }

    private class FakeFriendRelay : FriendRelayGateway {
        var fetchOwnerProfileHandler: suspend (String) -> RelayCallResult<SharedOwnerProfile> = {
            RelayCallResult.Failure(RelayErrorInfo(500, null, "unset"))
        }
        var createInviteHandler: suspend (String, String) -> RelayCallResult<String> = { _, _ ->
            RelayCallResult.Failure(RelayErrorInfo(500, null, "unset"))
        }
        var listViewersHandler: suspend (String) -> RelayCallResult<List<SharedOwnerViewer>> = {
            RelayCallResult.Success(emptyList())
        }
        var revokeViewerHandler: suspend (String, String) -> RelayCallResult<Unit> = { _, _ ->
            RelayCallResult.Success(Unit)
        }
        var revokeOwnerHandler: suspend (String) -> RelayCallResult<Unit> = {
            RelayCallResult.Success(Unit)
        }
        var redeemHandler: suspend (String) -> RelayCallResult<SharedRedeemResult> = {
            RelayCallResult.Failure(RelayErrorInfo(500, null, "unset"))
        }
        var refreshHandler: suspend (SharedFriendAccount) -> FriendRefreshResult = {
            FriendRefreshResult.Skipped
        }

        override fun buildOAuthStartUrl(source: SharedFriendSource): RelayCallResult<String> =
            RelayCallResult.Success("https://relay/oauth/start/${source.wireKey}")

        override suspend fun fetchOwnerProfile(ownerToken: String) = fetchOwnerProfileHandler(ownerToken)
        override suspend fun createInviteCode(ownerToken: String, label: String) = createInviteHandler(ownerToken, label)
        override suspend fun listOwnerViewers(ownerToken: String) = listViewersHandler(ownerToken)
        override suspend fun revokeViewer(ownerToken: String, viewerId: String) = revokeViewerHandler(ownerToken, viewerId)
        override suspend fun revokeOwnerGrant(ownerToken: String) = revokeOwnerHandler(ownerToken)
        override suspend fun redeemInviteCode(code: String) = redeemHandler(code)
        override suspend fun refreshFriendScores(friend: SharedFriendAccount) = refreshHandler(friend)
    }
}

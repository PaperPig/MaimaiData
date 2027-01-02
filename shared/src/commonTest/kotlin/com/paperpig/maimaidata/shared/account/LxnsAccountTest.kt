package com.paperpig.maimaidata.shared.account

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LxnsAccountTest {

    // ================= 规则测试 =================

    @Test
    fun tokenRules_normalizeValidateAndHasBound() {
        assertEquals("abc", LxnsAccountRules.normalizeToken("  abc \n"))
        assertEquals(LxnsTokenValidation.EMPTY_TOKEN, LxnsAccountRules.validateToken("   "))
        assertEquals(LxnsTokenValidation.VALID, LxnsAccountRules.validateToken(" token-1 "))
        assertFalse(LxnsAccountRules.hasBoundAccount("  "))
        assertTrue(LxnsAccountRules.hasBoundAccount(" token "))
    }

    @Test
    fun displayNameAndSummary_fallbackToFriendCodeWhenBlank() {
        assertEquals("玩家A", LxnsAccountRules.displayNameForBoundAccount("玩家A", 12345L))
        assertEquals("12345", LxnsAccountRules.displayNameForBoundAccount("   ", 12345L))

        val account = LxnsBoundAccount("tok", 999L, "", 15000)
        assertEquals("999（Rating 15000）", LxnsAccountRules.formatBoundSummary(account))

        val named = LxnsBoundAccount("tok", 999L, "TestPlayer", 15234)
        assertEquals("TestPlayer（Rating 15234）", LxnsAccountRules.formatBoundSummary(named))
    }

    @Test
    fun shouldRefreshAfterUpload_checksTargetAndToken() {
        assertTrue(LxnsAccountRules.shouldRefreshAfterUpload(true, " tok "))
        assertFalse(LxnsAccountRules.shouldRefreshAfterUpload(false, "tok"))
        assertFalse(LxnsAccountRules.shouldRefreshAfterUpload(true, "   "))
    }

    @Test
    fun createPendingSyncAccount_normalizesTokenAndDefaults() {
        val pending = LxnsAccountRules.createPendingSyncAccount("  tok-123  ")
        assertEquals(
            LxnsBoundAccount(
                userToken = "tok-123",
                friendCode = 0L,
                playerName = LxnsAccountRules.PENDING_SYNC_PLAYER_NAME,
                rating = 0
            ),
            pending
        )
    }

    @Test
    fun buildApiErrorMessage_coversAllStatusCodes() {
        assertEquals(
            "落雪个人 API 密钥无效或已过期（401）: bad token",
            LxnsAccountRules.buildApiErrorMessage(401, "bad token")
        )
        assertEquals(
            "落雪个人 API 密钥无效或已过期（401）",
            LxnsAccountRules.buildApiErrorMessage(401, "  ")
        )
        assertEquals(
            "落雪个人 API 权限拒绝（403）: forbidden",
            LxnsAccountRules.buildApiErrorMessage(403, "forbidden")
        )
        assertEquals(
            "未找到落雪玩家档案（404: player not found）：请先在落雪网页同步一次数据",
            LxnsAccountRules.buildApiErrorMessage(404, "player not found")
        )
        assertEquals(
            "落雪接口返回 404（Not Found）：该接口可能未对个人 API 开放或尚未建档",
            LxnsAccountRules.buildApiErrorMessage(404, null)
        )
        assertEquals(
            "落雪接口返回 404（missing endpoint）：该接口可能未对个人 API 开放或尚未建档",
            LxnsAccountRules.buildApiErrorMessage(404, "missing endpoint")
        )
        assertEquals(
            "落雪接口请求过于频繁（429），请稍后再试",
            LxnsAccountRules.buildApiErrorMessage(429, "slow down")
        )
        assertEquals(
            "请求参数或 HTML 格式有误（400）: bad html",
            LxnsAccountRules.buildApiErrorMessage(400, "bad html")
        )
        assertEquals(
            "落雪接口请求失败（HTTP 502）: gateway",
            LxnsAccountRules.buildApiErrorMessage(502, "gateway")
        )
    }

    // ================= 状态协调器测试 =================

    @Test
    fun open_loadsEmptyOrExistingAccountState() {
        val store = FakeLxnsAccountStore()
        val coordinator = LxnsBindCoordinator(store, FakeLxnsAccountClient())

        coordinator.open()
        assertTrue(coordinator.uiState.value.isVisible)
        assertEquals("", coordinator.uiState.value.tokenInput)
        assertFalse(coordinator.uiState.value.hasBoundAccount)
        assertFalse(coordinator.uiState.value.isTokenVisible)
        assertNull(coordinator.uiState.value.error)

        store.saveAccount(LxnsBoundAccount("saved-tok", 42L, "Alice", 14500))
        coordinator.toggleTokenVisibility()
        coordinator.open()
        assertTrue(coordinator.uiState.value.isVisible)
        assertEquals("saved-tok", coordinator.uiState.value.tokenInput)
        assertTrue(coordinator.uiState.value.hasBoundAccount)
        assertFalse(coordinator.uiState.value.isTokenVisible)
        assertNull(coordinator.uiState.value.error)
    }

    @Test
    fun submitBind_blankTokenShowsValidationErrorAndClearsOnInput() = runTest {
        val store = FakeLxnsAccountStore()
        val client = FakeLxnsAccountClient()
        val coordinator = LxnsBindCoordinator(store, client)

        coordinator.open()
        coordinator.onTokenInputChange("   ")
        var boundCalled = false
        coordinator.submitBind(
            scope = this,
            onBound = { boundCalled = true },
            onMessage = {}
        )
        assertEquals(LxnsBindError.InvalidTokenInput, coordinator.uiState.value.error)
        assertFalse(coordinator.uiState.value.isBinding)
        assertFalse(boundCalled)
        assertEquals(0, client.calls)

        coordinator.onTokenInputChange("a")
        assertNull(coordinator.uiState.value.error)
    }

    @Test
    fun submitBind_successSavesNormalizedTokenAndClosesSheet() = runTest {
        val store = FakeLxnsAccountStore()
        val client = FakeLxnsAccountClient {
            LxnsPlayerLookupResult.Success(LxnsPlayerSummary("Bob", 15600, 777L))
        }
        val coordinator = LxnsBindCoordinator(store, client)
        val messages = mutableListOf<LxnsAccountMessage>()
        var boundCount = 0

        coordinator.open()
        coordinator.onTokenInputChange("  tok-bob  ")
        coordinator.submitBind(
            scope = this,
            onBound = { boundCount++ },
            onMessage = { messages.add(it) }
        )
        advanceUntilIdle()

        assertEquals(listOf("tok-bob"), client.tokens)
        assertEquals(
            LxnsBoundAccount("tok-bob", 777L, "Bob", 15600),
            store.getAccount()
        )
        assertFalse(coordinator.uiState.value.isVisible)
        assertTrue(coordinator.uiState.value.hasBoundAccount)
        assertEquals("tok-bob", coordinator.uiState.value.tokenInput)
        assertFalse(coordinator.uiState.value.isBinding)
        assertEquals(listOf<LxnsAccountMessage>(LxnsAccountMessage.BindSuccess("Bob", 15600)), messages)
        assertEquals(1, boundCount)
    }

    @Test
    fun submitBind_playerNotFoundSavesPendingSyncAccount() = runTest {
        val store = FakeLxnsAccountStore()
        val client = FakeLxnsAccountClient { LxnsPlayerLookupResult.PlayerNotFound }
        val coordinator = LxnsBindCoordinator(store, client)
        val messages = mutableListOf<LxnsAccountMessage>()
        var boundCount = 0

        coordinator.open()
        coordinator.onTokenInputChange("  tok-new  ")
        coordinator.submitBind(
            scope = this,
            onBound = { boundCount++ },
            onMessage = { messages.add(it) }
        )
        advanceUntilIdle()

        assertEquals(
            LxnsAccountRules.createPendingSyncAccount("tok-new"),
            store.getAccount()
        )
        assertFalse(coordinator.uiState.value.isVisible)
        assertTrue(coordinator.uiState.value.hasBoundAccount)
        assertEquals(listOf<LxnsAccountMessage>(LxnsAccountMessage.BindPendingSync), messages)
        assertEquals(1, boundCount)
    }

    @Test
    fun submitBind_errorAndBlankMessagePreserveExistingAccount() = runTest {
        val existing = LxnsBoundAccount("old-tok", 11L, "OldPlayer", 12000)
        val store = FakeLxnsAccountStore(existing)
        var response: LxnsPlayerLookupResult = LxnsPlayerLookupResult.Error("无效密钥")
        val client = FakeLxnsAccountClient { response }
        val coordinator = LxnsBindCoordinator(store, client)
        var boundCount = 0

        coordinator.open()
        coordinator.onTokenInputChange("bad-tok")
        coordinator.submitBind(this, onBound = { boundCount++ }, onMessage = {})
        advanceUntilIdle()

        assertTrue(coordinator.uiState.value.isVisible)
        assertFalse(coordinator.uiState.value.isBinding)
        assertEquals(LxnsBindError.Message("无效密钥"), coordinator.uiState.value.error)
        assertEquals(existing, store.getAccount())
        assertEquals(0, boundCount)

        response = LxnsPlayerLookupResult.Error("   ")
        coordinator.submitBind(this, onBound = { boundCount++ }, onMessage = {})
        advanceUntilIdle()
        assertEquals(LxnsBindError.GenericBindFailure, coordinator.uiState.value.error)
        assertEquals(existing, store.getAccount())
    }

    @Test
    fun submitBind_thrownExceptionMapsToErrorMessage() = runTest {
        val store = FakeLxnsAccountStore()
        val client = FakeLxnsAccountClient { throw IllegalStateException("network down") }
        val coordinator = LxnsBindCoordinator(store, client)

        coordinator.open()
        coordinator.onTokenInputChange("tok")
        coordinator.submitBind(this, onBound = {}, onMessage = {})
        advanceUntilIdle()

        assertEquals(LxnsBindError.Message("network down"), coordinator.uiState.value.error)
        assertFalse(coordinator.uiState.value.isBinding)
        assertNull(store.getAccount())
    }

    @Test
    fun dismissWhileBindingCancelsRequestAndIgnoresStaleResult() = runTest {
        val deferred = CompletableDeferred<LxnsPlayerLookupResult>()
        val store = FakeLxnsAccountStore()
        val client = object : LxnsAccountClient {
            override suspend fun fetchPlayer(userToken: String): LxnsPlayerLookupResult = deferred.await()
        }
        val coordinator = LxnsBindCoordinator(store, client)
        var boundCount = 0

        coordinator.open()
        coordinator.onTokenInputChange("slow-tok")
        coordinator.submitBind(this, onBound = { boundCount++ }, onMessage = {})
        runCurrent()
        assertTrue(coordinator.uiState.value.isBinding)

        coordinator.dismiss()
        assertFalse(coordinator.uiState.value.isVisible)
        assertFalse(coordinator.uiState.value.isBinding)

        deferred.complete(LxnsPlayerLookupResult.Success(LxnsPlayerSummary("Late", 16000, 1L)))
        advanceUntilIdle()

        assertNull(store.getAccount())
        assertEquals(0, boundCount)
    }

    @Test
    fun unbind_clearsAccountAndIsIgnoredWhileBinding() = runTest {
        val deferred = CompletableDeferred<LxnsPlayerLookupResult>()
        val store = FakeLxnsAccountStore(LxnsBoundAccount("tok", 1L, "Alice", 14000))
        val client = object : LxnsAccountClient {
            override suspend fun fetchPlayer(userToken: String): LxnsPlayerLookupResult = deferred.await()
        }
        val coordinator = LxnsBindCoordinator(store, client)
        val messages = mutableListOf<LxnsAccountMessage>()
        var unboundCount = 0

        coordinator.open()
        coordinator.submitBind(this, onBound = {}, onMessage = {})
        runCurrent()
        assertTrue(coordinator.uiState.value.isBinding)

        // 绑定请求进行中禁止解绑
        coordinator.unbind(onUnbound = { unboundCount++ }, onMessage = { messages.add(it) })
        assertEquals(0, unboundCount)
        assertTrue(store.getAccount() != null)

        // 完成后或取消后允许解绑
        coordinator.cancelActiveRequests()
        assertFalse(coordinator.uiState.value.isBinding)
        assertTrue(coordinator.uiState.value.isVisible)

        coordinator.unbind(onUnbound = { unboundCount++ }, onMessage = { messages.add(it) })
        assertNull(store.getAccount())
        assertFalse(coordinator.uiState.value.isVisible)
        assertFalse(coordinator.uiState.value.hasBoundAccount)
        assertEquals("", coordinator.uiState.value.tokenInput)
        assertEquals(listOf<LxnsAccountMessage>(LxnsAccountMessage.UnbindSuccess), messages)
        assertEquals(1, unboundCount)
    }

    @Test
    fun refreshBoundPlayerSilently_updatesOnlyWhenTokenMatches() = runTest {
        val store = FakeLxnsAccountStore(LxnsBoundAccount("tok-a", 1L, "Old", 10000))
        val deferred = CompletableDeferred<LxnsPlayerLookupResult>()
        val client = object : LxnsAccountClient {
            override suspend fun fetchPlayer(userToken: String): LxnsPlayerLookupResult = deferred.await()
        }
        val coordinator = LxnsBindCoordinator(store, client)
        var updatedCount = 0

        // 目标不包含落雪时不发起请求
        coordinator.refreshBoundPlayerSilently(this, includesLxnsTarget = false) { updatedCount++ }
        runCurrent()
        assertFalse(deferred.isCompleted)

        // 正常刷新并更新
        coordinator.refreshBoundPlayerSilently(this, includesLxnsTarget = true) { updatedCount++ }
        runCurrent()
        deferred.complete(LxnsPlayerLookupResult.Success(LxnsPlayerSummary("New", 15000, 99L)))
        advanceUntilIdle()
        assertEquals(LxnsBoundAccount("tok-a", 99L, "New", 15000), store.getAccount())
        assertEquals(1, updatedCount)

        // token 变更后丢弃过期刷新结果
        val secondDeferred = CompletableDeferred<LxnsPlayerLookupResult>()
        val secondClient = object : LxnsAccountClient {
            override suspend fun fetchPlayer(userToken: String): LxnsPlayerLookupResult = secondDeferred.await()
        }
        val secondCoordinator = LxnsBindCoordinator(store, secondClient)
        var secondUpdated = 0
        secondCoordinator.refreshBoundPlayerSilently(this, includesLxnsTarget = true) { secondUpdated++ }
        runCurrent()
        store.saveAccount(LxnsBoundAccount("tok-b", 2L, "Other", 12345))
        secondDeferred.complete(LxnsPlayerLookupResult.Success(LxnsPlayerSummary("Stale", 9999, 1L)))
        advanceUntilIdle()
        assertEquals(LxnsBoundAccount("tok-b", 2L, "Other", 12345), store.getAccount())
        assertEquals(0, secondUpdated)
    }

    @Test
    fun savedState_roundTripsAllErrorTypesAndFormState() {
        val store = FakeLxnsAccountStore(LxnsBoundAccount("saved", 1L, "Alice", 14000))
        val client = FakeLxnsAccountClient()

        val errors = listOf(
            null,
            LxnsBindError.InvalidTokenInput,
            LxnsBindError.GenericBindFailure,
            LxnsBindError.Message("服务端 401")
        )
        errors.forEach { expectedError ->
            val saved = when (expectedError) {
                null -> LxnsBindSavedState(true, "draft", true, null, null)
                LxnsBindError.InvalidTokenInput -> LxnsBindSavedState(true, "draft", true, "invalid_input", null)
                LxnsBindError.GenericBindFailure -> LxnsBindSavedState(true, "draft", true, "generic", null)
                is LxnsBindError.Message -> LxnsBindSavedState(true, "draft", true, "message", expectedError.text)
            }
            val coordinator = LxnsBindCoordinator(store, client, saved)
            val state = coordinator.uiState.value
            assertTrue(state.isVisible)
            assertEquals("draft", state.tokenInput)
            assertTrue(state.isTokenVisible)
            assertTrue(state.hasBoundAccount)
            assertFalse(state.isBinding)
            assertEquals(expectedError, state.error)
            assertEquals(saved, coordinator.exportSavedState())
        }
    }

    private class FakeLxnsAccountStore(
        private var account: LxnsBoundAccount? = null
    ) : LxnsAccountStore {
        override fun getAccount(): LxnsBoundAccount? = account
        override fun saveAccount(account: LxnsBoundAccount) {
            this.account = account
        }

        override fun clearAccount() {
            account = null
        }
    }

    private class FakeLxnsAccountClient(
        private val handler: suspend (String) -> LxnsPlayerLookupResult = {
            LxnsPlayerLookupResult.Error("unexpected")
        }
    ) : LxnsAccountClient {
        var calls = 0
        val tokens = mutableListOf<String>()

        override suspend fun fetchPlayer(userToken: String): LxnsPlayerLookupResult {
            calls++
            tokens.add(userToken)
            return handler(userToken)
        }
    }
}

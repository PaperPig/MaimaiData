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
class DivingFishAccountTest {

    // ================= 规则测试 =================

    @Test
    fun buildManagedAccounts_emptyReturnsEmpty() {
        assertEquals(
            emptyList(),
            DivingFishAccountRules.buildManagedAccounts("", emptyList())
        )
    }

    @Test
    fun buildManagedAccounts_currentFirstAndDeduplicated() {
        val result = DivingFishAccountRules.buildManagedAccounts(
            currentUsername = "active",
            savedAccounts = listOf(
                DivingFishCredentials("other1", "p1"),
                DivingFishCredentials("active", "p-active-old"),
                DivingFishCredentials("   ", "p-blank"),
                DivingFishCredentials("other1", "p1-dup"),
                DivingFishCredentials("other2", "p2")
            )
        )
        assertEquals(
            listOf(
                ManagedDivingFishAccount("active", isCurrent = true),
                ManagedDivingFishAccount("other1", isCurrent = false),
                ManagedDivingFishAccount("other2", isCurrent = false)
            ),
            result
        )
    }

    @Test
    fun buildManagedAccounts_legacyMissingHistoryStillListsCurrent() {
        val result = DivingFishAccountRules.buildManagedAccounts(
            currentUsername = "legacy-active",
            savedAccounts = emptyList()
        )
        assertEquals(
            listOf(ManagedDivingFishAccount("legacy-active", isCurrent = true)),
            result
        )
    }

    @Test
    fun resolvePassword_prefersCurrentAndHandlesMissing() {
        val saved = listOf(
            DivingFishCredentials("active", "old-pwd"),
            DivingFishCredentials("other", "other-pwd")
        )
        assertEquals(
            "current-pwd",
            DivingFishAccountRules.resolvePassword("active", "active", "current-pwd", saved)
        )
        assertEquals(
            "other-pwd",
            DivingFishAccountRules.resolvePassword("other", "active", "current-pwd", saved)
        )
        assertNull(
            DivingFishAccountRules.resolvePassword("unknown", "active", "current-pwd", saved)
        )
        assertNull(
            DivingFishAccountRules.resolvePassword("  ", "active", "current-pwd", saved)
        )
    }

    @Test
    fun addAccountToHistory_appendsAndUpdatesInPlace() {
        val initial = listOf(
            DivingFishCredentials("u1", "p1"),
            DivingFishCredentials("u2", "p2")
        )
        val appended = DivingFishAccountRules.addAccountToHistory(initial, "u3", "p3")
        assertEquals(
            listOf(
                DivingFishCredentials("u1", "p1"),
                DivingFishCredentials("u2", "p2"),
                DivingFishCredentials("u3", "p3")
            ),
            appended
        )
        val updated = DivingFishAccountRules.addAccountToHistory(appended, "u1", "p1-new")
        assertEquals(
            listOf(
                DivingFishCredentials("u1", "p1-new"),
                DivingFishCredentials("u2", "p2"),
                DivingFishCredentials("u3", "p3")
            ),
            updated
        )
    }

    @Test
    fun removeAccount_rulesCoverCurrentOtherMissingAndBlank() {
        val history = listOf(
            DivingFishCredentials("active", "pa"),
            DivingFishCredentials("other", "po")
        )

        val (afterCurrent, currentResult) =
            DivingFishAccountRules.removeAccount("active", history, "active")
        assertEquals(RemoveDivingFishAccountResult(removed = true, signedOut = true), currentResult)
        assertEquals(listOf(DivingFishCredentials("other", "po")), afterCurrent)

        val (afterOther, otherResult) =
            DivingFishAccountRules.removeAccount("active", history, "other")
        assertEquals(RemoveDivingFishAccountResult(removed = true, signedOut = false), otherResult)
        assertEquals(listOf(DivingFishCredentials("active", "pa")), afterOther)

        val (afterMissing, missingResult) =
            DivingFishAccountRules.removeAccount("active", history, "ghost")
        assertEquals(RemoveDivingFishAccountResult(removed = false, signedOut = false), missingResult)
        assertEquals(history, afterMissing)

        val (afterBlank, blankResult) =
            DivingFishAccountRules.removeAccount("active", history, "   ")
        assertEquals(RemoveDivingFishAccountResult(removed = false, signedOut = false), blankResult)
        assertEquals(history, afterBlank)
    }

    @Test
    fun validateLoginInput_andExtractCookie() {
        assertEquals(
            DivingFishLoginValidation.MISSING_CREDENTIALS,
            DivingFishAccountRules.validateLoginInput("", "pwd")
        )
        assertEquals(
            DivingFishLoginValidation.MISSING_CREDENTIALS,
            DivingFishAccountRules.validateLoginInput("user", "")
        )
        assertEquals(
            DivingFishLoginValidation.VALID,
            DivingFishAccountRules.validateLoginInput("user", "pwd")
        )

        assertNull(DivingFishAccountRules.extractCookie(null))
        assertNull(DivingFishAccountRules.extractCookie("   "))
        assertEquals("jwt_token=abc", DivingFishAccountRules.extractCookie("jwt_token=abc"))
    }

    // ================= 状态机测试 =================

    @Test
    fun deletingCurrentAccountSignsOutAndClearsForm() {
        val store = FakeAccountStore(
            activeUsername = "fake-active",
            activePassword = "fake-password",
            activeCookie = "fake-cookie",
            history = listOf(
                DivingFishCredentials("fake-active", "fake-password"),
                DivingFishCredentials("fake-other", "fake-other-password")
            )
        )
        val coordinator = DivingFishLoginCoordinator(store, FakeAuthClient())
        val messages = mutableListOf<DivingFishAccountMessage>()

        coordinator.openAccountSheet()
        assertTrue(coordinator.uiState.value.isAccountSheetVisible)
        coordinator.requestDeleteAccount(ManagedDivingFishAccount("fake-active", isCurrent = true))
        coordinator.confirmDeleteAccount(onMessage = messages::add)

        assertEquals("", store.activeUsername)
        assertEquals("", store.activePassword)
        assertEquals("", store.activeCookie)
        assertEquals(listOf("fake-other"), store.history.map { it.username })
        assertEquals("", coordinator.uiState.value.username)
        assertEquals("", coordinator.uiState.value.password)
        assertFalse(coordinator.uiState.value.isAccountSheetVisible)
        assertNull(coordinator.uiState.value.pendingDeleteAccount)
        assertEquals(
            listOf<DivingFishAccountMessage>(
                DivingFishAccountMessage.AccountRemoved("fake-active", signedOut = true)
            ),
            messages
        )
    }

    @Test
    fun deletingNonCurrentAccountPreservesCurrentSessionAndForm() {
        val store = FakeAccountStore(
            activeUsername = "fake-active",
            activePassword = "fake-password",
            activeCookie = "fake-cookie",
            history = listOf(
                DivingFishCredentials("fake-active", "fake-password"),
                DivingFishCredentials("fake-other", "fake-other-password")
            )
        )
        val coordinator = DivingFishLoginCoordinator(store, FakeAuthClient())
        val messages = mutableListOf<DivingFishAccountMessage>()

        coordinator.openAccountSheet()
        coordinator.requestDeleteAccount(ManagedDivingFishAccount("fake-other", isCurrent = false))
        coordinator.confirmDeleteAccount(onMessage = messages::add)

        assertEquals("fake-active", store.activeUsername)
        assertEquals("fake-cookie", store.activeCookie)
        assertEquals(listOf("fake-active"), store.history.map { it.username })
        assertEquals("fake-active", coordinator.uiState.value.username)
        assertEquals("fake-password", coordinator.uiState.value.password)
        assertEquals(
            listOf<DivingFishAccountMessage>(
                DivingFishAccountMessage.AccountRemoved("fake-other", signedOut = false)
            ),
            messages
        )
    }

    @Test
    fun deletingSelectedNonCurrentAccountClearsOnlyPrefilledForm() {
        val store = FakeAccountStore(
            activeUsername = "fake-active",
            activePassword = "fake-password",
            activeCookie = "fake-cookie",
            history = listOf(
                DivingFishCredentials("fake-active", "fake-password"),
                DivingFishCredentials("fake-other", "fake-other-password")
            )
        )
        val coordinator = DivingFishLoginCoordinator(store, FakeAuthClient())

        coordinator.openAccountSheet()
        coordinator.selectAccount("fake-other")
        assertEquals("fake-other", coordinator.uiState.value.username)
        assertEquals("fake-other-password", coordinator.uiState.value.password)

        coordinator.openAccountSheet()
        coordinator.requestDeleteAccount(ManagedDivingFishAccount("fake-other", isCurrent = false))
        coordinator.confirmDeleteAccount(onMessage = {})

        assertEquals("", coordinator.uiState.value.username)
        assertEquals("", coordinator.uiState.value.password)
        assertEquals("fake-active", store.activeUsername)
        assertEquals("fake-cookie", store.activeCookie)
    }

    @Test
    fun cancelDeleteKeepsAccountSheetOpen() {
        val store = FakeAccountStore(
            activeUsername = "fake-active",
            activePassword = "fake-password",
            activeCookie = "fake-cookie",
            history = listOf(DivingFishCredentials("fake-active", "fake-password"))
        )
        val coordinator = DivingFishLoginCoordinator(store, FakeAuthClient())

        coordinator.openAccountSheet()
        val active = ManagedDivingFishAccount("fake-active", isCurrent = true)
        coordinator.requestDeleteAccount(active)
        // 已有待确认弹窗时忽略重复请求
        coordinator.requestDeleteAccount(ManagedDivingFishAccount("fake-other", isCurrent = false))
        assertEquals(active, coordinator.uiState.value.pendingDeleteAccount)

        coordinator.cancelDeleteAccount()
        assertNull(coordinator.uiState.value.pendingDeleteAccount)
        assertTrue(coordinator.uiState.value.isAccountSheetVisible)
        assertEquals("fake-active", store.activeUsername)
    }

    @Test
    fun deletingAccountDuringPendingLoginCancelsRequestAndIgnoresLateSuccess() = runTest {
        val store = FakeAccountStore(
            activeUsername = "fake-active",
            activePassword = "fake-password",
            activeCookie = "fake-cookie",
            history = listOf(
                DivingFishCredentials("fake-active", "fake-password"),
                DivingFishCredentials("fake-target", "target-password")
            )
        )
        val deferred = CompletableDeferred<DivingFishLoginResult>()
        var authStarted = false
        val authClient = FakeAuthClient { _, _ ->
            authStarted = true
            deferred.await()
        }
        val coordinator = DivingFishLoginCoordinator(store, authClient)
        var loginSucceeded = false

        coordinator.onUsernameChange("fake-target")
        coordinator.onPasswordChange("target-password")
        coordinator.submitLogin(
            scope = this,
            onSuccess = { loginSucceeded = true },
            onMessage = {}
        )
        runCurrent()
        assertTrue(authStarted)
        assertTrue(coordinator.uiState.value.isLoggingIn)
        assertEquals("fake-target", coordinator.uiState.value.pendingLoginUsername)

        coordinator.openAccountSheet()
        coordinator.requestDeleteAccount(ManagedDivingFishAccount("fake-target", isCurrent = false))
        coordinator.confirmDeleteAccount(onMessage = {})

        assertFalse(coordinator.uiState.value.isLoggingIn)
        assertNull(coordinator.uiState.value.pendingLoginUsername)

        deferred.complete(DivingFishLoginResult.Success("late-cookie"))
        advanceUntilIdle()

        assertFalse(loginSucceeded)
        assertEquals("fake-active", store.activeUsername)
        assertEquals("fake-cookie", store.activeCookie)
    }

    @Test
    fun submitLogin_emptyCredentialsShowsMessageWithoutCallingClient() = runTest {
        val store = FakeAccountStore()
        var called = false
        val authClient = FakeAuthClient { _, _ ->
            called = true
            DivingFishLoginResult.Success("c")
        }
        val coordinator = DivingFishLoginCoordinator(store, authClient)
        val messages = mutableListOf<DivingFishAccountMessage>()

        coordinator.submitLogin(
            scope = this,
            onSuccess = {},
            onMessage = messages::add
        )
        advanceUntilIdle()

        assertFalse(called)
        assertEquals(
            listOf<DivingFishAccountMessage>(DivingFishAccountMessage.MissingCredentials),
            messages
        )
        assertFalse(coordinator.uiState.value.isLoggingIn)
    }

    @Test
    fun submitLogin_successAndErrorPaths() = runTest {
        val store = FakeAccountStore()
        var nextResult: DivingFishLoginResult = DivingFishLoginResult.Success("cookie-123")
        val authClient = FakeAuthClient { _, _ -> nextResult }
        val coordinator = DivingFishLoginCoordinator(store, authClient)
        val messages = mutableListOf<DivingFishAccountMessage>()
        var successCount = 0

        coordinator.onUsernameChange("alice")
        coordinator.onPasswordChange("secret")
        coordinator.submitLogin(
            scope = this,
            onSuccess = { successCount++ },
            onMessage = messages::add
        )
        advanceUntilIdle()
        assertEquals(1, successCount)
        assertEquals("alice", store.activeUsername)
        assertEquals("secret", store.activePassword)
        assertEquals("cookie-123", store.activeCookie)
        assertFalse(coordinator.uiState.value.isLoggingIn)

        nextResult = DivingFishLoginResult.ServerError("用户名或密码错误")
        coordinator.submitLogin(this, { successCount++ }, messages::add)
        advanceUntilIdle()
        assertEquals(1, successCount)
        assertEquals(
            DivingFishAccountMessage.ServerError("用户名或密码错误"),
            messages.last()
        )
        assertFalse(coordinator.uiState.value.isLoggingIn)

        nextResult = DivingFishLoginResult.NetworkError("timeout")
        coordinator.submitLogin(this, { successCount++ }, messages::add)
        advanceUntilIdle()
        assertEquals(DivingFishAccountMessage.LoginFailed, messages.last())
        assertFalse(coordinator.uiState.value.isLoggingIn)

        nextResult = DivingFishLoginResult.MissingCookie
        coordinator.submitLogin(this, { successCount++ }, messages::add)
        advanceUntilIdle()
        assertEquals(DivingFishAccountMessage.LoginFailed, messages.last())
        assertFalse(coordinator.uiState.value.isLoggingIn)
    }

    @Test
    fun exportAndRestoreSavedState_restoresDialogsWithoutStuckLoading() {
        val store = FakeAccountStore(
            activeUsername = "fake-active",
            activePassword = "fake-password",
            activeCookie = "fake-cookie",
            history = listOf(DivingFishCredentials("fake-active", "fake-password"))
        )
        val original = DivingFishLoginCoordinator(store, FakeAuthClient())
        original.onUsernameChange("draft-user")
        original.onPasswordChange("draft-pwd")
        original.togglePasswordVisibility()
        original.openAccountSheet()
        original.requestDeleteAccount(ManagedDivingFishAccount("fake-active", isCurrent = true))

        val saved = original.exportSavedState()
        val restored = DivingFishLoginCoordinator(store, FakeAuthClient(), initialSavedState = saved)
        val state = restored.uiState.value

        assertEquals("draft-user", state.username)
        assertEquals("draft-pwd", state.password)
        assertTrue(state.isPasswordVisible)
        assertTrue(state.isAccountSheetVisible)
        assertEquals(ManagedDivingFishAccount("fake-active", isCurrent = true), state.pendingDeleteAccount)
        assertFalse(state.isLoggingIn)
        assertNull(state.pendingLoginUsername)
    }

    private class FakeAccountStore(
        var activeUsername: String = "",
        var activePassword: String = "",
        var activeCookie: String = "",
        history: List<DivingFishCredentials> = emptyList()
    ) : DivingFishAccountStore {
        var history: List<DivingFishCredentials> = history

        override fun getCurrentUsername(): String = activeUsername

        override fun getCurrentPassword(): String = activePassword

        override fun getSavedAccounts(): List<DivingFishCredentials> = history

        override fun saveLoginSession(username: String, password: String, cookie: String) {
            activeUsername = username
            activePassword = password
            activeCookie = cookie
            history = DivingFishAccountRules.addAccountToHistory(history, username, password)
        }

        override fun removeAccount(username: String): RemoveDivingFishAccountResult {
            val (updated, result) = DivingFishAccountRules.removeAccount(
                currentUsername = activeUsername,
                history = history,
                targetUsername = username
            )
            if (result.removed) {
                history = updated
                if (result.signedOut) {
                    activeUsername = ""
                    activePassword = ""
                    activeCookie = ""
                }
            }
            return result
        }
    }

    private class FakeAuthClient(
        private val handler: suspend (String, String) -> DivingFishLoginResult = { _, _ ->
            DivingFishLoginResult.MissingCookie
        }
    ) : DivingFishAuthClient {
        override suspend fun login(username: String, password: String): DivingFishLoginResult =
            handler(username, password)
    }
}

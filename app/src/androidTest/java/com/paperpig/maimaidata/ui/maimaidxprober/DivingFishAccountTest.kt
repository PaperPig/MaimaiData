package com.paperpig.maimaidata.ui.maimaidxprober

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.pressBackUnconditionally
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.paperpig.maimaidata.utils.SpUtil
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Run on the debug application and use fake credentials only. No login is sent.
@RunWith(AndroidJUnit4::class)
class DivingFishAccountTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    private var isolated = false

    @Before
    fun requireFreshDebugAccountPreferences() {
        check(context.packageName == "com.paperpig.maimaidata.debug")
        check(context.getSharedPreferences("userInfo", Context.MODE_PRIVATE).all.isEmpty()) {
            "Run on a clean emulator or a disposable debug install."
        }
        isolated = true
    }

    @After
    fun clearFakeAccountPreferences() {
        if (isolated) {
            check(context.getSharedPreferences("userInfo", Context.MODE_PRIVATE).edit().clear().commit())
        }
    }

    @Test
    fun signedOutDivingFishQueryOpensLogin() {
        ActivityScenario.launch(ProberActivity::class.java).use {
            composeRule.onNodeWithTag(TAG_USERNAME_INPUT).assertIsDisplayed()
            pressBackUnconditionally()
        }
    }

    @Test
    fun emptyHistoryIsNotAnAccountOrDeletable() {
        ActivityScenario.launch(LoginActivity::class.java).use { scenario ->
            composeRule.onNodeWithTag(TAG_ACCOUNT_LIST_BUTTON).performClick()
            composeRule.onNodeWithTag(TAG_EMPTY_STATE)
                .assertIsDisplayed()
                .assertHasNoClickAction()
            composeRule.onAllNodesWithTag(TAG_DELETE_BUTTON).assertCountEquals(0)
            scenario.recreate()
            composeRule.onNodeWithTag(TAG_EMPTY_STATE).assertIsDisplayed()
        }
    }

    @Test
    fun deletingCurrentAccountSignsOutAndPreservesOtherAccounts() {
        seedAccounts()
        ActivityScenario.launch(LoginActivity::class.java).use { scenario ->
            composeRule.onNodeWithTag(TAG_ACCOUNT_LIST_BUTTON).performClick()
            composeRule.onNodeWithTag(TAG_CURRENT_BADGE, useUnmergedTree = true)
                .assertIsDisplayed()
                .assertTextEquals("当前登录")
            clickDelete("fake-active")
            composeRule.onNodeWithText(deleteMessage("fake-active", isCurrent = true))
                .assertIsDisplayed()
            composeRule.onNodeWithTag(TAG_CONFIRM_DELETE_BUTTON).performClick()
            assertSignedOut()
            assertEquals(listOf("fake-other"), SpUtil.getAccountHistory().map { it.first })
            assertEmptyLoginFields()
            scenario.recreate()
            assertEmptyLoginFields()
        }
        assertSignedOut()
        assertLxnsBindingPreserved()

        ActivityScenario.launch(ProberActivity::class.java).use {
            composeRule.onNodeWithTag(TAG_USERNAME_INPUT).assertIsDisplayed()
            assertEmptyLoginFields()
            pressBackUnconditionally()
        }
    }

    @Test
    fun deletingAnotherSavedAccountKeepsCurrentLogin() {
        seedAccounts()
        ActivityScenario.launch(LoginActivity::class.java).use { scenario ->
            deleteSavedAccount("fake-other")
            assertActiveSession()
            assertUsernameEquals("fake-active")
            scenario.recreate()
            assertUsernameEquals("fake-active")
        }
        assertActiveSession()
        assertEquals(listOf("fake-active"), SpUtil.getAccountHistory().map { it.first })
        assertLxnsBindingPreserved()
    }

    @Test
    fun deletingSelectedNonCurrentAccountClearsOnlyItsPrefilledCredentials() {
        seedAccounts()
        ActivityScenario.launch(LoginActivity::class.java).use {
            composeRule.onNodeWithTag(TAG_ACCOUNT_LIST_BUTTON).performClick()
            composeRule.onNode(hasText("fake-other") and hasSetTextAction().not()).performClick()
            assertUsernameEquals("fake-other")
            deleteSavedAccount("fake-other")
            assertEmptyLoginFields()
        }
        assertActiveSession()
        assertEquals(listOf("fake-active"), SpUtil.getAccountHistory().map { it.first })
        assertLxnsBindingPreserved()
    }

    @Test
    fun cancellingCurrentAccountDeletionKeepsSessionAndAccountList() {
        seedAccounts()
        ActivityScenario.launch(LoginActivity::class.java).use {
            composeRule.onNodeWithTag(TAG_ACCOUNT_LIST_BUTTON).performClick()
            clickDelete("fake-active")
            composeRule.onNodeWithTag(TAG_CANCEL_DELETE_BUTTON).performClick()
            composeRule.onNode(hasText("fake-active") and hasSetTextAction().not()).assertIsDisplayed()
        }
        assertActiveSession()
        assertEquals(listOf("fake-active", "fake-other"), SpUtil.getAccountHistory().map { it.first })
        assertLxnsBindingPreserved()
    }

    @Test
    fun currentAccountMissingFromLegacyHistoryCanStillBeDeleted() {
        seedAccounts()
        // Reproduce old versions: history removed while current session remained.
        check(
            context.getSharedPreferences("userInfo", Context.MODE_PRIVATE)
                .edit().remove("account_history").commit()
        )
        assertActiveSession()
        assertEquals(emptyList<Pair<String, String>>(), SpUtil.getAccountHistory())

        ActivityScenario.launch(LoginActivity::class.java).use { scenario ->
            composeRule.onNodeWithTag(TAG_ACCOUNT_LIST_BUTTON).performClick()
            composeRule.onNode(hasText("fake-active") and hasSetTextAction().not()).assertIsDisplayed()
            clickDelete("fake-active")
            composeRule.onNodeWithText(deleteMessage("fake-active", isCurrent = true))
                .assertIsDisplayed()
            composeRule.onNodeWithTag(TAG_CONFIRM_DELETE_BUTTON).performClick()
            assertEmptyLoginFields()
            scenario.recreate()
            assertEmptyLoginFields()
            composeRule.onNodeWithTag(TAG_ACCOUNT_LIST_BUTTON).performClick()
            composeRule.onNodeWithTag(TAG_EMPTY_STATE).assertIsDisplayed()
            composeRule.onAllNodesWithTag(TAG_DELETE_BUTTON).assertCountEquals(0)
        }
        assertSignedOut()
        assertLxnsBindingPreserved()
    }

    private fun seedAccounts() {
        SpUtil.putLoginInfo("fake-active", "fake-password", "fake-cookie")
        SpUtil.saveAccountToHistory("fake-other", "fake-other-password")
        SpUtil.saveDivingFishNickname("fake-name")
        SpUtil.saveLxnsAccount("fake-lxns-token", 123L, "fake-lxns-player", 100)
    }

    private fun deleteSavedAccount(username: String) {
        composeRule.onNodeWithTag(TAG_ACCOUNT_LIST_BUTTON).performClick()
        clickDelete(username)
        val isCurrent = username == SpUtil.getUserName()
        composeRule.onNodeWithText(deleteMessage(username, isCurrent)).assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_CONFIRM_DELETE_BUTTON).performClick()
    }

    private fun clickDelete(username: String) {
        composeRule.onNode(hasContentDescription("删除账号 $username")).performClick()
    }

    private fun deleteMessage(username: String, isCurrent: Boolean): String = if (isCurrent) {
        "「$username」是当前登录的账号。删除后将退出水鱼登录并移除本机保存的登录信息，不影响落雪绑定和本地成绩。"
    } else {
        "从本机移除「$username」的登录记录？不会影响当前登录的账号。"
    }

    private fun assertUsernameEquals(expected: String) {
        composeRule.onNodeWithTag(TAG_USERNAME_INPUT).assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.EditableText,
                androidx.compose.ui.text.AnnotatedString(expected)
            )
        )
    }

    private fun assertEmptyLoginFields() {
        assertUsernameEquals("")
        composeRule.onNodeWithTag(TAG_PASSWORD_INPUT).assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.EditableText,
                androidx.compose.ui.text.AnnotatedString("")
            )
        )
    }

    private fun assertSignedOut() {
        assertEquals("", SpUtil.getUserName())
        assertEquals("", SpUtil.getPassword())
        assertEquals("", SpUtil.getCookie())
        assertEquals("", SpUtil.getDivingFishNickname())
    }

    private fun assertActiveSession() {
        assertEquals("fake-active", SpUtil.getUserName())
        assertEquals("fake-password", SpUtil.getPassword())
        assertEquals("fake-cookie", SpUtil.getCookie())
        assertEquals("fake-name", SpUtil.getDivingFishNickname())
    }

    private fun assertLxnsBindingPreserved() {
        assertEquals("fake-lxns-token", SpUtil.getLxnsUserToken())
        assertEquals(123L, SpUtil.getLxnsFriendCode())
        assertEquals("fake-lxns-player", SpUtil.getLxnsPlayerName())
        assertEquals(100, SpUtil.getLxnsRating())
    }

    companion object {
        private const val TAG_USERNAME_INPUT = "diving_fish_username_input"
        private const val TAG_PASSWORD_INPUT = "diving_fish_password_input"
        private const val TAG_ACCOUNT_LIST_BUTTON = "diving_fish_account_list_button"
        private const val TAG_EMPTY_STATE = "diving_fish_account_empty_state"
        private const val TAG_CURRENT_BADGE = "diving_fish_account_current_badge"
        private const val TAG_DELETE_BUTTON = "diving_fish_account_delete_button"
        private const val TAG_CONFIRM_DELETE_BUTTON = "diving_fish_confirm_delete_button"
        private const val TAG_CANCEL_DELETE_BUTTON = "diving_fish_cancel_delete_button"
    }
}

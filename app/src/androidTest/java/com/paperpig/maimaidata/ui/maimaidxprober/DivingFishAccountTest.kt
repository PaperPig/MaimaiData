package com.paperpig.maimaidata.ui.maimaidxprober

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.openActionBarOverflowOrOptionsMenu
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.doesNotExist
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isClickable
import androidx.test.espresso.matcher.ViewMatchers.withContentDescription
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.utils.SpUtil
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.not
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// Run on the debug application and use fake credentials only. No login is sent.
@RunWith(AndroidJUnit4::class)
class DivingFishAccountTest {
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
            onView(withId(R.id.username)).check(matches(isDisplayed()))
            pressBack()
        }
    }

    @Test
    fun emptyHistoryIsNotAnAccountOrDeletable() {
        ActivityScenario.launch(LoginActivity::class.java).use { scenario ->
            onView(withId(R.id.show_account_list_button)).perform(click())
            onView(withId(R.id.account_empty_state))
                .check(matches(isDisplayed()))
                .check(matches(not(isClickable())))
            onView(withId(R.id.account_delete_button)).check(doesNotExist())
            scenario.recreate()
            onView(withId(R.id.account_empty_state)).check(matches(isDisplayed()))
        }
    }

    @Test
    fun deletingCurrentAccountSignsOutAndPreservesOtherAccounts() {
        seedAccounts()
        ActivityScenario.launch(LoginActivity::class.java).use { scenario ->
            onView(withId(R.id.show_account_list_button)).perform(click())
            onView(allOf(withId(R.id.account_current_badge), isDisplayed())).check(matches(withText(R.string.current_diving_fish_account)))
            clickDelete("fake-active")
            onView(withText(context.getString(R.string.delete_current_account_message, "fake-active")))
                .check(matches(isDisplayed()))
            onView(withId(android.R.id.button1)).perform(click())
            assertSignedOut()
            assertEquals(listOf("fake-other"), SpUtil.getAccountHistory().map { it.first })
            assertEmptyLoginFields()
            scenario.recreate()
            assertEmptyLoginFields()
        }
        assertSignedOut()
        assertLxnsBindingPreserved()

        ActivityScenario.launch(ProberActivity::class.java).use {
            onView(withId(R.id.username)).check(matches(isDisplayed()))
            assertEmptyLoginFields()
            pressBack()
        }
    }

    @Test
    fun deletingAnotherSavedAccountKeepsCurrentLogin() {
        seedAccounts()
        ActivityScenario.launch(LoginActivity::class.java).use { scenario ->
            deleteSavedAccount("fake-other")
            assertActiveSession()
            onView(withId(R.id.username)).check(matches(withText("fake-active")))
            scenario.recreate()
            onView(withId(R.id.username)).check(matches(withText("fake-active")))
        }
        assertActiveSession()
        assertEquals(listOf("fake-active"), SpUtil.getAccountHistory().map { it.first })
        assertLxnsBindingPreserved()
    }

    @Test
    fun deletingSelectedNonCurrentAccountClearsOnlyItsPrefilledCredentials() {
        seedAccounts()
        ActivityScenario.launch(LoginActivity::class.java).use {
            onView(withId(R.id.show_account_list_button)).perform(click())
            onView(allOf(withId(R.id.account_name), withText("fake-other"))).perform(click())
            onView(withId(R.id.username)).check(matches(withText("fake-other")))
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
            onView(withId(R.id.show_account_list_button)).perform(click())
            clickDelete("fake-active")
            onView(withId(android.R.id.button2)).perform(click())
            onView(allOf(withId(R.id.account_name), withText("fake-active"))).check(matches(isDisplayed()))
        }
        assertActiveSession()
        assertEquals(listOf("fake-active", "fake-other"), SpUtil.getAccountHistory().map { it.first })
        assertLxnsBindingPreserved()
    }

    @Test
    fun currentAccountMissingFromLegacyHistoryCanStillBeDeleted() {
        seedAccounts()
        // Reproduce old versions: history removed while current session remained.
        check(context.getSharedPreferences("userInfo", Context.MODE_PRIVATE)
            .edit().remove("account_history").commit())
        assertActiveSession()
        assertEquals(emptyList<Pair<String, String>>(), SpUtil.getAccountHistory())

        ActivityScenario.launch(LoginActivity::class.java).use { scenario ->
            onView(withId(R.id.show_account_list_button)).perform(click())
            onView(allOf(withId(R.id.account_name), withText("fake-active"))).check(matches(isDisplayed()))
            clickDelete("fake-active")
            onView(withText(context.getString(R.string.delete_current_account_message, "fake-active")))
                .check(matches(isDisplayed()))
            onView(withId(android.R.id.button1)).perform(click())
            assertEmptyLoginFields()
            scenario.recreate()
            assertEmptyLoginFields()
            onView(withId(R.id.show_account_list_button)).perform(click())
            onView(withId(R.id.account_empty_state)).check(matches(isDisplayed()))
            onView(withId(R.id.account_delete_button)).check(doesNotExist())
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
        onView(withId(R.id.show_account_list_button)).perform(click())
        clickDelete(username)
        val message = if (username == SpUtil.getUserName()) {
            R.string.delete_current_account_message
        } else {
            R.string.delete_saved_account_message
        }
        onView(withText(context.getString(message, username))).check(matches(isDisplayed()))
        onView(withId(android.R.id.button1)).perform(click())
    }

    private fun clickDelete(username: String) {
        onView(withContentDescription(context.getString(R.string.delete_account_accessibility, username)))
            .perform(click())
    }

    private fun assertEmptyLoginFields() {
        onView(withId(R.id.username)).check(matches(withText("")))
        onView(withId(R.id.password)).check(matches(withText("")))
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
}

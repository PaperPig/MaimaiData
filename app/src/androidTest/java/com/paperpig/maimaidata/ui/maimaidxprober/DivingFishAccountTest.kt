package com.paperpig.maimaidata.ui.maimaidxprober

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.openActionBarOverflowOrOptionsMenu
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isClickable
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.utils.SpUtil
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
            onView(withId(R.id.delete_mode_button)).check(matches(not(isDisplayed())))
            scenario.recreate()
            onView(withId(R.id.account_empty_state)).check(matches(isDisplayed()))
        }
    }

    @Test
    fun deletingSavedRecordAndSigningOutAreSeparate() {
        SpUtil.putLoginInfo("fake-active", "fake-password", "fake-cookie")
        SpUtil.saveAccountToHistory("fake-other", "fake-other-password")
        SpUtil.saveDivingFishNickname("fake-name")
        SpUtil.saveLxnsAccount("fake-lxns-token", 123L, "fake-lxns-player", 100)
        ActivityScenario.launch(LoginActivity::class.java).use { scenario ->
            onView(withId(R.id.show_account_list_button)).perform(click())
            onView(withId(R.id.delete_mode_button)).perform(click())
            onView(withText("fake-active")).perform(click())
            assertEquals("fake-cookie", SpUtil.getCookie())
            assertEquals(listOf("fake-other"), SpUtil.getAccountHistory().map { it.first })

            openActionBarOverflowOrOptionsMenu(context)
            onView(withText(R.string.diving_fish_sign_out)).perform(click())
            onView(withId(android.R.id.button1)).perform(click())

            onView(withId(R.id.username)).check(matches(withText("")))
            onView(withId(R.id.password)).check(matches(withText("")))
            scenario.recreate()
            onView(withId(R.id.username)).check(matches(withText("")))
            onView(withId(R.id.password)).check(matches(withText("")))
        }

        assertEquals("", SpUtil.getUserName())
        assertEquals("", SpUtil.getPassword())
        assertEquals("", SpUtil.getCookie())
        assertEquals("", SpUtil.getDivingFishNickname())
        assertEquals(listOf("fake-other"), SpUtil.getAccountHistory().map { it.first })
        assertEquals("fake-lxns-token", SpUtil.getLxnsUserToken())
        assertEquals(123L, SpUtil.getLxnsFriendCode())
        assertEquals("fake-lxns-player", SpUtil.getLxnsPlayerName())
        assertEquals(100, SpUtil.getLxnsRating())
    }
}

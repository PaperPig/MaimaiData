package com.paperpig.maimaidata

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.paperpig.maimaidata.shared.breakdistribution.BreakDistributionScreen
import com.paperpig.maimaidata.shared.finaletodx.FinaleToDxScreen
import com.paperpig.maimaidata.shared.rating.RatingCalculatorScreen
import com.paperpig.maimaidata.ui.MainActivity
import com.paperpig.maimaidata.ui.about.SettingsActivity
import com.paperpig.maimaidata.ui.checklist.LevelCheckActivity
import com.paperpig.maimaidata.ui.checklist.VersionCheckActivity
import com.paperpig.maimaidata.ui.finaletodx.FinaleToDxActivity
import com.paperpig.maimaidata.ui.maimaidxprober.FriendManageActivity
import com.paperpig.maimaidata.ui.rating.BreakDistributionActivity
import com.paperpig.maimaidata.ui.rating.RatingCalculatorActivity
import com.paperpig.maimaidata.utils.SpUtil
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class A6RegressionUiTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun verifyDebugPackage() {
        check(context.packageName == "com.paperpig.maimaidata.debug")
    }

    @After
    fun cleanTemporaryPreferences() {
        context.getSharedPreferences("songInfo", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("searchHistory", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("userInfo", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun mainActivity_tabsSearchToolbarAndBackNavigation() {
        val initialCompact = SpUtil.isSongListCompact()
        val initialPrioritize = SpUtil.isPrioritizeNewSongs()

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // Starts on SongList tab
            composeRule.onNodeWithText("曲目列表").assertIsDisplayed()

            // Toggle prioritize new songs
            composeRule.onNodeWithTag("main_action_prioritize_new").performClick()
            composeRule.waitForIdle()
            assertEquals(!initialPrioritize, SpUtil.isPrioritizeNewSongs())

            // Wait past 250ms debounce and toggle layout mode
            Thread.sleep(320L)
            composeRule.onNodeWithTag("main_action_switch_layout").performClick()
            composeRule.waitForIdle()
            assertEquals(!initialCompact, SpUtil.isSongListCompact())

            // Open search panel and close via back navigation
            composeRule.onNodeWithTag("main_action_search").performClick()
            composeRule.onNodeWithText("重置选项").assertIsDisplayed()
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitUntil(timeoutMillis = 5000L) {
                composeRule.onAllNodesWithText("重置选项").fetchSemanticsNodes().isEmpty()
            }

            // Switch to Rating tab, recreate, and confirm tab preserved
            composeRule.onNodeWithTag("main_tab_rating").performClick()
            composeRule.onNodeWithText("Rating相关").assertIsDisplayed()
            scenario.recreate()
            composeRule.onNodeWithText("Rating相关").assertIsDisplayed()

            // Overflow menu opens Settings
            composeRule.onNodeWithTag("main_action_more").performClick()
            composeRule.onNodeWithTag("main_menu_settings").performClick()
            composeRule.onNodeWithText("设置").assertIsDisplayed()
            pressBack()
            composeRule.onNodeWithText("Rating相关").assertIsDisplayed()

            // Back from Rating returns to SongList tab
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            composeRule.onNodeWithText("曲目列表").assertIsDisplayed()
        }
    }

    @Test
    fun finaleToDx_calculatesAndPreservesStateAcrossRecreate() {
        ActivityScenario.launch(FinaleToDxActivity::class.java).use { scenario ->
            composeRule.onNodeWithText("DX分数转换").assertIsDisplayed()
            composeRule.onNodeWithContentDescription("BREAK PERFECT 次数").performTextInput("1")
            composeRule.onNodeWithText("计算").performClick()
            composeRule.onNodeWithText("100.5000% – 101.0000%", substring = true).assertIsDisplayed()

            scenario.recreate()
            composeRule.onNodeWithText("100.5000% – 101.0000%", substring = true).assertIsDisplayed()
        }
    }

    @Test
    fun coreSubActivities_launchAndRecreateWithoutCrashing() {
        ActivityScenario.launch(RatingCalculatorActivity::class.java).use { scenario ->
            composeRule.onNodeWithText("Rating 计算").assertIsDisplayed()
            scenario.recreate()
            composeRule.onNodeWithText("Rating 计算").assertIsDisplayed()
        }

        ActivityScenario.launch(BreakDistributionActivity::class.java).use { scenario ->
            composeRule.onNodeWithText("判定计算").assertIsDisplayed()
            scenario.recreate()
            composeRule.onNodeWithText("判定计算").assertIsDisplayed()
        }

        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            composeRule.onNodeWithText("设置").assertIsDisplayed()
            composeRule.onNodeWithText("关于").performClick()
            composeRule.onNodeWithText("本地数据版本").assertIsDisplayed()
            scenario.recreate()
            composeRule.onNodeWithText("本地数据版本").assertIsDisplayed()
            pressBack()
            composeRule.onNodeWithText("设置").assertIsDisplayed()
        }

        ActivityScenario.launch(LevelCheckActivity::class.java).use { scenario ->
            composeRule.onNodeWithText("等级进度").assertIsDisplayed()
            scenario.recreate()
            composeRule.onNodeWithText("等级进度").assertIsDisplayed()
        }

        ActivityScenario.launch(VersionCheckActivity::class.java).use { scenario ->
            composeRule.onNodeWithText("版本进度").assertIsDisplayed()
            scenario.recreate()
            composeRule.onNodeWithText("版本进度").assertIsDisplayed()
        }
    }

    @Test
    fun friendManage_handlesOAuthErrorDeepLinkSafely() {
        val intent = Intent(context, FriendManageActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse("maimaidata://friend-oauth?error=access_denied")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val activity = InstrumentationRegistry.getInstrumentation().startActivitySync(intent)
        try {
            composeRule.onNodeWithText("好友管理").assertIsDisplayed()
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                activity.recreate()
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithText("好友管理").assertIsDisplayed()
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                if (!activity.isFinishing && !activity.isDestroyed) {
                    activity.finish()
                }
            }
        }
    }

    @Test
    fun calculatorScreens_renderOnSmallPortraitAndLandscapeViewports() {
        ActivityScenario.launch(FinaleToDxActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    Box(modifier = Modifier.size(width = 320.dp, height = 568.dp)) {
                        FinaleToDxScreen(onNavigateBack = {})
                    }
                }
            }
            composeRule.onNodeWithText("DX分数转换").assertIsDisplayed()
            composeRule.onNodeWithText("计算").performScrollTo().assertIsDisplayed()

            scenario.onActivity { activity ->
                activity.setContent {
                    Box(modifier = Modifier.size(width = 640.dp, height = 360.dp)) {
                        RatingCalculatorScreen(onNavigateBack = {})
                    }
                }
            }
            composeRule.onNodeWithText("Rating 计算").assertIsDisplayed()

            scenario.onActivity { activity ->
                activity.setContent {
                    Box(modifier = Modifier.size(width = 320.dp, height = 568.dp)) {
                        BreakDistributionScreen(onNavigateBack = {})
                    }
                }
            }
            composeRule.onNodeWithText("判定计算").assertIsDisplayed()
        }
    }
}

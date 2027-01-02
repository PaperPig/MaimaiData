package com.paperpig.maimaidata.shared.main

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MainShellRulesTest {

    @Test
    fun resolveBackAction_prioritizesClosingSearchThenReturningToSongList() {
        assertEquals(
            MainBackAction.CLOSE_SEARCH,
            MainShellRules.resolveBackAction(MainTab.SONG_LIST, isSearchVisible = true)
        )
        assertEquals(
            MainBackAction.EXIT,
            MainShellRules.resolveBackAction(MainTab.SONG_LIST, isSearchVisible = false)
        )
        assertEquals(
            MainBackAction.SWITCH_TO_SONG_LIST,
            MainShellRules.resolveBackAction(MainTab.RATING, isSearchVisible = false)
        )
        assertEquals(
            MainBackAction.SWITCH_TO_SONG_LIST,
            MainShellRules.resolveBackAction(MainTab.RATING, isSearchVisible = true)
        )
    }

    @Test
    fun bottomBarScrollController_hidesAndShowsAfterExceedingThreshold() {
        val controller = MainBottomBarScrollController(thresholdPx = 30)
        assertTrue(controller.isVisible)

        // Within threshold keeps visible
        assertTrue(controller.onContentScrolled(dy = 20, canScrollUp = true, isImeVisible = false))
        assertTrue(controller.onContentScrolled(dy = 10, canScrollUp = true, isImeVisible = false))
        // Exceeding threshold (> 30) hides
        assertFalse(controller.onContentScrolled(dy = 1, canScrollUp = true, isImeVisible = false))

        // Reverse direction needs to exceed -30 to show
        assertFalse(controller.onContentScrolled(dy = -25, canScrollUp = true, isImeVisible = false))
        assertFalse(controller.onContentScrolled(dy = -5, canScrollUp = true, isImeVisible = false))
        assertTrue(controller.onContentScrolled(dy = -1, canScrollUp = true, isImeVisible = false))
    }

    @Test
    fun bottomBarScrollController_resetsAccumulatedDyOnDirectionReverse() {
        val controller = MainBottomBarScrollController(thresholdPx = 30)
        assertTrue(controller.onContentScrolled(dy = 25, canScrollUp = true, isImeVisible = false))
        // Reverse clears positive accumulation
        assertTrue(controller.onContentScrolled(dy = -5, canScrollUp = true, isImeVisible = false))
        // Need more than 30 again to hide
        assertTrue(controller.onContentScrolled(dy = 25, canScrollUp = true, isImeVisible = false))
        assertFalse(controller.onContentScrolled(dy = 10, canScrollUp = true, isImeVisible = false))
    }

    @Test
    fun bottomBarScrollController_forcesVisibleAtTopAndIgnoresImeOrZeroDelta() {
        val controller = MainBottomBarScrollController(thresholdPx = 20)
        assertFalse(controller.onContentScrolled(dy = 25, canScrollUp = true, isImeVisible = false))

        // IME visible ignores scroll events
        assertFalse(controller.onContentScrolled(dy = -100, canScrollUp = false, isImeVisible = true))

        // Zero delta does not change state
        assertFalse(controller.onContentScrolled(dy = 0, canScrollUp = true, isImeVisible = false))

        // Reaching top forces visible
        assertTrue(controller.onContentScrolled(dy = 10, canScrollUp = false, isImeVisible = false))

        // setVisible resets accumulated delta
        assertTrue(controller.onContentScrolled(dy = 18, canScrollUp = true, isImeVisible = false))
        controller.setVisible(true)
        assertTrue(controller.onContentScrolled(dy = 18, canScrollUp = true, isImeVisible = false))
        assertFalse(controller.onContentScrolled(dy = 5, canScrollUp = true, isImeVisible = false))
    }
}

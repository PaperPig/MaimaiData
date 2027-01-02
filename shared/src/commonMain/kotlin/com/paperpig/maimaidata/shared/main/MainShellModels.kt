package com.paperpig.maimaidata.shared.main

enum class MainTab {
    SONG_LIST,
    RATING
}

enum class MainBackAction {
    CLOSE_SEARCH,
    SWITCH_TO_SONG_LIST,
    EXIT
}

object MainShellRules {
    fun resolveBackAction(
        selectedTab: MainTab,
        isSearchVisible: Boolean
    ): MainBackAction = when {
        selectedTab == MainTab.SONG_LIST && isSearchVisible -> MainBackAction.CLOSE_SEARCH
        selectedTab != MainTab.SONG_LIST -> MainBackAction.SWITCH_TO_SONG_LIST
        else -> MainBackAction.EXIT
    }
}

/**
 * 封装首页底栏随内容滚动自动隐藏/显示的累计阈值控制逻辑。
 */
class MainBottomBarScrollController(
    private val thresholdPx: Int
) {
    var isVisible: Boolean = true
        private set

    private var accumulatedDy: Int = 0

    /**
     * @param dy 本次垂直滚动像素增量（> 0 表示内容上移 / 用户向下浏览）
     * @param canScrollUp 当前内容是否还可以继续向上滚回顶部（false 表示已触顶）
     * @param isImeVisible 软键盘当前是否可见
     * @return 更新后的底栏可见性
     */
    fun onContentScrolled(
        dy: Int,
        canScrollUp: Boolean,
        isImeVisible: Boolean
    ): Boolean {
        if (isImeVisible) return isVisible
        if (!canScrollUp) {
            accumulatedDy = 0
            isVisible = true
            return true
        }
        if (dy == 0) return isVisible

        if ((dy > 0 && accumulatedDy < 0) || (dy < 0 && accumulatedDy > 0)) {
            accumulatedDy = 0
        }
        accumulatedDy += dy

        if (accumulatedDy > thresholdPx && isVisible) {
            accumulatedDy = 0
            isVisible = false
        } else if (accumulatedDy < -thresholdPx && !isVisible) {
            accumulatedDy = 0
            isVisible = true
        }
        return isVisible
    }

    fun setVisible(visible: Boolean) {
        accumulatedDy = 0
        isVisible = visible
    }
}

package com.paperpig.maimaidata.shared.songlist

import kotlin.math.abs
import kotlin.math.roundToInt

object SongListRules {
    private const val JUMP_BEFORE_SMOOTH_INDEX = 18
    private const val DS_EPSILON = 1e-6

    /** 与原 `Double.toString()` 一致：保留一位小数，超出一位小数的异常数据原样输出。 */
    fun formatDs(ds: Double): String {
        val scaled = ds * 10.0
        val tenths = scaled.roundToInt()
        if (abs(scaled - tenths) > DS_EPSILON) return ds.toString()
        val sign = if (tenths < 0) "-" else ""
        val magnitude = abs(tenths)
        return "$sign${magnitude / 10}.${magnitude % 10}"
    }

    /** 只有开启「新曲优先」且搜索未指定排序时才重排，保持原列表的相对顺序。 */
    fun arrange(
        items: List<SongListItem>,
        prioritizeNewSongs: Boolean,
        hasExplicitSearchSort: Boolean
    ): List<SongListItem> =
        if (prioritizeNewSongs && !hasExplicitSearchSort) {
            items.sortedByDescending { it.isLatestUpdate }
        } else {
            items
        }

    /** 再次点击曲库 Tab：距离较远时先跳到第 18 项，再平滑回到顶部，避免长时间滚动。 */
    fun scrollToTopJumpIndex(firstVisibleIndex: Int): Int? =
        if (firstVisibleIndex > JUMP_BEFORE_SMOOTH_INDEX) JUMP_BEFORE_SMOOTH_INDEX else null

    /** 紧凑/普通布局切换的瀑布流延迟：相对首个可见项每行 22ms，最多 160ms。 */
    fun layoutTransitionDelayMillis(index: Int, firstVisibleIndex: Int): Int =
        ((index - firstVisibleIndex).coerceAtLeast(0) * 22).coerceAtMost(160)

    /** 计算新出现卡片在布局切换起点的 Y 坐标，按旧布局等距预测位置避免折叠时穿插错位。 */
    fun incomingCardStartY(
        index: Int,
        newY: Float,
        oldOffset: Float?,
        firstOldIndex: Int,
        firstOldTop: Float,
        lastOldIndex: Int,
        lastOldBottom: Float,
        oldCardStepPx: Float,
        slideDistancePx: Float
    ): Float {
        if (oldOffset != null) return oldOffset
        return if (index > lastOldIndex) {
            val steps = (index - lastOldIndex).coerceAtLeast(1)
            maxOf(newY + slideDistancePx, lastOldBottom + (steps - 1) * oldCardStepPx)
        } else {
            val steps = (firstOldIndex - index).coerceAtLeast(1)
            minOf(newY - slideDistancePx, firstOldTop - steps * oldCardStepPx)
        }
    }

    /** 计算被挤出视口的旧卡片在退场终点的 Y 坐标，按新布局等距预测位置避免展开时穿插错位。 */
    fun disappearingGhostEndY(
        sortIndex: Int,
        oldOffset: Float,
        firstNewIndex: Int,
        firstNewTop: Float,
        lastNewIndex: Int,
        lastNewBottom: Float,
        newCardStepPx: Float,
        disappearDistancePx: Float
    ): Float = if (sortIndex > lastNewIndex) {
        val steps = (sortIndex - lastNewIndex).coerceAtLeast(1)
        maxOf(oldOffset + disappearDistancePx, lastNewBottom + (steps - 1) * newCardStepPx)
    } else {
        val steps = (firstNewIndex - sortIndex).coerceAtLeast(1)
        minOf(oldOffset - disappearDistancePx, firstNewTop - steps * newCardStepPx)
    }
}

data class FastScrollLocation(val index: Int, val offset: Int)

/** 快速滚动条的纯数学部分：按平均行高把列表映射成一段连续的滚动距离。 */
object FastScrollMath {
    fun maxScroll(
        totalItems: Int,
        averageItemHeight: Float,
        viewportHeight: Float
    ): Float = (totalItems * averageItemHeight - viewportHeight).coerceAtLeast(0f)

    fun scrollOffset(
        firstVisibleIndex: Int,
        firstVisibleOffset: Int,
        averageItemHeight: Float
    ): Float = firstVisibleIndex * averageItemHeight + firstVisibleOffset

    fun fraction(scrollOffset: Float, maxScroll: Float): Float =
        if (maxScroll <= 0f) 0f else (scrollOffset / maxScroll).coerceIn(0f, 1f)

    fun thumbTop(fraction: Float, trackHeight: Float, thumbHeight: Float): Float =
        fraction.coerceIn(0f, 1f) * (trackHeight - thumbHeight).coerceAtLeast(0f)

    /** 拖动滑块 [thumbDelta] 像素对应列表需要滚动的像素。 */
    fun scrollDeltaForThumbDelta(
        thumbDelta: Float,
        trackHeight: Float,
        thumbHeight: Float,
        maxScroll: Float
    ): Float {
        val travel = trackHeight - thumbHeight
        return if (travel <= 0f) 0f else thumbDelta / travel * maxScroll
    }

    fun locate(scroll: Float, averageItemHeight: Float, totalItems: Int): FastScrollLocation {
        if (totalItems <= 0 || averageItemHeight <= 0f) return FastScrollLocation(0, 0)
        val clamped = scroll.coerceAtLeast(0f)
        val index = (clamped / averageItemHeight).toInt().coerceIn(0, totalItems - 1)
        val offset = (clamped - index * averageItemHeight).roundToInt().coerceAtLeast(0)
        return FastScrollLocation(index, offset)
    }
}

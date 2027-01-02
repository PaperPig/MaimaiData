package com.paperpig.maimaidata.shared.songlist

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val HIDE_DELAY_MILLIS = 1500L
private val MinThumbHeight = 48.dp
private val TouchSlopPad = 16.dp
private val TrackWidth = 32.dp
private val ThumbCornerShape = RoundedCornerShape(4.dp)

private data class ScrollbarMetrics(
    val trackHeight: Float,
    val thumbHeight: Float,
    val maxScroll: Float,
    val thumbTop: Float,
    val averageHeight: Float,
    val totalItems: Int
)

private fun computeScrollbarMetrics(
    listState: LazyListState,
    bottomPaddingPx: Int,
    minThumbHeightPx: Float
): ScrollbarMetrics? {
    val info = listState.layoutInfo
    val visibleItems = info.visibleItemsInfo
    val totalItems = info.totalItemsCount
    if (visibleItems.isEmpty() || totalItems == 0) return null

    val averageHeight = visibleItems.sumOf { it.size }.toFloat() / visibleItems.size
    val viewportHeight =
        (info.viewportSize.height - info.beforeContentPadding - info.afterContentPadding).toFloat()
    val maxScroll = FastScrollMath.maxScroll(totalItems, averageHeight, viewportHeight)
    if (maxScroll <= 0f) return null

    val trackHeight = (info.viewportSize.height - bottomPaddingPx).toFloat().coerceAtLeast(0f)
    val thumbHeight = minThumbHeightPx.coerceAtMost(trackHeight)
    val scrollOffset = FastScrollMath.scrollOffset(
        listState.firstVisibleItemIndex,
        listState.firstVisibleItemScrollOffset,
        averageHeight
    )
    val fraction = FastScrollMath.fraction(scrollOffset, maxScroll)
    val thumbTop = FastScrollMath.thumbTop(fraction, trackHeight, thumbHeight)
    return ScrollbarMetrics(
        trackHeight = trackHeight,
        thumbHeight = thumbHeight,
        maxScroll = maxScroll,
        thumbTop = thumbTop,
        averageHeight = averageHeight,
        totalItems = totalItems
    )
}

/** 曲库列表右侧的快速滚动条：滚动时出现，停止 1.5 秒后隐藏，拖动滑块直接 O(1) 定位。 */
@Composable
internal fun SongListFastScrollbar(
    listState: LazyListState,
    bottomPaddingPx: Int,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val minThumbHeightPx = with(density) { MinThumbHeight.toPx() }
    val touchSlopPadPx = with(density) { TouchSlopPad.toPx() }
    val bottomPaddingDp = with(density) { bottomPaddingPx.toDp() }
    var dragging by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    // 仅在 offset {} 布局阶段读取，避免拖动期间触发任何重组。
    var dragThumbTop by remember { mutableFloatStateOf(0f) }

    // 仅在状态翻转时触发重组，避免滚动期间每帧读取 layoutInfo 重组整个组件。
    val scrolling by remember(listState) {
        derivedStateOf { listState.isScrollInProgress }
    }
    val hasScrollableContent by remember(listState) {
        derivedStateOf { listState.canScrollForward || listState.canScrollBackward }
    }

    LaunchedEffect(scrolling, dragging) {
        if (scrolling || dragging) {
            visible = true
        } else {
            delay(HIDE_DELAY_MILLIS)
            visible = false
        }
    }
    val alphaState = animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = if (visible) 100 else 300),
        label = "songListFastScrollbarAlpha"
    )
    val showTrack by remember {
        derivedStateOf {
            (visible || alphaState.value > 0f || dragging) && hasScrollableContent
        }
    }

    if (!showTrack) return

    Box(modifier = modifier) {
        // 手势挂载在静止的全高轨道上，避免滑块移动引起的局部坐标系反馈抖动。
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .fillMaxHeight()
                .padding(bottom = bottomPaddingDp)
                .width(TrackWidth)
                .pointerInput(listState, bottomPaddingPx, minThumbHeightPx, touchSlopPadPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val metrics = computeScrollbarMetrics(
                            listState = listState,
                            bottomPaddingPx = bottomPaddingPx,
                            minThumbHeightPx = minThumbHeightPx
                        ) ?: return@awaitEachGesture
                        val hitTop = metrics.thumbTop - touchSlopPadPx
                        val hitBottom = metrics.thumbTop + metrics.thumbHeight + touchSlopPadPx
                        if (down.position.y !in hitTop..hitBottom) return@awaitEachGesture

                        down.consume()
                        val grabOffset =
                            (down.position.y - metrics.thumbTop).coerceIn(0f, metrics.thumbHeight)
                        val travel = (metrics.trackHeight - metrics.thumbHeight).coerceAtLeast(0f)
                        dragging = true
                        dragThumbTop = metrics.thumbTop
                        try {
                            verticalDrag(down.id) { change ->
                                change.consume()
                                val targetTop = (change.position.y - grabOffset).coerceIn(0f, travel)
                                dragThumbTop = targetTop
                                val fraction = if (travel > 0f) targetTop / travel else 0f
                                val location = FastScrollMath.locate(
                                    scroll = fraction * metrics.maxScroll,
                                    averageItemHeight = metrics.averageHeight,
                                    totalItems = metrics.totalItems
                                )
                                listState.requestScrollToItem(location.index, location.offset)
                            }
                        } finally {
                            dragging = false
                        }
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset {
                        val top = if (dragging) {
                            dragThumbTop
                        } else {
                            computeScrollbarMetrics(
                                listState = listState,
                                bottomPaddingPx = bottomPaddingPx,
                                minThumbHeightPx = minThumbHeightPx
                            )?.thumbTop ?: 0f
                        }
                        IntOffset(0, top.roundToInt())
                    }
                    .height(MinThumbHeight)
                    .graphicsLayer { alpha = alphaState.value }
                    .padding(end = 2.dp)
                    .width(if (dragging) 8.dp else 5.dp)
                    .clip(ThumbCornerShape)
                    .background(MaimaiColors.ControlOutline.copy(alpha = if (dragging) 0.95f else 0.75f))
            )
        }
    }
}

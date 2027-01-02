package com.paperpig.maimaidata.shared.songlist

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.song_list_artist_label
import com.paperpig.maimaidata.shared.resources.song_list_new_badge
import com.paperpig.maimaidata.shared.ui.MaimaiTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val LAYOUT_TRANSITION_MILLIS = 300
private const val LAYOUT_TRANSITION_MAX_DELAY_MILLIS = 160
private const val TOTAL_TRANSITION_MILLIS =
    LAYOUT_TRANSITION_MILLIS + LAYOUT_TRANSITION_MAX_DELAY_MILLIS
private val AppearSlideDistance = 60.dp
private val DisappearSlideDistance = 70.dp

private data class GhostCard(
    val item: SongListItem,
    val oldOffsetPx: Int,
    val sortIndex: Int
)

private data class LayoutSwitchSnapshot(
    val anchorIndex: Int,
    val firstOldIndex: Int,
    val firstOldTopPx: Float,
    val lastOldIndex: Int,
    val lastOldBottomPx: Float,
    val oldCardStepPx: Float,
    val oldCompact: Boolean,
    val oldOffsetsById: Map<Int, Int>,
    val ghosts: List<GhostCard>
)

private class FloatRef(var value: Float = 0f)

/** 宿主与曲库列表共享的状态：列表数据、布局模式、底部留白及滚动指令。 */
@Stable
class SongListState(initialCompact: Boolean = false) {
    var items by mutableStateOf<List<SongListItem>>(emptyList())
    var compact by mutableStateOf(initialCompact)
    var bottomPaddingPx by mutableIntStateOf(0)

    /** 紧凑/普通布局切换动画进行中，宿主据此忽略快速连击。 */
    var isLayoutTransitionRunning by mutableStateOf(false)
        internal set

    internal var jumpToTopTick by mutableIntStateOf(0)
    internal var smoothScrollToTopTick by mutableIntStateOf(0)
    internal var interruptScrollTick by mutableIntStateOf(0)

    /** 直接回到顶部，搜索结果刷新后使用。 */
    fun jumpToTop() {
        jumpToTopTick++
    }

    /** 再次点击曲库 Tab：距离较远时先跳到第 18 项再平滑回到顶部。 */
    fun smoothScrollToTop() {
        smoothScrollToTopTick++
    }

    /** 停止当前惯性滚动，避免切换布局时视觉错位。 */
    fun interruptScroll() {
        interruptScrollTick++
    }
}

@Composable
fun SongListScreen(
    state: SongListState,
    searchState: SongSearchState,
    onSearch: (SongSearchRequest) -> Unit,
    onClearSearchHistory: () -> Unit,
    onSongClick: (SongListItem) -> Unit,
    onSongLongClick: (SongListItem) -> Unit,
    onContentScrolled: (dy: Int, canScrollUp: Boolean) -> Unit,
    onScrolledToTopIdle: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState()
) {
    MaimaiTheme {
        val density = LocalDensity.current
        val appearDistancePx = with(density) { AppearSlideDistance.toPx() }
        val disappearDistancePx = with(density) { DisappearSlideDistance.toPx() }
        val currentOnContentScrolled by rememberUpdatedState(onContentScrolled)
        val currentOnScrolledToTopIdle by rememberUpdatedState(onScrolledToTopIdle)
        val currentOnClick by rememberUpdatedState(onSongClick)
        val currentOnLongClick by rememberUpdatedState(onSongLongClick)
        val artistLabel = stringResource(Res.string.song_list_artist_label)
        val newBadgeLabel = stringResource(Res.string.song_list_new_badge)

        val nestedScrollConnection = remember(listState) {
            object : NestedScrollConnection {
                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    if (consumed.y != 0f) {
                        currentOnContentScrolled(
                            (-consumed.y).roundToInt(),
                            listState.canScrollBackward
                        )
                    }
                    return Offset.Zero
                }
            }
        }

        LaunchedEffect(listState) {
            snapshotFlow { !listState.isScrollInProgress && !listState.canScrollBackward }
                .distinctUntilChanged()
                .filter { it }
                .collect { currentOnScrolledToTopIdle() }
        }

        var handledJumpTick by remember { mutableIntStateOf(state.jumpToTopTick) }
        LaunchedEffect(state.jumpToTopTick) {
            if (state.jumpToTopTick > handledJumpTick) {
                handledJumpTick = state.jumpToTopTick
                if (state.items.isNotEmpty()) listState.scrollToItem(0)
            }
        }
        var handledSmoothTick by remember { mutableIntStateOf(state.smoothScrollToTopTick) }
        LaunchedEffect(state.smoothScrollToTopTick) {
            if (state.smoothScrollToTopTick > handledSmoothTick) {
                handledSmoothTick = state.smoothScrollToTopTick
                SongListRules.scrollToTopJumpIndex(listState.firstVisibleItemIndex)?.let {
                    listState.scrollToItem(it)
                }
                listState.animateScrollToItem(0)
            }
        }
        var handledInterruptTick by remember { mutableIntStateOf(state.interruptScrollTick) }
        LaunchedEffect(state.interruptScrollTick) {
            if (state.interruptScrollTick > handledInterruptTick) {
                handledInterruptTick = state.interruptScrollTick
                listState.scrollBy(0f)
            }
        }

        // 单时钟对齐原版 SongListItemAnimator：错峰 22ms（上限 160ms）、300ms、+60dp 浮现 / +70dp 退场、对称交叉淡入淡出。
        var renderedCompact by remember { mutableStateOf(state.compact) }
        var activeTransition by remember { mutableStateOf<LayoutSwitchSnapshot?>(null) }
        val transitionClock = remember { Animatable(0f) }

        LaunchedEffect(state.compact) {
            if (state.compact != renderedCompact) {
                val visibleInfo = listState.layoutInfo.visibleItemsInfo
                val oldCompact = renderedCompact
                val oldScrollOffset = listState.firstVisibleItemScrollOffset
                val firstInfo = visibleInfo.firstOrNull()
                val lastInfo = visibleInfo.lastOrNull()
                val anchorIndex = firstInfo?.index ?: listState.firstVisibleItemIndex
                val firstOldIndex = firstInfo?.index ?: anchorIndex
                val firstOldTopPx = firstInfo?.offset?.toFloat() ?: 0f
                val lastOldIndex = lastInfo?.index ?: anchorIndex
                val lastOldBottomPx = lastInfo?.let { (it.offset + it.size).toFloat() } ?: 0f
                val oldCardStepPx = if (visibleInfo.isNotEmpty()) {
                    (visibleInfo.sumOf { it.size }.toFloat() / visibleInfo.size).coerceAtLeast(1f)
                } else {
                    1f
                }
                val oldOffsetsById = HashMap<Int, Int>(visibleInfo.size)
                val ghosts = ArrayList<GhostCard>(visibleInfo.size)
                for (info in visibleInfo) {
                    val keyId = info.key as? Int
                    if (keyId != null) {
                        oldOffsetsById[keyId] = info.offset
                    }
                    val item = state.items.getOrNull(info.index) ?: continue
                    ghosts.add(
                        GhostCard(
                            item = item,
                            oldOffsetPx = info.offset,
                            sortIndex = info.index
                        )
                    )
                }

                state.isLayoutTransitionRunning = true
                try {
                    transitionClock.snapTo(0f)
                    activeTransition = LayoutSwitchSnapshot(
                        anchorIndex = anchorIndex,
                        firstOldIndex = firstOldIndex,
                        firstOldTopPx = firstOldTopPx,
                        lastOldIndex = lastOldIndex,
                        lastOldBottomPx = lastOldBottomPx,
                        oldCardStepPx = oldCardStepPx,
                        oldCompact = oldCompact,
                        oldOffsetsById = oldOffsetsById,
                        ghosts = ghosts
                    )
                    if (state.compact && oldScrollOffset > 0) {
                        // 使用同步 requestScrollToItem 与 renderedCompact 同一帧生效，避免折叠前一帧跳动。
                        listState.requestScrollToItem(
                            anchorIndex,
                            (oldScrollOffset * 0.38f).roundToInt()
                        )
                    }
                    renderedCompact = state.compact
                    transitionClock.animateTo(
                        targetValue = TOTAL_TRANSITION_MILLIS.toFloat(),
                        animationSpec = tween(
                            durationMillis = TOTAL_TRANSITION_MILLIS,
                            easing = LinearEasing
                        )
                    )
                } finally {
                    activeTransition = null
                    state.isLayoutTransitionRunning = false
                }
            }
        }

        Box(modifier = modifier.fillMaxSize()) {
            // 主题默认文字样式带 24sp 行高和字距，ProvideTextStyle 只会合并不会重置，这里直接替换为空样式。
            CompositionLocalProvider(LocalTextStyle provides TextStyle.Default) {
                val transition = activeTransition
                Box(modifier = Modifier.fillMaxSize()) {
                // LazyColumn 作为子项 0 保证先完成布局更新 layoutInfo；ghost 层通过 zIndex(-1f) 仍绘制在新卡下方。
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(bottom = with(density) { state.bottomPaddingPx.toDp() }),
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(0f)
                        .nestedScroll(nestedScrollConnection)
                ) {
                    itemsIndexed(
                        items = state.items,
                        key = { _, item -> item.id },
                        contentType = { _, item ->
                            (if (renderedCompact) 2 else 0) + (if (item.isUtage) 1 else 0)
                        }
                    ) { index, item ->
                        val itemModifier = if (transition != null) {
                            val placedYRef = remember(item.id, transition) { FloatRef() }
                            val delay = SongListRules.layoutTransitionDelayMillis(
                                index = index,
                                firstVisibleIndex = transition.anchorIndex
                            )
                            val oldOffset = transition.oldOffsetsById[item.id]
                            Modifier
                                .onPlaced { placedYRef.value = it.positionInParent().y }
                                .graphicsLayer {
                                    val rawT =
                                        ((transitionClock.value - delay) / LAYOUT_TRANSITION_MILLIS.toFloat())
                                            .coerceIn(0f, 1f)
                                    val p = FastOutSlowInEasing.transform(rawT)
                                    val newY = placedYRef.value
                                    val startY = SongListRules.incomingCardStartY(
                                        index = index,
                                        newY = newY,
                                        oldOffset = oldOffset?.toFloat(),
                                        firstOldIndex = transition.firstOldIndex,
                                        firstOldTop = transition.firstOldTopPx,
                                        lastOldIndex = transition.lastOldIndex,
                                        lastOldBottom = transition.lastOldBottomPx,
                                        oldCardStepPx = transition.oldCardStepPx,
                                        slideDistancePx = appearDistancePx
                                    )
                                    transformOrigin = TransformOrigin.Center
                                    translationY = (startY - newY) * (1f - p)
                                    alpha = p
                                    scaleX = 0.95f + 0.05f * p
                                    scaleY = 0.92f + 0.08f * p
                                }
                        } else {
                            Modifier
                        }
                        if (renderedCompact) {
                            CompactSongCard(
                                item = item,
                                newBadgeLabel = newBadgeLabel,
                                onClick = { currentOnClick(item) },
                                onLongClick = { currentOnLongClick(item) },
                                animateJacketFade = transition == null,
                                modifier = itemModifier
                            )
                        } else {
                            NormalSongCard(
                                item = item,
                                artistLabel = artistLabel,
                                newBadgeLabel = newBadgeLabel,
                                onClick = { currentOnClick(item) },
                                onLongClick = { currentOnLongClick(item) },
                                animateJacketFade = transition == null,
                                modifier = itemModifier
                            )
                        }
                    }
                }

                if (transition != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(-1f)
                            .clipToBounds()
                    ) {
                        for (ghost in transition.ghosts) {
                            val ghostModifier = Modifier.graphicsLayer {
                                val newVisible = listState.layoutInfo.visibleItemsInfo
                                val targetOffset = newVisible
                                    .firstOrNull { it.key == ghost.item.id }
                                    ?.offset
                                    ?.toFloat()
                                val delay = SongListRules.layoutTransitionDelayMillis(
                                    index = ghost.sortIndex,
                                    firstVisibleIndex = transition.anchorIndex
                                )
                                val endY = if (targetOffset != null) {
                                    targetOffset
                                } else if (newVisible.isEmpty()) {
                                    ghost.oldOffsetPx + disappearDistancePx
                                } else {
                                    val firstNew = newVisible.first()
                                    val lastNew = newVisible.last()
                                    val newStep =
                                        (newVisible.sumOf { it.size }.toFloat() / newVisible.size)
                                            .coerceAtLeast(1f)
                                    SongListRules.disappearingGhostEndY(
                                        sortIndex = ghost.sortIndex,
                                        oldOffset = ghost.oldOffsetPx.toFloat(),
                                        firstNewIndex = firstNew.index,
                                        firstNewTop = firstNew.offset.toFloat(),
                                        lastNewIndex = lastNew.index,
                                        lastNewBottom = (lastNew.offset + lastNew.size).toFloat(),
                                        newCardStepPx = newStep,
                                        disappearDistancePx = disappearDistancePx
                                    )
                                }
                                val rawT =
                                    ((transitionClock.value - delay) / LAYOUT_TRANSITION_MILLIS.toFloat())
                                        .coerceIn(0f, 1f)
                                val p = FastOutSlowInEasing.transform(rawT)
                                transformOrigin = TransformOrigin.Center
                                translationY = ghost.oldOffsetPx + (endY - ghost.oldOffsetPx) * p
                                alpha = 1f - p
                                scaleX = 1f - 0.05f * p
                                scaleY = 1f - 0.08f * p
                            }
                            if (transition.oldCompact) {
                                CompactSongCard(
                                    item = ghost.item,
                                    newBadgeLabel = newBadgeLabel,
                                    onClick = {},
                                    onLongClick = {},
                                    interactive = false,
                                    modifier = ghostModifier
                                )
                            } else {
                                NormalSongCard(
                                    item = ghost.item,
                                    artistLabel = artistLabel,
                                    newBadgeLabel = newBadgeLabel,
                                    onClick = {},
                                    onLongClick = {},
                                    interactive = false,
                                    modifier = ghostModifier
                                )
                            }
                        }
                    }
                }

                    SongListFastScrollbar(
                        listState = listState,
                        bottomPaddingPx = state.bottomPaddingPx,
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(1f)
                    )
                }
            }

            SongSearchPanel(
                state = searchState,
                onSearch = onSearch,
                onClearHistory = onClearSearchHistory,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(2f)
            )
        }
    }
}

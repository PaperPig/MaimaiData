package com.paperpig.maimaidata.shared.songdetail

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.ic_arrow_back
import com.paperpig.maimaidata.shared.resources.ic_song_detail_favorite_filled
import com.paperpig.maimaidata.shared.resources.ic_song_detail_favorite_outline
import com.paperpig.maimaidata.shared.resources.ic_song_detail_share
import com.paperpig.maimaidata.shared.resources.navigate_back
import com.paperpig.maimaidata.shared.resources.song_detail_favorite_add
import com.paperpig.maimaidata.shared.resources.song_detail_favorite_remove
import com.paperpig.maimaidata.shared.resources.song_detail_share
import com.paperpig.maimaidata.shared.resources.song_detail_title
import com.paperpig.maimaidata.shared.ui.LocalMaimaiImageRenderer
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiImageSource
import com.paperpig.maimaidata.shared.ui.MaimaiTheme
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SongDetailScreen(
    song: SongDetailData,
    aliases: List<String>,
    coverBaseUrl: String,
    defaultMaxValues: List<Int>,
    isFavorite: Boolean,
    ttsState: TtsPlaybackState,
    ttsReadingPopupText: String?,
    initialPageIndex: Int,
    noteRankScope: NoteRankScope,
    isSharing: Boolean,
    onNavigateBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShareClick: (selectedPageIndex: Int, titleExpanded: Boolean, jacketPainter: Painter?) -> Unit,
    onCoverClick: (jacketPainter: Painter?) -> Unit,
    onTtsClick: () -> Unit,
    onDismissTtsPopup: () -> Unit,
    onSelectNoteRankScope: (NoteRankScope) -> Unit,
    onNoRecordTipsClick: () -> Unit,
    onCopyText: (String) -> Unit,
    modifier: Modifier = Modifier,
    hideJacketForTransition: Boolean = false,
    onJacketBoundsChanged: (Rect) -> Unit = {}
) {
    val headerColor = remember(song.genre) {
        Color(SongDetailCalculator.resolveHeaderBackgroundArgb(song.genre))
    }
    val tabs = remember(song.charts.size) {
        SongDetailCalculator.tabTitles(song.charts.size)
    }
    val safeInitialPage = remember(song.charts.size, initialPageIndex) {
        if (song.charts.isEmpty()) 0 else initialPageIndex.coerceIn(0, song.charts.lastIndex)
    }
    val pagerState = rememberPagerState(
        initialPage = safeInitialPage,
        pageCount = { song.charts.size }
    )
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val jacketPainter = LocalMaimaiImageRenderer.current.rememberPainter(
        MaimaiImageSource.RemoteUrl(coverBaseUrl + song.imageUrl)
    )

    var titleExpanded by rememberSaveable { mutableStateOf(false) }
    var canToggleTitle by remember { mutableStateOf(false) }
    var headerHeightPx by remember { mutableIntStateOf(0) }
    var tabsHeightPx by remember { mutableIntStateOf(0) }
    var headerOffsetPx by remember { mutableFloatStateOf(0f) }
    val pageScrollStates = remember { mutableStateMapOf<Int, ScrollState>() }

    LaunchedEffect(headerHeightPx) {
        headerOffsetPx = headerOffsetPx.coerceIn(-headerHeightPx.toFloat(), 0f)
    }

    val isCollapsed by remember {
        derivedStateOf {
            headerHeightPx > 0 && -headerOffsetPx >= headerHeightPx * 0.8f
        }
    }

    fun consumeHeaderScroll(deltaY: Float): Float {
        if (headerHeightPx <= 0 || deltaY == 0f) return 0f
        val newOffset = (headerOffsetPx + deltaY).coerceIn(-headerHeightPx.toFloat(), 0f)
        val consumed = newOffset - headerOffsetPx
        headerOffsetPx = newOffset
        return consumed
    }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f) {
                    val consumed = consumeHeaderScroll(available.y)
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (available.y > 0f) {
                    val headerConsumed = consumeHeaderScroll(available.y)
                    return Offset(0f, headerConsumed)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (headerHeightPx <= 0 || available.y == 0f) return Velocity.Zero
                val canCollapse = available.y < 0f && headerOffsetPx > -headerHeightPx.toFloat()
                val canExpand = available.y > 0f && headerOffsetPx < 0f
                if (!canCollapse && !canExpand) return Velocity.Zero

                var lastValue = 0f
                var remainingVelocity = available.y
                AnimationState(
                    initialValue = 0f,
                    initialVelocity = available.y
                ).animateDecay(exponentialDecay()) {
                    val delta = value - lastValue
                    lastValue = value
                    val consumedDelta = consumeHeaderScroll(delta)
                    remainingVelocity = velocity
                    if (abs(delta - consumedDelta) > 0.5f) {
                        cancelAnimation()
                    }
                }
                return Velocity(0f, available.y - remainingVelocity)
            }
        }
    }

    val headerScrollableState = rememberScrollableState { delta ->
        val headerConsumed = consumeHeaderScroll(delta)
        if (delta < 0f) {
            val remaining = delta - headerConsumed
            if (remaining < 0f) {
                val pageConsumed = pageScrollStates[pagerState.currentPage]
                    ?.dispatchRawDelta(-remaining)
                    ?: 0f
                return@rememberScrollableState headerConsumed - pageConsumed
            }
        }
        headerConsumed
    }

    MaimaiTheme {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(headerColor)
                .windowInsetsPadding(
                    WindowInsets.statusBars.union(
                        WindowInsets.displayCutout.only(
                            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                        )
                    )
                )
        ) {
            // Pinned Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .background(headerColor)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_arrow_back),
                        contentDescription = stringResource(Res.string.navigate_back),
                        tint = MaimaiColors.PrimaryText,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isCollapsed) song.title else stringResource(Res.string.song_detail_title),
                    color = MaimaiColors.PrimaryText,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val shareEnabled = !pagerState.isScrollInProgress && song.charts.isNotEmpty() && !isSharing
                IconButton(
                    onClick = { onShareClick(pagerState.currentPage, titleExpanded, jacketPainter) },
                    enabled = shareEnabled
                ) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_song_detail_share),
                        contentDescription = stringResource(Res.string.song_detail_share),
                        tint = if (shareEnabled) {
                            MaimaiColors.PrimaryText
                        } else {
                            MaimaiColors.PrimaryText.copy(alpha = 0.38f)
                        },
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        painter = painterResource(
                            if (isFavorite) Res.drawable.ic_song_detail_favorite_filled
                            else Res.drawable.ic_song_detail_favorite_outline
                        ),
                        contentDescription = stringResource(
                            if (isFavorite) Res.string.song_detail_favorite_remove
                            else Res.string.song_detail_favorite_add
                        ),
                        tint = Color.Unspecified,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Fixed-origin Pager + Strictly Clipped Collapsing Header & Sticky Tabs Overlay
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaimaiColors.CanvasBackground)
                    .clipToBounds()
            ) {
                // Layer 1: Fixed-origin HorizontalPager (never moves or re-measures height on scroll)
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaimaiColors.CanvasBackground)
                        .nestedScroll(nestedScrollConnection)
                ) { page ->
                    val chartIndex = SongDetailCalculator.chartIndexForPage(song.charts.size, page)
                    val chart = song.charts.getOrNull(chartIndex)
                    val pageScrollState = rememberScrollState()
                    DisposableEffect(page, pageScrollState) {
                        pageScrollStates[page] = pageScrollState
                        onDispose {
                            if (pageScrollStates[page] === pageScrollState) {
                                pageScrollStates.remove(page)
                            }
                        }
                    }

                    if (chart != null) {
                        val visibleHeaderHeightPx = (
                            headerHeightPx + headerOffsetPx.coerceIn(-headerHeightPx.toFloat(), 0f)
                            ).roundToInt().coerceIn(0, headerHeightPx)
                        val topOverlayDp = with(density) {
                            (visibleHeaderHeightPx + tabsHeightPx).toDp()
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(pageScrollState)
                                .windowInsetsPadding(
                                    WindowInsets.navigationBars.union(
                                        WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                                    )
                                )
                        ) {
                            Spacer(modifier = Modifier.height(topOverlayDp))
                            SongChartContent(
                                song = song,
                                chart = chart,
                                defaultMaxValues = defaultMaxValues,
                                noteRankScope = noteRankScope,
                                includeFriendRanking = true,
                                animateNoteBars = true,
                                onSelectNoteRankScope = onSelectNoteRankScope,
                                onNoRecordTipsClick = onNoRecordTipsClick,
                                onCopyText = onCopyText
                            )
                        }
                    }
                }

                // Layer 2: Collapsing Parallax Header + Sticky Tab Bar overlay
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopStart)
                        .scrollable(
                            state = headerScrollableState,
                            orientation = Orientation.Vertical,
                            flingBehavior = ScrollableDefaults.flingBehavior()
                        )
                ) {
                    CollapsingParallaxHeader(
                        headerOffsetPx = { headerOffsetPx },
                        onHeaderHeightChanged = { measuredHeight ->
                            if (headerHeightPx != measuredHeight) {
                                headerHeightPx = measuredHeight
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(headerColor)
                    ) {
                        SongHeaderContent(
                            song = song,
                            aliases = aliases,
                            coverBaseUrl = coverBaseUrl,
                            titleExpanded = titleExpanded,
                            canToggleTitle = canToggleTitle,
                            ttsState = ttsState,
                            ttsReadingPopupText = ttsReadingPopupText,
                            jacketPainter = jacketPainter,
                            showTtsPopup = true,
                            onToggleTitleExpanded = { titleExpanded = !titleExpanded },
                            onCanToggleTitleChanged = { canToggleTitle = it },
                            onCoverClick = { onCoverClick(jacketPainter) },
                            onTtsClick = onTtsClick,
                            onDismissTtsPopup = onDismissTtsPopup,
                            onCopyText = onCopyText,
                            hideJacketForTransition = hideJacketForTransition,
                            onJacketBoundsChanged = onJacketBoundsChanged
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { tabsHeightPx = it.height }
                    ) {
                        SongDetailTabBar(
                            tabs = tabs,
                            selectedIndex = pagerState.currentPage,
                            onSelectTab = { index ->
                                scope.launch {
                                    pagerState.animateScrollToPage(index)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CollapsingParallaxHeader(
    headerOffsetPx: () -> Float,
    onHeaderHeightChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(
        content = content,
        modifier = modifier.clipToBounds()
    ) { measurables, constraints ->
        val headerPlaceable = measurables[0].measure(
            constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        )
        val fullHeight = headerPlaceable.height
        onHeaderHeightChanged(fullHeight)
        val clampedOffset = headerOffsetPx().coerceIn(-fullHeight.toFloat(), 0f)
        val visibleHeight = (fullHeight + clampedOffset)
            .roundToInt()
            .coerceIn(0, fullHeight)
        layout(headerPlaceable.width, visibleHeight) {
            val parallaxY = (clampedOffset * 0.65f).roundToInt()
            headerPlaceable.placeRelative(0, parallaxY)
        }
    }
}

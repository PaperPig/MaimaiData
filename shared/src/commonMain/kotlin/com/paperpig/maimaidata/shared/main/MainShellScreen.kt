package com.paperpig.maimaidata.shared.main

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.dx_rating_correlation
import com.paperpig.maimaidata.shared.resources.dx_song_list
import com.paperpig.maimaidata.shared.resources.ic_more_vert
import com.paperpig.maimaidata.shared.resources.ic_nav_rating_filled
import com.paperpig.maimaidata.shared.resources.ic_nav_rating_outline
import com.paperpig.maimaidata.shared.resources.ic_nav_song_list_filled
import com.paperpig.maimaidata.shared.resources.ic_nav_song_list_outline
import com.paperpig.maimaidata.shared.resources.ic_new_songs_priority_off
import com.paperpig.maimaidata.shared.resources.ic_new_songs_priority_on
import com.paperpig.maimaidata.shared.resources.ic_search
import com.paperpig.maimaidata.shared.resources.ic_view_agenda
import com.paperpig.maimaidata.shared.resources.ic_view_compact
import com.paperpig.maimaidata.shared.resources.more_options
import com.paperpig.maimaidata.shared.resources.prioritize_new_songs_off
import com.paperpig.maimaidata.shared.resources.prioritize_new_songs_on
import com.paperpig.maimaidata.shared.resources.search
import com.paperpig.maimaidata.shared.resources.settings
import com.paperpig.maimaidata.shared.resources.switch_to_compact_layout
import com.paperpig.maimaidata.shared.resources.switch_to_normal_layout
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiTheme
import com.paperpig.maimaidata.shared.update.AppUpdateInfo
import com.paperpig.maimaidata.shared.update.MainUpdateOverlay
import com.paperpig.maimaidata.shared.update.SongDataUpdateInfo
import com.paperpig.maimaidata.shared.update.SongDataUpdateProgress
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.cos

private val NavBarDividerColor = Color(0xFFEBEBEB)
private val NavBarInactiveColor = Color(0xFF757575)
private val NavBarIndicatorColor = Color(0x1FFA3582)
private val NavBarRippleColor = Color(0x22FA3582)
private val TabIconOvershootEasing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
// 对齐 Android ViewPropertyAnimator 默认 AccelerateDecelerateInterpolator
private val AccelerateDecelerateEasing = Easing { fraction ->
    ((cos((fraction + 1.0) * PI) / 2.0) + 0.5).toFloat()
}

@Composable
fun MainShellScreen(
    selectedTab: MainTab,
    isBottomBarVisible: Boolean,
    hasExplicitSearchSort: Boolean,
    prioritizeNewSongs: Boolean,
    isCompactSongList: Boolean,
    prioritizePulseTick: Int,
    switchLayoutPulseTick: Int,
    songDataUpdateProgress: SongDataUpdateProgress?,
    pendingAppUpdate: AppUpdateInfo?,
    pendingDataUpdate: SongDataUpdateInfo?,
    onSelectTab: (MainTab) -> Unit,
    onReselectTab: (MainTab) -> Unit,
    onTabHapticFeedback: () -> Unit,
    onTogglePrioritizeNewSongs: () -> Unit,
    onToggleSongListLayout: () -> Unit,
    onToggleSearchPanel: () -> Unit,
    onOpenSettings: () -> Unit,
    onDownloadAppUpdate: (String) -> Unit,
    onIgnoreAppUpdate: (String) -> Unit,
    onDismissAppUpdate: () -> Unit,
    onConfirmDataUpdate: (SongDataUpdateInfo) -> Unit,
    onDismissDataUpdate: () -> Unit,
    onBottomInsetsChanged: (bottomContentPaddingPx: Int, systemBottomInsetPx: Int) -> Unit,
    onImeVisibilityChanged: (Boolean) -> Unit,
    songListContent: @Composable (LazyListState) -> Unit,
    ratingContent: @Composable (ScrollState) -> Unit,
    modifier: Modifier = Modifier
) {
    MaimaiTheme {
        val density = LocalDensity.current
        val songListLazyListState = rememberLazyListState()
        val ratingScrollState = rememberScrollState()

        val navBottomInsetPx = WindowInsets.navigationBars.getBottom(density)
        val systemBottomInsetPx = maxOf(
            navBottomInsetPx,
            WindowInsets.displayCutout.getBottom(density)
        )
        val imeBottomInsetPx = WindowInsets.ime.getBottom(density)
        val isImeVisible = imeBottomInsetPx > 0

        var bottomBarHeightPx by remember { mutableIntStateOf(0) }
        val extraGapPx = with(density) { 8.dp.roundToPx() }
        val fallbackNavHeightPx = with(density) { 56.dp.roundToPx() } + systemBottomInsetPx
        val effectiveContentPaddingPx = if (bottomBarHeightPx > 0) {
            bottomBarHeightPx + extraGapPx
        } else {
            fallbackNavHeightPx
        }

        LaunchedEffect(isImeVisible) {
            onImeVisibilityChanged(isImeVisible)
        }
        LaunchedEffect(effectiveContentPaddingPx, systemBottomInsetPx) {
            onBottomInsetsChanged(effectiveContentPaddingPx, systemBottomInsetPx)
        }

        var menuExpanded by remember { mutableStateOf(false) }
        LaunchedEffect(selectedTab) {
            if (selectedTab != MainTab.RATING) {
                menuExpanded = false
            }
        }

        val targetBarTranslationY = if (isBottomBarVisible || isImeVisible) {
            0f
        } else {
            bottomBarHeightPx.toFloat()
        }
        val barTranslationY by animateFloatAsState(
            targetValue = targetBarTranslationY,
            animationSpec = tween(
                durationMillis = if (isBottomBarVisible) 220 else 180,
                easing = if (isBottomBarVisible) LinearOutSlowInEasing else FastOutLinearInEasing
            ),
            label = "main_bottom_bar_translation"
        )

        var songTabPulseTick by remember { mutableIntStateOf(0) }
        var ratingTabPulseTick by remember { mutableIntStateOf(0) }

        val prioritizeAlpha = remember { Animatable(1f) }
        var handledPrioritizePulse by remember { mutableIntStateOf(prioritizePulseTick) }
        LaunchedEffect(prioritizePulseTick) {
            if (prioritizePulseTick > handledPrioritizePulse) {
                handledPrioritizePulse = prioritizePulseTick
                prioritizeAlpha.snapTo(0.35f)
                prioritizeAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 180, easing = AccelerateDecelerateEasing)
                )
            }
        }

        val switchLayoutAlpha = remember { Animatable(1f) }
        var handledSwitchLayoutPulse by remember { mutableIntStateOf(switchLayoutPulseTick) }
        LaunchedEffect(switchLayoutPulseTick) {
            if (switchLayoutPulseTick > handledSwitchLayoutPulse) {
                handledSwitchLayoutPulse = switchLayoutPulseTick
                switchLayoutAlpha.snapTo(0.35f)
                switchLayoutAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 180, easing = AccelerateDecelerateEasing)
                )
            }
        }

        val songListTitle = stringResource(Res.string.dx_song_list)
        val ratingTitle = stringResource(Res.string.dx_rating_correlation)

        Column(modifier = modifier.fillMaxSize()) {
            // 统一顶栏：对齐 MaimaiTopBar 视觉规范，并抬高 zIndex 确保阴影和背景不被内容区覆盖
            Surface(
                color = MaimaiColors.BrandPrimary,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(1f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.statusBars.union(
                                WindowInsets.displayCutout.only(
                                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                                )
                            )
                        )
                        .heightIn(min = 56.dp)
                        .padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedTab == MainTab.SONG_LIST) songListTitle else ratingTitle,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    if (selectedTab == MainTab.SONG_LIST) {
                        if (!hasExplicitSearchSort) {
                            val newSongDesc = stringResource(
                                if (prioritizeNewSongs) {
                                    Res.string.prioritize_new_songs_on
                                } else {
                                    Res.string.prioritize_new_songs_off
                                }
                            )
                            IconButton(
                                onClick = onTogglePrioritizeNewSongs,
                                modifier = Modifier
                                    .testTag("main_action_prioritize_new")
                                    .graphicsLayer { alpha = prioritizeAlpha.value }
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (prioritizeNewSongs) {
                                            Res.drawable.ic_new_songs_priority_on
                                        } else {
                                            Res.drawable.ic_new_songs_priority_off
                                        }
                                    ),
                                    contentDescription = newSongDesc,
                                    tint = if (prioritizeNewSongs) {
                                        Color.White
                                    } else {
                                        Color.White.copy(alpha = 0.85f)
                                    },
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        val switchDesc = stringResource(
                            if (isCompactSongList) {
                                Res.string.switch_to_normal_layout
                            } else {
                                Res.string.switch_to_compact_layout
                            }
                        )
                        IconButton(
                            onClick = onToggleSongListLayout,
                            modifier = Modifier
                                .testTag("main_action_switch_layout")
                                .graphicsLayer { alpha = switchLayoutAlpha.value }
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (isCompactSongList) {
                                        Res.drawable.ic_view_agenda
                                    } else {
                                        Res.drawable.ic_view_compact
                                    }
                                ),
                                contentDescription = switchDesc,
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        IconButton(
                            onClick = onToggleSearchPanel,
                            modifier = Modifier.testTag("main_action_search")
                        ) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_search),
                                contentDescription = stringResource(Res.string.search),
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    } else {
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.testTag("main_action_more")
                            ) {
                                Icon(
                                    painter = painterResource(Res.drawable.ic_more_vert),
                                    contentDescription = stringResource(Res.string.more_options),
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(Res.string.settings)) },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenSettings()
                                    },
                                    modifier = Modifier.testTag("main_menu_settings")
                                )
                            }
                        }
                    }
                }
            }

            // 内容区 + 悬浮底栏 + 更新胶囊/弹窗浮层
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clipToBounds()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                                .union(WindowInsets.ime.only(WindowInsetsSides.Bottom))
                        )
                ) {
                    Crossfade(
                        targetState = selectedTab,
                        animationSpec = tween(durationMillis = 180),
                        label = "main_tab_crossfade"
                    ) { tab ->
                        when (tab) {
                            MainTab.SONG_LIST -> songListContent(songListLazyListState)
                            MainTab.RATING -> ratingContent(ratingScrollState)
                        }
                    }
                }

                // 曲库后台更新胶囊与启动更新弹窗浮层
                val bottomAreaPx = maxOf(bottomBarHeightPx, systemBottomInsetPx)
                val overlayBottomMarginDp = with(density) { (bottomAreaPx + extraGapPx).toDp() }
                val overlayMaxShiftPx = (bottomAreaPx - systemBottomInsetPx).coerceAtLeast(0)
                val overlayTranslationY = barTranslationY.coerceIn(0f, overlayMaxShiftPx.toFloat())
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.navigationBars
                                .union(WindowInsets.displayCutout)
                                .only(WindowInsetsSides.Horizontal)
                        )
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = overlayBottomMarginDp
                        )
                        .graphicsLayer { translationY = overlayTranslationY }
                ) {
                    MainUpdateOverlay(
                        progress = songDataUpdateProgress,
                        isImeVisible = isImeVisible,
                        pendingAppUpdate = pendingAppUpdate,
                        pendingDataUpdate = pendingDataUpdate,
                        onDownloadAppUpdate = onDownloadAppUpdate,
                        onIgnoreAppUpdate = onIgnoreAppUpdate,
                        onDismissAppUpdate = onDismissAppUpdate,
                        onConfirmDataUpdate = onConfirmDataUpdate,
                        onDismissDataUpdate = onDismissDataUpdate
                    )
                }

                // 紧凑无文字底栏（IME 弹出时隐藏）
                if (!isImeVisible) {
                    Surface(
                        color = Color.White,
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .onSizeChanged { bottomBarHeightPx = it.height }
                            .graphicsLayer { translationY = barTranslationY }
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.5.dp)
                                    .background(NavBarDividerColor)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .windowInsetsPadding(
                                        WindowInsets.navigationBars.union(
                                            WindowInsets.displayCutout.only(
                                                WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                                            )
                                        )
                                    )
                                    .heightIn(min = 48.dp)
                            ) {
                                MainBottomNavItem(
                                    selected = selectedTab == MainTab.SONG_LIST,
                                    filledIcon = Res.drawable.ic_nav_song_list_filled,
                                    outlineIcon = Res.drawable.ic_nav_song_list_outline,
                                    label = songListTitle,
                                    pulseTick = songTabPulseTick,
                                    onClick = {
                                        onTabHapticFeedback()
                                        songTabPulseTick++
                                        if (selectedTab == MainTab.SONG_LIST) {
                                            onReselectTab(MainTab.SONG_LIST)
                                        } else {
                                            onSelectTab(MainTab.SONG_LIST)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("main_tab_song_list")
                                )
                                MainBottomNavItem(
                                    selected = selectedTab == MainTab.RATING,
                                    filledIcon = Res.drawable.ic_nav_rating_filled,
                                    outlineIcon = Res.drawable.ic_nav_rating_outline,
                                    label = ratingTitle,
                                    pulseTick = ratingTabPulseTick,
                                    onClick = {
                                        onTabHapticFeedback()
                                        ratingTabPulseTick++
                                        if (selectedTab == MainTab.RATING) {
                                            onReselectTab(MainTab.RATING)
                                        } else {
                                            onSelectTab(MainTab.RATING)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("main_tab_rating")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainBottomNavItem(
    selected: Boolean,
    filledIcon: DrawableResource,
    outlineIcon: DrawableResource,
    label: String,
    pulseTick: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale = remember { Animatable(1f) }
    var handledPulse by remember { mutableIntStateOf(pulseTick) }
    LaunchedEffect(pulseTick) {
        if (pulseTick > handledPulse) {
            handledPulse = pulseTick
            scale.snapTo(0.86f)
            scale.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = TabIconOvershootEasing)
            )
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics {
                this.selected = selected
                contentDescription = label
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = NavBarRippleColor),
                role = Role.Tab,
                onClick = onClick
            )
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 56.dp, height = 32.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (selected) NavBarIndicatorColor else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(if (selected) filledIcon else outlineIcon),
                contentDescription = null,
                tint = if (selected) MaimaiColors.BrandPrimary else NavBarInactiveColor,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                    }
            )
        }
    }
}

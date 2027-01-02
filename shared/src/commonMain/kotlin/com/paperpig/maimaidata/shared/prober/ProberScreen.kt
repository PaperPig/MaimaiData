package com.paperpig.maimaidata.shared.prober

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.best50_export_count
import com.paperpig.maimaidata.shared.resources.best50_export_rendering
import com.paperpig.maimaidata.shared.resources.best50_export_saving
import com.paperpig.maimaidata.shared.resources.best50_export_title
import com.paperpig.maimaidata.shared.resources.best50_preview_preparing
import com.paperpig.maimaidata.shared.resources.best50_preview_title
import com.paperpig.maimaidata.shared.resources.common_confirm
import com.paperpig.maimaidata.shared.resources.diving_fish_prober
import com.paperpig.maimaidata.shared.resources.ic_best50_preview
import com.paperpig.maimaidata.shared.resources.ic_best50_save
import com.paperpig.maimaidata.shared.resources.lxns_prober
import com.paperpig.maimaidata.shared.resources.mismatching_data_content
import com.paperpig.maimaidata.shared.resources.mismatching_data_missing_songs
import com.paperpig.maimaidata.shared.resources.mismatching_data_title
import com.paperpig.maimaidata.shared.resources.new_version_15
import com.paperpig.maimaidata.shared.resources.old_version_35
import com.paperpig.maimaidata.shared.resources.save_best
import com.paperpig.maimaidata.shared.resources.view_best
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiImage
import com.paperpig.maimaidata.shared.ui.MaimaiImageSource
import com.paperpig.maimaidata.shared.ui.MaimaiTheme
import com.paperpig.maimaidata.shared.ui.MaimaiTopBar
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun ProberScreen(
    state: ProberUiState,
    onSelectTab: (ProberTab) -> Unit,
    onSongClick: (Int) -> Unit,
    onPreviewBest50: () -> Unit,
    onSaveBest50: () -> Unit,
    onDismissMismatchDialog: () -> Unit,
    onCancelExport: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    MaimaiTheme {
        val pagerState = rememberPagerState(
            initialPage = state.selectedTab.ordinal,
            pageCount = { 2 }
        )
        val scope = rememberCoroutineScope()

        LaunchedEffect(pagerState) {
            snapshotFlow { pagerState.currentPage }
                .distinctUntilChanged()
                .collect { page ->
                    val tab = if (page == 0) ProberTab.OLD_VERSION else ProberTab.NEW_VERSION
                    onSelectTab(tab)
                }
        }

        LaunchedEffect(state.selectedTab) {
            val targetPage = state.selectedTab.ordinal
            if (pagerState.currentPage != targetPage) {
                pagerState.animateScrollToPage(targetPage)
            }
        }

        Column(modifier = modifier.fillMaxSize()) {
            MaimaiTopBar(
                title = stringResource(
                    if (state.source == ProberSource.LXNS) {
                        Res.string.lxns_prober
                    } else {
                        Res.string.diving_fish_prober
                    }
                ),
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(
                        onClick = onPreviewBest50,
                        modifier = Modifier.testTag("prober_preview_button")
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_best50_preview),
                            contentDescription = stringResource(Res.string.view_best),
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    IconButton(
                        onClick = onSaveBest50,
                        modifier = Modifier.testTag("prober_save_button")
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_best50_save),
                            contentDescription = stringResource(Res.string.save_best),
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            )

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    ProberVersionTabBar(
                        selectedTab = state.selectedTab,
                        oldBest35RatingSum = state.oldBest35RatingSum,
                        newBest15RatingSum = state.newBest15RatingSum,
                        onSelectTab = { tab ->
                            onSelectTab(tab)
                            scope.launch {
                                pagerState.animateScrollToPage(tab.ordinal)
                            }
                        }
                    )

                    val listInsets = WindowInsets.navigationBars
                        .union(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                        )
                        .asPaddingValues()

                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) { page ->
                        val isOldVersion = page == 0
                        val cards = if (isOldVersion) state.oldVersionCards else state.newVersionCards
                        val dividerAfterIndex = if (isOldVersion) {
                            ProberRules.BEST_OLD_LIMIT - 1
                        } else {
                            ProberRules.BEST_NEW_LIMIT - 1
                        }
                        val showDivider = cards.size > dividerAfterIndex + 1

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = listInsets
                        ) {
                            itemsIndexed(
                                items = cards,
                                key = { index, item -> "${page}_${item.songId}_${item.levelIndex}_${item.isDxChart}_$index" }
                            ) { index, item ->
                                ProberRecordCard(
                                    item = item,
                                    onClick = { onSongClick(item.songId) }
                                )
                                if (showDivider && index == dividerAfterIndex) {
                                    ProberBestDivider(isOldVersion = isOldVersion)
                                }
                            }
                        }
                    }
                }

                if (state.isLoading) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 60.dp)
                            .size(40.dp)
                            .testTag("prober_loading_indicator")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                color = MaimaiColors.BrandPrimary,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        state.mismatchPreview?.let { preview ->
            ProberMismatchDialog(
                previewText = preview,
                onDismiss = onDismissMismatchDialog
            )
        }

        state.exportProgress?.let { progress ->
            Best50ExportProgressDialog(
                progress = progress,
                onCancel = onCancelExport
            )
        }
    }
}

@Composable
private fun ProberVersionTabBar(
    selectedTab: ProberTab,
    oldBest35RatingSum: Int,
    newBest15RatingSum: Int,
    onSelectTab: (ProberTab) -> Unit
) {
    val isOldSelected = selectedTab == ProberTab.OLD_VERSION

    Box(modifier = Modifier.fillMaxWidth()) {
        // 复刻 prober_version_bg.xml：上下 4dp 白边 + 中间 #FA3582 色带
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .height(40.dp)
                .background(Color.White)
                .padding(vertical = 4.dp)
                .background(MaimaiColors.BrandPrimary),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelectTab(ProberTab.OLD_VERSION) }
                    .testTag("prober_tab_old"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(Res.string.old_version_35, oldBest35RatingSum),
                    color = Color.White,
                    fontSize = 14.sp,
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .padding(vertical = 6.dp)
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = 0.45f))
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelectTab(ProberTab.NEW_VERSION) }
                    .testTag("prober_tab_new"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(Res.string.new_version_15, newBest15RatingSum),
                    color = Color.White,
                    fontSize = 14.sp,
                    maxLines = 1
                )
            }
        }

        // 悬浮三角形选中指示器
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.TopCenter
            ) {
                if (isOldSelected) {
                    MaimaiImage(
                        source = MaimaiImageSource.ProberTabIndicator,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.TopCenter
            ) {
                if (!isOldSelected) {
                    MaimaiImage(
                        source = MaimaiImageSource.ProberTabIndicator,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProberMismatchDialog(
    previewText: String,
    onDismiss: () -> Unit
) {
    val content = stringResource(Res.string.mismatching_data_content) +
        "\n\n" +
        stringResource(Res.string.mismatching_data_missing_songs, previewText)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaimaiColors.CardSurface,
        title = {
            Text(
                text = stringResource(Res.string.mismatching_data_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaimaiColors.PrimaryText
            )
        },
        text = {
            Text(
                text = content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaimaiColors.SecondaryText
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(Res.string.common_confirm),
                    color = MaimaiColors.BrandPrimary
                )
            }
        }
    )
}

@Composable
private fun Best50ExportProgressDialog(
    progress: Best50ExportProgressState,
    onCancel: () -> Unit
) {
    val titleRes = if (progress.mode == Best50ExportMode.PREVIEW) {
        Res.string.best50_preview_title
    } else {
        Res.string.best50_export_title
    }
    val statusRes = when (progress.stage) {
        Best50ExportStage.RENDERING -> Res.string.best50_export_rendering
        Best50ExportStage.PREPARING_PREVIEW -> Res.string.best50_preview_preparing
        Best50ExportStage.SAVING -> Res.string.best50_export_saving
    }
    val fraction = if (progress.total > 0) {
        (progress.rendered.toFloat() / progress.total.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Dialog(
        onDismissRequest = {
            if (progress.cancelable) {
                onCancel()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = progress.cancelable,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaimaiColors.CardSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaimaiColors.PrimaryText
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(statusRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaimaiColors.SecondaryText,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = stringResource(
                            Res.string.best50_export_count,
                            progress.rendered,
                            progress.total
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaimaiColors.PrimaryDark
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                LinearProgressIndicator(
                    progress = { fraction },
                    color = MaimaiColors.BrandPrimary,
                    trackColor = MaimaiColors.BrandPrimary.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                )
            }
        }
    }
}

package com.paperpig.maimaidata.shared.checklist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.name_plate_achieved
import com.paperpig.maimaidata.shared.resources.version_check_no_sss_plate
import com.paperpig.maimaidata.shared.resources.version_check_target_ap
import com.paperpig.maimaidata.shared.resources.version_check_target_fc
import com.paperpig.maimaidata.shared.resources.version_check_target_fdx
import com.paperpig.maimaidata.shared.resources.version_check_target_sss
import com.paperpig.maimaidata.shared.resources.version_song_mark_combo
import com.paperpig.maimaidata.shared.resources.version_song_mark_current
import com.paperpig.maimaidata.shared.resources.version_song_mark_rank
import com.paperpig.maimaidata.shared.resources.version_song_mark_sync
import com.paperpig.maimaidata.shared.ui.MaimaiCard
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiImage
import com.paperpig.maimaidata.shared.ui.MaimaiImageSource
import org.jetbrains.compose.resources.stringResource

private val DimmedJacketColorFilter = ColorFilter.tint(Color(0x80808080), BlendMode.SrcAtop)

@Composable
internal fun ChecklistDisplayModeButton(
    displayMode: CheckDisplayMode,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val modeLabel = when (displayMode) {
        CheckDisplayMode.RANK -> stringResource(Res.string.version_song_mark_rank)
        CheckDisplayMode.COMBO -> stringResource(Res.string.version_song_mark_combo)
        CheckDisplayMode.SYNC -> stringResource(Res.string.version_song_mark_sync)
    }
    Button(
        onClick = onToggle,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaimaiColors.BrandPrimary,
            contentColor = Color.White
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = modifier
    ) {
        Text(
            text = stringResource(Res.string.version_song_mark_current, modeLabel),
            maxLines = 1
        )
    }
}

@Composable
internal fun ChecklistSongGrid(
    gridState: LazyGridState,
    headerTitle: String,
    headerScope: String?,
    pageData: ChecklistPageData,
    displayMode: CheckDisplayMode,
    coverBaseUrl: String,
    onSongClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val layoutDirection = LocalLayoutDirection.current
    val safeInsets = WindowInsets.navigationBars
        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        .asPaddingValues()

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = 60.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        contentPadding = PaddingValues(
            start = 12.dp + safeInsets.calculateLeftPadding(layoutDirection),
            end = 12.dp + safeInsets.calculateRightPadding(layoutDirection),
            top = 8.dp,
            bottom = 12.dp + safeInsets.calculateBottomPadding()
        ),
        modifier = modifier.fillMaxSize()
    ) {
        item(
            key = "checklist_progress_header",
            span = { GridItemSpan(maxLineSpan) }
        ) {
            ChecklistProgressHeaderCard(
                title = headerTitle,
                scopeLabel = headerScope,
                summary = pageData.progress,
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }

        pageData.groups.forEach { group ->
            item(
                key = "group_${group.header}",
                span = { GridItemSpan(maxLineSpan) }
            ) {
                ChecklistGroupHeader(title = group.header)
            }
            items(
                items = group.items,
                key = { item -> "song_${group.header}_${item.songId}_${item.levelIndex}" }
            ) { item ->
                ChecklistSongTile(
                    item = item,
                    displayMode = displayMode,
                    coverBaseUrl = coverBaseUrl,
                    onClick = { onSongClick(item.songId) }
                )
            }
        }
    }
}

@Composable
private fun ChecklistProgressHeaderCard(
    title: String,
    scopeLabel: String?,
    summary: ChecklistProgressSummary,
    modifier: Modifier = Modifier
) {
    MaimaiCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaimaiColors.PrimaryText,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() }
                )
                if (scopeLabel != null) {
                    Text(
                        text = scopeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaimaiColors.SecondaryText
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChecklistMetricCard(
                    metric = summary.sss,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                ChecklistMetricCard(
                    metric = summary.fc,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChecklistMetricCard(
                    metric = summary.ap,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                ChecklistMetricCard(
                    metric = summary.fdx,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun ChecklistMetricCard(
    metric: ChecklistMetric,
    modifier: Modifier = Modifier
) {
    val label = when (metric.target) {
        ChecklistMetricTarget.SSS -> stringResource(Res.string.version_check_target_sss)
        ChecklistMetricTarget.FC -> stringResource(Res.string.version_check_target_fc)
        ChecklistMetricTarget.AP -> stringResource(Res.string.version_check_target_ap)
        ChecklistMetricTarget.FDX -> stringResource(Res.string.version_check_target_fdx)
    }
    val fraction = if (metric.total > 0) {
        (metric.completed.toFloat() / metric.total.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        color = MaimaiColors.StatusBoxSurface,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaimaiColors.PrimaryText,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(
                        Res.string.name_plate_achieved,
                        metric.completed,
                        metric.total
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaimaiColors.SecondaryText
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaimaiColors.ProgressTrack)
            ) {
                if (fraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaimaiColors.BrandPrimary)
                    )
                }
            }
            if (metric.plates.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                metric.plates.forEachIndexed { index, plate ->
                    if (index > 0) {
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                    MaimaiImage(
                        source = MaimaiImageSource.VersionPlate(plate.assetKey),
                        contentDescription = plate.contentDescription,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(30.dp)
                    )
                }
            } else if (metric.showNoPlateNotice) {
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 30.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = stringResource(Res.string.version_check_no_sss_plate),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaimaiColors.SecondaryText
                    )
                }
            }
        }
    }
}

@Composable
private fun ChecklistGroupHeader(title: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 4.dp)
    ) {
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = MaimaiColors.PrimaryText,
            modifier = Modifier
                .padding(vertical = 4.dp)
                .semantics { heading() }
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MaimaiColors.BrandPrimary)
        )
    }
}

@Composable
private fun ChecklistSongTile(
    item: ChecklistTileItem,
    displayMode: CheckDisplayMode,
    coverBaseUrl: String,
    onClick: () -> Unit
) {
    val borderColor = when (item.levelIndex) {
        0 -> MaimaiColors.DifficultyBasic
        1 -> MaimaiColors.DifficultyAdvanced
        2 -> MaimaiColors.DifficultyExpert
        3 -> MaimaiColors.DifficultyMaster
        4 -> MaimaiColors.DifficultyReMasterBorder
        else -> Color.Transparent
    }
    val record = item.record

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(borderColor)
            .clickable(onClick = onClick)
            .padding(2.dp)
    ) {
        MaimaiImage(
            source = MaimaiImageSource.RemoteUrl(coverBaseUrl + item.imageUrl),
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            colorFilter = if (record != null) DimmedJacketColorFilter else null,
            modifier = Modifier.fillMaxSize()
        )
        if (item.showDxBadge) {
            MaimaiImage(
                source = MaimaiImageSource.DeluxeBadge,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(width = 38.dp, height = 12.dp)
            )
        }
        if (record != null) {
            val markSource = when (displayMode) {
                CheckDisplayMode.RANK -> MaimaiImageSource.RecordRank(record.rate)
                CheckDisplayMode.COMBO -> MaimaiImageSource.RecordFc(record.fc)
                CheckDisplayMode.SYNC -> MaimaiImageSource.RecordFs(record.fs)
            }
            val markModifier = if (displayMode == CheckDisplayMode.RANK) {
                Modifier.size(width = 50.dp, height = 22.dp)
            } else {
                Modifier.size(30.dp)
            }
            MaimaiImage(
                source = markSource,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = markModifier.align(Alignment.Center)
            )
        }
    }
}

package com.paperpig.maimaidata.shared.checklist

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.ic_chevron_left
import com.paperpig.maimaidata.shared.resources.ic_chevron_right
import com.paperpig.maimaidata.shared.resources.level_check_next
import com.paperpig.maimaidata.shared.resources.level_check_previous
import com.paperpig.maimaidata.shared.resources.level_check_progress
import com.paperpig.maimaidata.shared.resources.level_query
import com.paperpig.maimaidata.shared.resources.search_level_string
import com.paperpig.maimaidata.shared.ui.MaimaiCard
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiTheme
import com.paperpig.maimaidata.shared.ui.MaimaiTopBar
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LevelCheckScreen(
    levels: List<String>,
    selectedLevelIndex: Int,
    onSelectLevelIndex: (Int) -> Unit,
    displayMode: CheckDisplayMode,
    onToggleDisplayMode: () -> Unit,
    pageData: ChecklistPageData,
    coverBaseUrl: String,
    onSongClick: (Int) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    MaimaiTheme {
        val safeIndex = selectedLevelIndex.coerceIn(levels.indices)
        val gridState = rememberLazyGridState()
        var lastScrolledIndex by rememberSaveable { mutableIntStateOf(safeIndex) }

        LaunchedEffect(safeIndex) {
            if (lastScrolledIndex != safeIndex) {
                lastScrolledIndex = safeIndex
                gridState.scrollToItem(0)
            }
        }

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaimaiColors.CanvasBackground)
        ) {
            MaimaiTopBar(
                title = stringResource(Res.string.level_query),
                onNavigateBack = onNavigateBack
            )

            MaimaiCard(
                modifier = Modifier
                    .windowInsetsPadding(
                        WindowInsets.navigationBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Horizontal)
                    )
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(Res.string.search_level_string, levels[safeIndex]),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaimaiColors.PrimaryText,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        ChecklistDisplayModeButton(
                            displayMode = displayMode,
                            onToggle = onToggleDisplayMode
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedIconButton(
                            onClick = {
                                if (safeIndex > 0) onSelectLevelIndex(safeIndex - 1)
                            },
                            enabled = safeIndex > 0,
                            border = BorderStroke(
                                1.dp,
                                if (safeIndex > 0) MaimaiColors.ControlOutline else MaimaiColors.CardStroke
                            ),
                            colors = IconButtonDefaults.outlinedIconButtonColors(
                                contentColor = MaimaiColors.PrimaryText,
                                disabledContentColor = MaimaiColors.CardStroke
                            ),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_chevron_left),
                                contentDescription = stringResource(Res.string.level_check_previous),
                                tint = if (safeIndex > 0) MaimaiColors.SecondaryText else MaimaiColors.CardStroke
                            )
                        }

                        Slider(
                            value = safeIndex.toFloat(),
                            onValueChange = { value ->
                                val newIndex = value.roundToInt().coerceIn(levels.indices)
                                if (newIndex != safeIndex) {
                                    onSelectLevelIndex(newIndex)
                                }
                            },
                            valueRange = 0f..levels.lastIndex.toFloat(),
                            steps = (levels.size - 2).coerceAtLeast(0),
                            thumb = {
                                Surface(
                                    shape = CircleShape,
                                    color = MaimaiColors.BrandPrimary,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                ) {}
                            },
                            track = { sliderState ->
                                val range = sliderState.valueRange
                                val span = (range.endInclusive - range.start).coerceAtLeast(1f)
                                val fraction = ((sliderState.value - range.start) / span).coerceIn(0f, 1f)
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
                            },
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                        )

                        OutlinedIconButton(
                            onClick = {
                                if (safeIndex < levels.lastIndex) onSelectLevelIndex(safeIndex + 1)
                            },
                            enabled = safeIndex < levels.lastIndex,
                            border = BorderStroke(
                                1.dp,
                                if (safeIndex < levels.lastIndex) MaimaiColors.ControlOutline else MaimaiColors.CardStroke
                            ),
                            colors = IconButtonDefaults.outlinedIconButtonColors(
                                contentColor = MaimaiColors.PrimaryText,
                                disabledContentColor = MaimaiColors.CardStroke
                            ),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_chevron_right),
                                contentDescription = stringResource(Res.string.level_check_next),
                                tint = if (safeIndex < levels.lastIndex) MaimaiColors.SecondaryText else MaimaiColors.CardStroke
                            )
                        }
                    }
                }
            }

            ChecklistSongGrid(
                gridState = gridState,
                headerTitle = stringResource(Res.string.level_check_progress),
                headerScope = null,
                pageData = pageData,
                displayMode = displayMode,
                coverBaseUrl = coverBaseUrl,
                onSongClick = onSongClick,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

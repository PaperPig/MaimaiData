package com.paperpig.maimaidata.shared.checklist

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.ic_expand_more
import com.paperpig.maimaidata.shared.resources.version_check_master_scope
import com.paperpig.maimaidata.shared.resources.version_check_plates
import com.paperpig.maimaidata.shared.resources.version_query
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiImage
import com.paperpig.maimaidata.shared.ui.MaimaiImageSource
import com.paperpig.maimaidata.shared.ui.MaimaiTheme
import com.paperpig.maimaidata.shared.ui.MaimaiTopBar
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun VersionCheckScreen(
    versions: List<VersionSpec>,
    selectedVersionIndex: Int,
    onSelectVersionIndex: (Int) -> Unit,
    displayMode: CheckDisplayMode,
    onToggleDisplayMode: () -> Unit,
    pageData: ChecklistPageData,
    coverBaseUrl: String,
    onSongClick: (Int) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    MaimaiTheme {
        val safeIndex = selectedVersionIndex.coerceIn(versions.indices)
        val currentVersion = versions[safeIndex]
        val gridState = rememberLazyGridState()
        var lastScrolledIndex by rememberSaveable { mutableIntStateOf(safeIndex) }
        var menuExpanded by remember { mutableStateOf(false) }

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
                title = stringResource(Res.string.version_query),
                onNavigateBack = onNavigateBack
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.navigationBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Horizontal)
                    )
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        color = MaimaiColors.CardSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaimaiColors.CardStroke),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { menuExpanded = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MaimaiImage(
                                source = MaimaiImageSource.VersionLogo(currentVersion.logoKey),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(width = 64.dp, height = 36.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = currentVersion.versionName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaimaiColors.PrimaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                painter = painterResource(Res.drawable.ic_expand_more),
                                contentDescription = null,
                                tint = MaimaiColors.SecondaryText
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = MaimaiColors.CardSurface,
                        modifier = Modifier.heightIn(max = 420.dp)
                    ) {
                        versions.forEachIndexed { index, version ->
                            val isSelected = index == safeIndex
                            DropdownMenuItem(
                                modifier = if (isSelected) {
                                    Modifier.background(MaimaiColors.GreatSurface)
                                } else {
                                    Modifier
                                },
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        MaimaiImage(
                                            source = MaimaiImageSource.VersionLogo(version.logoKey),
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(width = 64.dp, height = 36.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = version.versionName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isSelected) {
                                                MaimaiColors.BrandPrimary
                                            } else {
                                                MaimaiColors.PrimaryText
                                            },
                                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                onClick = {
                                    menuExpanded = false
                                    if (index != safeIndex) {
                                        onSelectVersionIndex(index)
                                    }
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                ChecklistDisplayModeButton(
                    displayMode = displayMode,
                    onToggle = onToggleDisplayMode
                )
            }

            ChecklistSongGrid(
                gridState = gridState,
                headerTitle = stringResource(Res.string.version_check_plates),
                headerScope = stringResource(Res.string.version_check_master_scope),
                pageData = pageData,
                displayMode = displayMode,
                coverBaseUrl = coverBaseUrl,
                onSongClick = onSongClick,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

package com.paperpig.maimaidata.shared.songlist

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.favor
import com.paperpig.maimaidata.shared.resources.ic_expand_more
import com.paperpig.maimaidata.shared.resources.ic_search_clear
import com.paperpig.maimaidata.shared.resources.ic_search_history_delete
import com.paperpig.maimaidata.shared.resources.ic_search_lens
import com.paperpig.maimaidata.shared.resources.ic_search_sort_ascending
import com.paperpig.maimaidata.shared.resources.ic_search_sort_descending
import com.paperpig.maimaidata.shared.resources.level_ds_select
import com.paperpig.maimaidata.shared.resources.search
import com.paperpig.maimaidata.shared.resources.search_clear_input
import com.paperpig.maimaidata.shared.resources.search_hint
import com.paperpig.maimaidata.shared.resources.search_history
import com.paperpig.maimaidata.shared.resources.search_level_string
import com.paperpig.maimaidata.shared.resources.search_panel_clear_history
import com.paperpig.maimaidata.shared.resources.search_reset
import com.paperpig.maimaidata.shared.resources.search_sort_ascending
import com.paperpig.maimaidata.shared.resources.search_sort_bpm
import com.paperpig.maimaidata.shared.resources.search_sort_break
import com.paperpig.maimaidata.shared.resources.search_sort_descending
import com.paperpig.maimaidata.shared.resources.search_sort_expert
import com.paperpig.maimaidata.shared.resources.search_sort_hold
import com.paperpig.maimaidata.shared.resources.search_sort_label
import com.paperpig.maimaidata.shared.resources.search_sort_master
import com.paperpig.maimaidata.shared.resources.search_sort_remaster
import com.paperpig.maimaidata.shared.resources.search_sort_slide
import com.paperpig.maimaidata.shared.resources.search_sort_song_id
import com.paperpig.maimaidata.shared.resources.search_sort_tap
import com.paperpig.maimaidata.shared.resources.search_sort_total
import com.paperpig.maimaidata.shared.resources.search_sort_touch
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val PANEL_ANIM_MILLIS = 300
private const val SECTION_ANIM_MILLIS = 150
private val ChipShape = RoundedCornerShape(8.dp)
private val ControlShape = RoundedCornerShape(12.dp)
private val InputShape = RoundedCornerShape(14.dp)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SongSearchPanel(
    state: SongSearchState,
    onSearch: (SongSearchRequest) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 滚动状态放在 AnimatedVisibility 外层，收起再展开时保持上次滚动位置。
    val scrollState = rememberScrollState()

    // 外层 Box 将调用方传入的 fillMaxSize 约束重置为松弛高度，避免 AnimatedVisibility 被强行钳制为全高而失去展开/收起动画。
    Box(modifier = modifier) {
        AnimatedVisibility(
            visible = state.visible,
            enter = expandVertically(
                animationSpec = tween(durationMillis = PANEL_ANIM_MILLIS, easing = FastOutSlowInEasing),
                expandFrom = Alignment.Top,
                clip = true
            ),
            exit = shrinkVertically(
                animationSpec = tween(durationMillis = PANEL_ANIM_MILLIS, easing = FastOutSlowInEasing),
                shrinkTowards = Alignment.Top,
                clip = true
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
        val density = LocalDensity.current
        val focusManager = LocalFocusManager.current
        val keyboardController = LocalSoftwareKeyboardController.current
        val bottomInsetDp = with(density) { state.bottomInsetPx.toDp() }
        val triggerSearch = {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            onSearch(state.toSearchRequest())
        }

        Surface(
            color = Color.White,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { focusManager.clearFocus() }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .windowInsetsPadding(
                        WindowInsets.navigationBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Horizontal)
                    )
                    .padding(
                        start = 12.dp,
                        top = 12.dp,
                        end = 12.dp,
                        bottom = 12.dp + bottomInsetDp
                    )
            ) {
                SearchInputField(
                    query = state.query,
                    onQueryChange = { state.query = it },
                    onSearchAction = triggerSearch
                )

                AnimatedVisibility(
                    visible = state.history.isNotEmpty(),
                    enter = expandVertically(tween(SECTION_ANIM_MILLIS)) + fadeIn(tween(SECTION_ANIM_MILLIS)),
                    exit = shrinkVertically(tween(SECTION_ANIM_MILLIS)) + fadeOut(tween(SECTION_ANIM_MILLIS))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(Res.string.search_history),
                                fontSize = 14.sp,
                                color = MaimaiColors.PrimaryText,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(
                                        role = Role.Button,
                                        onClick = onClearHistory
                                    )
                                    .padding(6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(Res.drawable.ic_search_history_delete),
                                    contentDescription = stringResource(Res.string.search_panel_clear_history),
                                    tint = Color.Unspecified,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            maxLines = 2,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            state.history.forEach { historyItem ->
                                Surface(
                                    color = SongListColors.SearchChipNeutral,
                                    shape = ChipShape,
                                    modifier = Modifier
                                        .widthIn(max = 150.dp)
                                        .clip(ChipShape)
                                        .clickable {
                                            state.query = historyItem
                                            triggerSearch()
                                        }
                                ) {
                                    Text(
                                        text = historyItem,
                                        fontSize = 14.sp,
                                        color = MaimaiColors.UpdateLabelText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                SearchSectionDivider(modifier = Modifier.padding(top = 8.dp))

                val levelDisplay = if (state.useDsFilter) {
                    SongListRules.formatDs(state.selectedDs)
                } else {
                    state.selectedLevel
                }
                Text(
                    text = stringResource(Res.string.search_level_string, levelDisplay),
                    fontSize = 18.sp,
                    color = MaimaiColors.PrimaryText,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(Res.string.level_ds_select),
                        fontSize = 14.sp,
                        color = MaimaiColors.PrimaryText
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = state.useDsFilter,
                        onCheckedChange = { state.useDsFilter = it }
                    )
                }

                AnimatedContent(
                    targetState = state.useDsFilter,
                    transitionSpec = {
                        (fadeIn(tween(SECTION_ANIM_MILLIS)) + expandVertically(tween(SECTION_ANIM_MILLIS))) togetherWith
                            (fadeOut(tween(SECTION_ANIM_MILLIS)) + shrinkVertically(tween(SECTION_ANIM_MILLIS)))
                    },
                    label = "level_ds_slider_mode"
                ) { useDs ->
                    if (useDs) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SearchSlider(
                                value = state.dsInt.toFloat(),
                                valueRange = SongSearchCatalog.DS_INT_MIN.toFloat()..SongSearchCatalog.DS_INT_MAX.toFloat(),
                                steps = SongSearchCatalog.DS_INT_MAX - SongSearchCatalog.DS_INT_MIN - 1,
                                onValueChange = { value ->
                                    state.dsInt = value.roundToInt().coerceIn(
                                        SongSearchCatalog.DS_INT_MIN,
                                        SongSearchCatalog.DS_INT_MAX
                                    )
                                }
                            )
                            SearchSlider(
                                value = state.dsDecimal.toFloat(),
                                valueRange = SongSearchCatalog.DS_DECIMAL_MIN.toFloat()..SongSearchCatalog.DS_DECIMAL_MAX.toFloat(),
                                steps = SongSearchCatalog.DS_DECIMAL_MAX - SongSearchCatalog.DS_DECIMAL_MIN - 1,
                                onValueChange = { value ->
                                    state.dsDecimal = value.roundToInt().coerceIn(
                                        SongSearchCatalog.DS_DECIMAL_MIN,
                                        SongSearchCatalog.DS_DECIMAL_MAX
                                    )
                                }
                            )
                        }
                    } else {
                        SearchSlider(
                            value = state.levelIndex.toFloat(),
                            valueRange = 0f..SongSearchCatalog.LEVELS.lastIndex.toFloat(),
                            steps = (SongSearchCatalog.LEVELS.size - 2).coerceAtLeast(0),
                            onValueChange = { value ->
                                state.levelIndex = value.roundToInt().coerceIn(SongSearchCatalog.LEVELS.indices)
                            }
                        )
                    }
                }

                SortControlRow(
                    selectedOption = state.sortOption,
                    ascending = state.ascending,
                    onSelectOption = { state.sortOption = it },
                    onToggleDirection = { state.ascending = !state.ascending },
                    modifier = Modifier.padding(top = 8.dp)
                )

                SearchSectionDivider(modifier = Modifier.padding(top = 8.dp))

                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SongSearchCatalog.GENRES.forEach { genre ->
                        SearchFilterChip(
                            label = genre.label,
                            selected = genre.value in state.selectedGenres,
                            contentDescription = genre.contentDescription,
                            onToggle = { state.toggleGenre(genre.value) }
                        )
                    }
                }

                SearchSectionDivider(modifier = Modifier.padding(top = 8.dp))

                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SongSearchCatalog.VERSIONS.forEach { version ->
                        SearchFilterChip(
                            label = version.label,
                            selected = version.value in state.selectedVersions,
                            contentDescription = version.contentDescription,
                            onToggle = { state.toggleVersion(version.value) }
                        )
                    }
                }

                SearchSectionDivider(modifier = Modifier.padding(top = 8.dp))

                SearchFilterChip(
                    label = stringResource(Res.string.favor),
                    selected = state.favoritesOnly,
                    contentDescription = null,
                    onToggle = { state.favoritesOnly = !state.favoritesOnly },
                    modifier = Modifier.padding(top = 6.dp)
                )

                SearchSectionDivider(modifier = Modifier.padding(top = 8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { state.reset() },
                        shape = ControlShape,
                        border = BorderStroke(1.dp, MaimaiColors.BrandPrimary),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaimaiColors.BrandPrimary
                        ),
                        modifier = Modifier
                            .weight(2f)
                            .heightIn(min = 44.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.search_reset),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = triggerSearch,
                        shape = ControlShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaimaiColors.BrandPrimary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(3f)
                            .heightIn(min = 44.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.search),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun SearchInputField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearchAction: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val backgroundColor = if (isFocused) Color.White else MaimaiColors.StatusBoxSurface
    val borderColor = if (isFocused) MaimaiColors.BrandPrimary else MaimaiColors.CardStroke

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(InputShape)
            .background(backgroundColor)
            .border(1.dp, borderColor, InputShape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(Res.drawable.ic_search_lens),
            contentDescription = null,
            tint = MaimaiColors.BrandPrimary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(Res.string.search_hint),
                    fontSize = 16.sp,
                    color = MaimaiColors.SecondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 16.sp,
                    color = MaimaiColors.PrimaryText
                ),
                cursorBrush = SolidColor(MaimaiColors.BrandPrimary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchAction() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { isFocused = it.isFocused }
            )
        }
        if (query.isNotEmpty()) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                painter = painterResource(Res.drawable.ic_search_clear),
                contentDescription = stringResource(Res.string.search_clear_input),
                tint = Color.Unspecified,
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .clickable(
                        role = Role.Button,
                        onClick = { onQueryChange("") }
                    )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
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
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun SortControlRow(
    selectedOption: SongSortOption,
    ascending: Boolean,
    onSelectOption: (SongSortOption) -> Unit,
    onToggleDirection: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(Res.string.search_sort_label),
            fontSize = 14.sp,
            color = MaimaiColors.SecondaryText
        )
        Spacer(modifier = Modifier.width(8.dp))

        Box(modifier = Modifier.weight(1f)) {
            Surface(
                color = MaimaiColors.StatusBoxSurface,
                shape = ControlShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(ControlShape)
                    .clickable { menuExpanded = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = sortOptionLabel(selectedOption),
                        fontSize = 14.sp,
                        color = MaimaiColors.PrimaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        painter = painterResource(Res.drawable.ic_expand_more),
                        contentDescription = null,
                        tint = MaimaiColors.SecondaryText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = MaimaiColors.CardSurface,
                modifier = Modifier.heightIn(max = 360.dp)
            ) {
                SongSortOption.entries.forEach { option ->
                    val isSelected = option == selectedOption
                    DropdownMenuItem(
                        modifier = if (isSelected) {
                            Modifier.background(MaimaiColors.GreatSurface)
                        } else {
                            Modifier
                        },
                        text = {
                            Text(
                                text = sortOptionLabel(option),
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
                        },
                        onClick = {
                            menuExpanded = false
                            onSelectOption(option)
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        val interactionSource = remember { MutableInteractionSource() }
        Surface(
            color = SongListColors.SearchChipNeutral,
            shape = ControlShape,
            modifier = Modifier
                .widthIn(min = 84.dp)
                .heightIn(min = 44.dp)
                .clip(ControlShape)
                .toggleable(
                    value = ascending,
                    interactionSource = interactionSource,
                    indication = androidx.compose.foundation.LocalIndication.current,
                    role = Role.Checkbox,
                    onValueChange = { onToggleDirection() }
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(
                        if (ascending) {
                            Res.drawable.ic_search_sort_ascending
                        } else {
                            Res.drawable.ic_search_sort_descending
                        }
                    ),
                    contentDescription = null,
                    tint = MaimaiColors.PrimaryDark,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(
                        if (ascending) Res.string.search_sort_ascending else Res.string.search_sort_descending
                    ),
                    fontSize = 14.sp,
                    color = MaimaiColors.UpdateLabelText,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SearchFilterChip(
    label: String,
    selected: Boolean,
    contentDescription: String?,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backgroundColor = if (selected) {
        MaimaiColors.BrandPrimary.copy(alpha = 0.12f)
    } else {
        SongListColors.SearchChipNeutral
    }
    val textColor = if (selected) {
        MaimaiColors.BrandPrimary
    } else {
        MaimaiColors.UpdateLabelText
    }
    val semanticsModifier = if (contentDescription != null && contentDescription != label) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }

    Surface(
        color = backgroundColor,
        shape = ChipShape,
        modifier = modifier
            .then(semanticsModifier)
            .heightIn(min = 28.dp)
            .clip(ChipShape)
            .toggleable(
                value = selected,
                role = Role.Checkbox,
                onValueChange = { onToggle() }
            )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 14.sp,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SearchSectionDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 0.5.dp,
        color = SongListColors.SearchDivider
    )
}

@Composable
private fun sortOptionLabel(option: SongSortOption): String = when (option) {
    SongSortOption.ID -> stringResource(Res.string.search_sort_song_id)
    SongSortOption.EXPERT -> stringResource(Res.string.search_sort_expert)
    SongSortOption.MASTER -> stringResource(Res.string.search_sort_master)
    SongSortOption.REMASTER -> stringResource(Res.string.search_sort_remaster)
    SongSortOption.BPM -> stringResource(Res.string.search_sort_bpm)
    SongSortOption.TOTAL -> stringResource(Res.string.search_sort_total)
    SongSortOption.TAP -> stringResource(Res.string.search_sort_tap)
    SongSortOption.HOLD -> stringResource(Res.string.search_sort_hold)
    SongSortOption.SLIDE -> stringResource(Res.string.search_sort_slide)
    SongSortOption.TOUCH -> stringResource(Res.string.search_sort_touch)
    SongSortOption.BREAK -> stringResource(Res.string.search_sort_break)
}

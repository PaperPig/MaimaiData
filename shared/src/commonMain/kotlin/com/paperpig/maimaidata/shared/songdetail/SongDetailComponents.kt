package com.paperpig.maimaidata.shared.songdetail

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.paperpig.maimaidata.shared.judgment.DxJudgmentLoss
import com.paperpig.maimaidata.shared.judgment.JudgmentLossTable
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.add_version
import com.paperpig.maimaidata.shared.resources.bpm
import com.paperpig.maimaidata.shared.resources.design
import com.paperpig.maimaidata.shared.resources.finale_full_achievement
import com.paperpig.maimaidata.shared.resources.fit_diff
import com.paperpig.maimaidata.shared.resources.genre
import com.paperpig.maimaidata.shared.resources.ic_tts_play
import com.paperpig.maimaidata.shared.resources.no_record
import com.paperpig.maimaidata.shared.resources.play_title
import com.paperpig.maimaidata.shared.resources.song_alias
import com.paperpig.maimaidata.shared.resources.song_detail_achievement
import com.paperpig.maimaidata.shared.resources.song_detail_buddy_achievement
import com.paperpig.maimaidata.shared.resources.song_detail_buddy_dx_score
import com.paperpig.maimaidata.shared.resources.song_detail_cn_version
import com.paperpig.maimaidata.shared.resources.song_detail_collapse_title
import com.paperpig.maimaidata.shared.resources.song_detail_constant
import com.paperpig.maimaidata.shared.resources.song_detail_dx_chart
import com.paperpig.maimaidata.shared.resources.song_detail_dx_score
import com.paperpig.maimaidata.shared.resources.song_detail_dx_score_with_max
import com.paperpig.maimaidata.shared.resources.song_detail_dx_stars
import com.paperpig.maimaidata.shared.resources.song_detail_empty_value
import com.paperpig.maimaidata.shared.resources.song_detail_expand_title
import com.paperpig.maimaidata.shared.resources.song_detail_jp_version
import com.paperpig.maimaidata.shared.resources.song_detail_judgment_loss
import com.paperpig.maimaidata.shared.resources.song_detail_note_distribution
import com.paperpig.maimaidata.shared.resources.song_detail_note_scope_all
import com.paperpig.maimaidata.shared.resources.song_detail_note_scope_same_level
import com.paperpig.maimaidata.shared.resources.song_detail_open_cover
import com.paperpig.maimaidata.shared.resources.song_detail_standard_chart
import com.paperpig.maimaidata.shared.resources.song_friend_ranking
import com.paperpig.maimaidata.shared.resources.song_friend_ranking_rank
import com.paperpig.maimaidata.shared.resources.song_id
import com.paperpig.maimaidata.shared.resources.tts_loading
import com.paperpig.maimaidata.shared.resources.tts_reading_content
import com.paperpig.maimaidata.shared.resources.tts_stop
import com.paperpig.maimaidata.shared.ui.MaimaiCard
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiImage
import com.paperpig.maimaidata.shared.ui.MaimaiImageSource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.ceil

private val ToggleEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.shrinkOnPressAndLongClick(
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.9f else 1f,
        animationSpec = tween(durationMillis = 100),
        label = "shrinkScale"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .combinedClickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            onClick = { onClick?.invoke() },
            onLongClick = onLongClick
        )
}

@Composable
internal fun TtsControlButton(
    state: TtsPlaybackState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val description = when (state) {
        TtsPlaybackState.IDLE -> stringResource(Res.string.play_title)
        TtsPlaybackState.LOADING -> stringResource(Res.string.tts_loading)
        TtsPlaybackState.PLAYING -> stringResource(Res.string.tts_stop)
    }

    Box(
        modifier = modifier
            .size(48.dp)
            .semantics {
                role = Role.Button
                contentDescription = description
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaimaiColors.TtsButtonBackground, CircleShape)
                .border(1.dp, MaimaiColors.TtsStroke, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            when (state) {
                TtsPlaybackState.IDLE -> {
                    Icon(
                        painter = painterResource(Res.drawable.ic_tts_play),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }

                TtsPlaybackState.LOADING -> {
                    val infiniteTransition = rememberInfiniteTransition(label = "ttsLoading")
                    val rotation by infiniteTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1000, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "ttsRotation"
                    )
                    Canvas(
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer { rotationZ = rotation }
                    ) {
                        val strokePx = (2f / 24f) * size.minDimension
                        val inset = (4f / 24f) * size.minDimension
                        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                        val topLeft = Offset(inset, inset)
                        drawArc(
                            color = Color(0x40FFFFFF),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx)
                        )
                        drawArc(
                            color = Color.White,
                            startAngle = -90f,
                            sweepAngle = 90f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }

                TtsPlaybackState.PLAYING -> {
                    val infiniteTransition = rememberInfiniteTransition(label = "ttsWave")
                    val leftScale by infiniteTransition.animateFloat(
                        initialValue = 0.45f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "ttsLeft"
                    )
                    val centerScale by infiniteTransition.animateFloat(
                        initialValue = 1f,
                        targetValue = 0.4f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 460, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "ttsCenter"
                    )
                    val rightScale by infiniteTransition.animateFloat(
                        initialValue = 0.55f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 340, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "ttsRight"
                    )
                    Canvas(modifier = Modifier.size(16.dp)) {
                        val unit = size.minDimension / 24f
                        val barWidth = 2f * unit
                        val corner = CornerRadius(unit, unit)
                        val centerY = size.height / 2f

                        fun drawBar(xLeft: Float, baseHeight: Float, scaleY: Float) {
                            val h = baseHeight * unit * scaleY
                            drawRoundRect(
                                color = Color.White,
                                topLeft = Offset(xLeft * unit, centerY - h / 2f),
                                size = Size(barWidth, h),
                                cornerRadius = corner
                            )
                        }

                        drawBar(5f, 10f, leftScale)
                        drawBar(11f, 16f, centerScale)
                        drawBar(17f, 12f, rightScale)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TtsReadingPopup(
    content: String,
    onDismiss: () -> Unit,
    onCopy: () -> Unit
) {
    val density = LocalDensity.current
    val yOffsetPx = with(density) { 6.dp.roundToPx() }
    Popup(
        alignment = Alignment.TopStart,
        offset = IntOffset(0, yOffsetPx),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false, dismissOnClickOutside = true)
    ) {
        Surface(
            color = MaimaiColors.TtsPopupBackground,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaimaiColors.TtsStroke),
            shadowElevation = 6.dp,
            modifier = Modifier
                .widthIn(max = 280.dp)
                .combinedClickable(
                    onClick = onDismiss,
                    onLongClick = onCopy
                )
        ) {
            Text(
                text = stringResource(Res.string.tts_reading_content, content),
                color = Color.White,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
internal fun NoteScopeToggle(
    selectedScope: NoteRankScope,
    sameLevelLabel: String,
    onSelectScope: (NoteRankScope) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var allWidthPx by remember { mutableIntStateOf(0) }
    var sameWidthPx by remember { mutableIntStateOf(0) }
    var optionHeightPx by remember { mutableIntStateOf(0) }

    val targetOffsetPx = if (selectedScope == NoteRankScope.SAME_LEVEL) allWidthPx.toFloat() else 0f
    val targetWidthPx = if (selectedScope == NoteRankScope.SAME_LEVEL) {
        sameWidthPx.toFloat()
    } else {
        allWidthPx.toFloat()
    }
    var initialized by remember { mutableFloatStateOf(0f) }
    val animatedOffsetPx by animateFloatAsState(
        targetValue = targetOffsetPx,
        animationSpec = tween(durationMillis = if (initialized > 0f) 220 else 0, easing = ToggleEasing),
        label = "scopeOffset"
    )
    val animatedWidthPx by animateFloatAsState(
        targetValue = targetWidthPx,
        animationSpec = tween(durationMillis = if (initialized > 0f) 220 else 0, easing = ToggleEasing),
        label = "scopeWidth"
    )
    if (allWidthPx > 0 && sameWidthPx > 0 && initialized == 0f) {
        initialized = 1f
    }

    Box(
        modifier = modifier
            .background(MaimaiColors.MutedSurface, RoundedCornerShape(8.dp))
            .padding(2.dp)
    ) {
        if (animatedWidthPx > 0f && optionHeightPx > 0) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationX = animatedOffsetPx
                    }
                    .width(with(density) { animatedWidthPx.toDp() })
                    .height(with(density) { optionHeightPx.toDp() })
                    .background(Color.White, RoundedCornerShape(6.dp))
                    .border(1.dp, MaimaiColors.CardStroke, RoundedCornerShape(6.dp))
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScopeOption(
                text = stringResource(Res.string.song_detail_note_scope_all),
                selected = selectedScope == NoteRankScope.ALL,
                onClick = { onSelectScope(NoteRankScope.ALL) },
                modifier = Modifier.onSizeChanged {
                    allWidthPx = it.width
                    if (it.height > optionHeightPx) optionHeightPx = it.height
                }
            )
            ScopeOption(
                text = sameLevelLabel,
                selected = selectedScope == NoteRankScope.SAME_LEVEL,
                onClick = { onSelectScope(NoteRankScope.SAME_LEVEL) },
                modifier = Modifier.onSizeChanged {
                    sameWidthPx = it.width
                    if (it.height > optionHeightPx) optionHeightPx = it.height
                }
            )
        }
    }
}

@Composable
private fun ScopeOption(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .heightIn(min = 28.dp)
            .clip(RoundedCornerShape(6.dp))
            .semantics {
                this.selected = selected
                role = Role.Button
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        // Reserve the bold width so toggling selection never resizes the option or shifts the pill.
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier
                .alpha(0f)
                .clearAndSetSemantics {}
        )
        Text(
            text = text,
            color = if (selected) MaimaiColors.PrimaryText else MaimaiColors.SecondaryText,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SongHeaderContent(
    song: SongDetailData,
    aliases: List<String>,
    coverBaseUrl: String,
    titleExpanded: Boolean,
    canToggleTitle: Boolean,
    ttsState: TtsPlaybackState,
    ttsReadingPopupText: String?,
    jacketPainter: Painter?,
    showTtsPopup: Boolean,
    onToggleTitleExpanded: () -> Unit,
    onCanToggleTitleChanged: (Boolean) -> Unit,
    onCoverClick: () -> Unit,
    onTtsClick: () -> Unit,
    onDismissTtsPopup: () -> Unit,
    onCopyText: (String) -> Unit,
    modifier: Modifier = Modifier,
    hideJacketForTransition: Boolean = false,
    onJacketBoundsChanged: (Rect) -> Unit = {}
) {
    val jpVersionLogoKey = remember(song.jpVersionCode) {
        SongDetailCalculator.resolveJpVersionLogoKey(song.jpVersionCode)
    }
    val cnVersionLogoKey = remember(song.cnVersion) {
        SongDetailCalculator.resolveCnVersionLogoKey(song.cnVersion)
    }
    val songIdString = remember(song.id) { song.id.toString() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Box(modifier = Modifier.size(104.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords ->
                            onJacketBoundsChanged(Rect(coords.positionInRoot(), coords.size.toSize()))
                        }
                        .graphicsLayer { alpha = if (hideJacketForTransition) 0f else 1f }
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaimaiColors.MutedSurface)
                        .clickable(
                            onClickLabel = stringResource(Res.string.song_detail_open_cover),
                            onClick = onCoverClick
                        )
                ) {
                    if (jacketPainter != null) {
                        Image(
                            painter = jacketPainter,
                            contentDescription = stringResource(Res.string.song_detail_open_cover),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        MaimaiImage(
                            source = MaimaiImageSource.JacketPlaceholder,
                            contentDescription = stringResource(Res.string.song_detail_open_cover),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                MaimaiImage(
                    source = if (song.isDx) MaimaiImageSource.DeluxeBadge else MaimaiImageSource.StandardBadge,
                    contentDescription = stringResource(
                        if (song.isDx) Res.string.song_detail_dx_chart else Res.string.song_detail_standard_chart
                    ),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 6.dp, top = 6.dp)
                        .height(18.dp)
                )

                TtsControlButton(
                    state = ttsState,
                    onClick = onTtsClick,
                    modifier = Modifier.align(Alignment.BottomEnd)
                )

                if (showTtsPopup && ttsReadingPopupText != null) {
                    Box(modifier = Modifier.align(Alignment.BottomStart)) {
                        TtsReadingPopup(
                            content = ttsReadingPopupText,
                            onDismiss = onDismissTtsPopup,
                            onCopy = { onCopyText(ttsReadingPopupText) }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp)
                    .align(Alignment.CenterVertically)
            ) {
                Text(
                    text = song.title,
                    color = MaimaiColors.PrimaryText,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = if (titleExpanded) Int.MAX_VALUE else 2,
                    overflow = if (titleExpanded) TextOverflow.Clip else TextOverflow.Ellipsis,
                    onTextLayout = { result ->
                        onCanToggleTitleChanged(titleExpanded || result.hasVisualOverflow)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { heading() }
                        .shrinkOnPressAndLongClick(
                            onClick = if (canToggleTitle) onToggleTitleExpanded else null,
                            onLongClick = { onCopyText(song.title) }
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = song.artist,
                        color = MaimaiColors.SecondaryText,
                        fontSize = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (canToggleTitle) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .widthIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onToggleTitleExpanded)
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(
                                    if (titleExpanded) Res.string.song_detail_collapse_title
                                    else Res.string.song_detail_expand_title
                                ),
                                color = MaimaiColors.PrimaryDark,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        MaimaiCard(modifier = Modifier.padding(top = 14.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    MetadataItem(
                        label = stringResource(Res.string.bpm),
                        value = song.bpm.toString(),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                    )
                    VerticalDivider(
                        thickness = 1.dp,
                        color = MaimaiColors.CardStroke,
                        modifier = Modifier.fillMaxHeight()
                    )
                    MetadataItem(
                        label = stringResource(Res.string.genre),
                        value = song.genre,
                        modifier = Modifier
                            .weight(2f)
                            .padding(horizontal = 8.dp)
                    )
                    VerticalDivider(
                        thickness = 1.dp,
                        color = MaimaiColors.CardStroke,
                        modifier = Modifier.fillMaxHeight()
                    )
                    MetadataItem(
                        label = stringResource(Res.string.song_id),
                        value = songIdString,
                        valueModifier = Modifier.shrinkOnPressAndLongClick(
                            onLongClick = { onCopyText(songIdString) }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                    )
                }

                if (jpVersionLogoKey != null || cnVersionLogoKey != null) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaimaiColors.CardStroke,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                    Text(
                        text = stringResource(Res.string.add_version),
                        color = MaimaiColors.SecondaryText,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (jpVersionLogoKey != null) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                MaimaiImage(
                                    source = MaimaiImageSource.VersionLogo(jpVersionLogoKey),
                                    contentDescription = stringResource(Res.string.song_detail_jp_version),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .widthIn(max = 128.dp)
                                        .heightIn(max = 58.dp)
                                )
                            }
                        }
                        if (cnVersionLogoKey != null) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                MaimaiImage(
                                    source = MaimaiImageSource.VersionLogo(cnVersionLogoKey),
                                    contentDescription = stringResource(
                                        Res.string.song_detail_cn_version,
                                        song.cnVersion
                                    ),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .widthIn(max = 128.dp)
                                        .heightIn(max = 58.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (aliases.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            ) {
                Text(
                    text = stringResource(Res.string.song_alias),
                    color = MaimaiColors.SecondaryText,
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    aliases.forEach { alias ->
                        Box(
                            modifier = Modifier
                                .shrinkOnPressAndLongClick(
                                    onLongClick = { onCopyText(alias) }
                                )
                                .background(Color.White, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = alias,
                                color = MaimaiColors.PrimaryText,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueModifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = MaimaiColors.SecondaryText,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = value,
            color = MaimaiColors.PrimaryText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = valueModifier
                .fillMaxWidth()
                .padding(top = 2.dp)
        )
    }
}

@Composable
internal fun SongDetailTabBar(
    tabs: List<String>,
    selectedIndex: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (tabs.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, tabs.lastIndex)
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val scrollState = rememberScrollState()
    val labelMeasureStyle = LocalTextStyle.current.copy(
        fontSize = 14.sp,
        letterSpacing = 0.sp
    )
    val measureStyle = remember(labelMeasureStyle) {
        labelMeasureStyle.copy(fontWeight = FontWeight.Medium)
    }
    val textWidths = remember(tabs, textMeasurer, density, measureStyle) {
        tabs.map { title ->
            val measuredPx = textMeasurer.measure(
                text = title,
                style = measureStyle,
                maxLines = 1,
                softWrap = false
            ).size.width
            with(density) { ceil(measuredPx.toFloat()).toDp() }
        }
    }
    val naturalWidths = remember(textWidths) {
        textWidths.map { maxOf(56.dp, it + 22.dp) }
    }
    val largestTabWidth = remember(naturalWidths) {
        naturalWidths.maxOrNull() ?: 56.dp
    }
    val gutter = 16.dp

    var hasRendered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        hasRendered = true
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.White)
    ) {
        val totalNaturalWidth = naturalWidths.fold(0.dp) { acc, w -> acc + w }
        val isScrollable: Boolean
        val tabWidths = when {
            largestTabWidth * tabs.size <= maxWidth - gutter * 2 -> {
                isScrollable = false
                List(tabs.size) { largestTabWidth }
            }
            totalNaturalWidth <= maxWidth -> {
                isScrollable = false
                val equalWidth = maxWidth / tabs.size
                if (equalWidth >= largestTabWidth) List(tabs.size) { equalWidth } else naturalWidths
            }
            else -> {
                isScrollable = true
                naturalWidths
            }
        }

        val tabStartX = (0 until safeIndex).fold(0.dp) { acc, i -> acc + tabWidths[i] }
        val selectedTabWidth = tabWidths[safeIndex]
        val indicatorWidthTarget = textWidths[safeIndex].coerceAtLeast(24.dp)
        val indicatorOffsetXTarget = tabStartX + (selectedTabWidth - indicatorWidthTarget) / 2
        val animDuration = if (hasRendered) 220 else 0

        val indicatorOffsetX by animateDpAsState(
            targetValue = indicatorOffsetXTarget,
            animationSpec = tween(durationMillis = animDuration, easing = ToggleEasing),
            label = "tabIndicatorOffset"
        )
        val indicatorWidth by animateDpAsState(
            targetValue = indicatorWidthTarget,
            animationSpec = tween(durationMillis = animDuration, easing = ToggleEasing),
            label = "tabIndicatorWidth"
        )

        if (isScrollable) {
            LaunchedEffect(safeIndex, isScrollable, maxWidth) {
                val centerPx = with(density) { (tabStartX + selectedTabWidth / 2).roundToPx() }
                val viewportPx = with(density) { maxWidth.roundToPx() }
                scrollState.animateScrollTo(
                    (centerPx - viewportPx / 2).coerceIn(0, scrollState.maxValue)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isScrollable) Modifier.horizontalScroll(scrollState)
                    else Modifier
                ),
            contentAlignment = if (isScrollable) Alignment.CenterStart else Alignment.Center
        ) {
            Box {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    tabs.forEachIndexed { index, title ->
                        val isSelected = index == safeIndex
                        Box(
                            modifier = Modifier
                                .width(tabWidths[index])
                                .heightIn(min = 48.dp)
                                .semantics {
                                    role = Role.Tab
                                    selected = isSelected
                                }
                                .clickable { onSelectTab(index) }
                                .padding(horizontal = 9.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = title,
                                style = labelMeasureStyle.copy(
                                    color = if (isSelected) {
                                        MaimaiColors.PrimaryDark
                                    } else {
                                        MaimaiColors.SecondaryText
                                    },
                                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = indicatorOffsetX)
                        .width(indicatorWidth)
                        .height(3.dp)
                        .background(
                            color = MaimaiColors.PrimaryDark,
                            shape = RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)
                        )
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SongChartContent(
    song: SongDetailData,
    chart: SongDetailChart,
    defaultMaxValues: List<Int>,
    noteRankScope: NoteRankScope,
    includeFriendRanking: Boolean,
    animateNoteBars: Boolean,
    onSelectNoteRankScope: (NoteRankScope) -> Unit,
    onNoRecordTipsClick: () -> Unit,
    onCopyText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val emptyValue = stringResource(Res.string.song_detail_empty_value)
    val accentColor = remember(song.genre) {
        Color(SongDetailCalculator.resolveGenreAccentArgb(song.genre))
    }
    val dsDisplay = remember(chart.ds, chart.oldDs) {
        SongDetailCalculator.formatDsChange(chart.ds, chart.oldDs)
    }
    val fitDiffText = remember(chart.fitDiff) {
        SongDetailCalculator.formatFitDiff(chart.fitDiff)
    }
    val allTotals = remember(song.charts) {
        song.charts.map { it.notesTotal }
    }
    val dxScoreDisplay = remember(song.isBuddy, chart.notesTotal, allTotals, chart.record?.dxScore) {
        SongDetailCalculator.calculateDxScore(
            isBuddy = song.isBuddy,
            chartNotesTotal = chart.notesTotal,
            allChartNotesTotals = allTotals,
            dxScore = chart.record?.dxScore ?: 0
        )
    }
    val scopeBarData = remember(
        chart.noteValues,
        noteRankScope,
        chart.canToggleLevelScope,
        chart.allScopeRank,
        chart.sameLevelRank,
        defaultMaxValues
    ) {
        SongDetailCalculator.resolveScopeBarData(
            noteValues = chart.noteValues,
            scope = noteRankScope,
            canToggleLevelScope = chart.canToggleLevelScope,
            allRank = chart.allScopeRank,
            sameLevelRank = chart.sameLevelRank,
            defaultMaxValues = defaultMaxValues
        )
    }
    val judgmentLoss = remember(chart.judgmentLossNoteValues) {
        DxJudgmentLoss(chart.judgmentLossNoteValues)
    }
    val finaleTheoretical = remember(
        chart.isDxChart,
        chart.notesTap,
        chart.notesHold,
        chart.notesSlide,
        chart.notesBreak
    ) {
        if (chart.isDxChart) {
            null
        } else {
            SongDetailCalculator.calculateFinaleTheoreticalAchievement(
                notesTap = chart.notesTap,
                notesHold = chart.notesHold,
                notesSlide = chart.notesSlide,
                notesBreak = chart.notesBreak
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Card 1: Chart constants, charter, personal record, DX score, and friend ranking
        MaimaiCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.song_detail_constant),
                            color = MaimaiColors.SecondaryText,
                            fontSize = 12.sp
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dsDisplay.currentText,
                                color = when (dsDisplay.direction) {
                                    DsChangeDirection.UP -> MaimaiColors.IncreaseText
                                    DsChangeDirection.DOWN -> MaimaiColors.GoodText
                                    else -> MaimaiColors.PrimaryText
                                },
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Bold,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                modifier = Modifier.alignByBaseline()
                            )
                            if (dsDisplay.oldText != null) {
                                Text(
                                    text = dsDisplay.oldText,
                                    color = MaimaiColors.SecondaryText,
                                    fontSize = 12.sp,
                                    modifier = Modifier.alignByBaseline()
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 12.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.fit_diff),
                            color = MaimaiColors.SecondaryText,
                            fontSize = 12.sp
                        )
                        Text(
                            text = fitDiffText ?: emptyValue,
                            color = MaimaiColors.PrimaryText,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(Res.string.design),
                        color = MaimaiColors.SecondaryText,
                        fontSize = 12.sp
                    )
                    Text(
                        text = chart.charter,
                        color = MaimaiColors.PrimaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 10.dp)
                            .shrinkOnPressAndLongClick(
                                onLongClick = { onCopyText(chart.charter) }
                            )
                    )
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaimaiColors.CardStroke,
                    modifier = Modifier.padding(vertical = 10.dp)
                )

                Text(
                    text = stringResource(
                        if (song.isBuddy) Res.string.song_detail_buddy_achievement
                        else Res.string.song_detail_achievement
                    ),
                    color = MaimaiColors.SecondaryText,
                    fontSize = 12.sp
                )

                val record = chart.record
                if (record != null) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.Center,
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = SongDetailCalculator.formatAchievement(record.achievements),
                            color = MaimaiColors.PrimaryText,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MaimaiImage(
                                source = MaimaiImageSource.RecordRank(record.rate),
                                contentDescription = SongDetailCalculator.formatRankContentDescription(record.rate),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.height(32.dp)
                            )
                            MaimaiImage(
                                source = MaimaiImageSource.RecordFc(record.fc),
                                contentDescription = SongDetailCalculator.formatFcContentDescription(record.fc),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(width = 30.dp, height = 32.dp)
                            )
                            MaimaiImage(
                                source = MaimaiImageSource.RecordFs(record.fs),
                                contentDescription = SongDetailCalculator.formatFsContentDescription(record.fs),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(width = 30.dp, height = 32.dp)
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(onClick = onNoRecordTipsClick),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(Res.string.no_record),
                            color = MaimaiColors.PrimaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        MaimaiImage(
                            source = MaimaiImageSource.TipsIcon,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .size(16.dp)
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .heightIn(min = 28.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            if (song.isBuddy) Res.string.song_detail_buddy_dx_score
                            else Res.string.song_detail_dx_score
                        ),
                        color = MaimaiColors.SecondaryText,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                    Text(
                        text = stringResource(
                            Res.string.song_detail_dx_score_with_max,
                            dxScoreDisplay.scoreText ?: emptyValue,
                            dxScoreDisplay.maxScoreText ?: emptyValue
                        ),
                        color = MaimaiColors.PrimaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    if (dxScoreDisplay.stars in 1..5) {
                        Box(
                            modifier = Modifier
                                .width((dxScoreDisplay.stars * 16).dp)
                                .height(16.dp)
                                .clipToBounds(),
                            contentAlignment = Alignment.Center
                        ) {
                            MaimaiImage(
                                source = MaimaiImageSource.DxStarBadge(dxScoreDisplay.stars),
                                contentDescription = stringResource(
                                    Res.string.song_detail_dx_stars,
                                    dxScoreDisplay.stars
                                ),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.requiredSize(width = 80.dp, height = 16.dp)
                            )
                        }
                    }
                }

                if (includeFriendRanking && chart.friendRankings.isNotEmpty()) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaimaiColors.CardStroke,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Text(
                        text = stringResource(Res.string.song_friend_ranking),
                        color = MaimaiColors.PrimaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 2.dp)
                            .semantics { heading() }
                    )
                    chart.friendRankings.forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(Res.string.song_friend_ranking_rank, entry.rank),
                                color = MaimaiColors.SecondaryText,
                                fontSize = 12.sp,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                maxLines = 1
                            )
                            Text(
                                text = entry.displayName,
                                color = MaimaiColors.PrimaryText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 8.dp, end = 12.dp)
                            )
                            Text(
                                text = entry.formattedAchievement,
                                color = MaimaiColors.PrimaryText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Card 2: Note distribution chart
        MaimaiCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(Res.string.song_detail_note_distribution),
                        color = MaimaiColors.PrimaryText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() }
                    )
                    if (chart.canToggleLevelScope) {
                        NoteScopeToggle(
                            selectedScope = noteRankScope,
                            sameLevelLabel = stringResource(
                                Res.string.song_detail_note_scope_same_level,
                                chart.level
                            ),
                            onSelectScope = onSelectNoteRankScope
                        )
                    }
                }

                NoteDistributionChart(
                    values = chart.noteValues,
                    ranks = scopeBarData.ranks,
                    ratios = scopeBarData.ratios,
                    barColor = accentColor,
                    animateTransitions = animateNoteBars
                )
            }
        }

        // Card 3: Judgment loss table + optional FiNALE theoretical value
        MaimaiCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp)
            ) {
                Text(
                    text = stringResource(Res.string.song_detail_judgment_loss),
                    color = MaimaiColors.PrimaryText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 4.dp, bottom = 8.dp)
                        .semantics { heading() }
                )

                JudgmentLossTable(loss = judgmentLoss)

                if (finaleTheoretical != null) {
                    HorizontalDivider(thickness = 1.dp, color = MaimaiColors.CardStroke)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 40.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(Res.string.finale_full_achievement),
                            color = MaimaiColors.PrimaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 1.dp, vertical = 4.dp)
                        )
                        Text(
                            text = finaleTheoretical,
                            color = MaimaiColors.PrimaryText,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 1.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SongDetailShareContent(
    song: SongDetailData,
    aliases: List<String>,
    coverBaseUrl: String,
    defaultMaxValues: List<Int>,
    selectedPageIndex: Int,
    titleExpanded: Boolean,
    noteRankScope: NoteRankScope,
    jacketPainter: Painter?,
    modifier: Modifier = Modifier
) {
    val headerColor = remember(song.genre) {
        Color(SongDetailCalculator.resolveHeaderBackgroundArgb(song.genre))
    }
    val tabs = remember(song.charts.size) {
        SongDetailCalculator.tabTitles(song.charts.size)
    }
    val chartIndex = SongDetailCalculator.chartIndexForPage(song.charts.size, selectedPageIndex)
    val chart = song.charts.getOrNull(chartIndex)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaimaiColors.CanvasBackground)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerColor)
        ) {
            SongHeaderContent(
                song = song,
                aliases = aliases,
                coverBaseUrl = coverBaseUrl,
                titleExpanded = titleExpanded,
                canToggleTitle = false,
                ttsState = TtsPlaybackState.IDLE,
                ttsReadingPopupText = null,
                jacketPainter = jacketPainter,
                showTtsPopup = false,
                onToggleTitleExpanded = {},
                onCanToggleTitleChanged = {},
                onCoverClick = {},
                onTtsClick = {},
                onDismissTtsPopup = {},
                onCopyText = {}
            )
        }

        SongDetailTabBar(
            tabs = tabs,
            selectedIndex = selectedPageIndex,
            onSelectTab = {}
        )

        if (chart != null) {
            SongChartContent(
                song = song,
                chart = chart,
                defaultMaxValues = defaultMaxValues,
                noteRankScope = noteRankScope,
                includeFriendRanking = false,
                animateNoteBars = false,
                onSelectNoteRankScope = {},
                onNoRecordTipsClick = {},
                onCopyText = {}
            )
        }
    }
}

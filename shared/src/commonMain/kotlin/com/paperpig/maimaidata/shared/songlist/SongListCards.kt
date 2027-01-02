package com.paperpig.maimaidata.shared.songlist

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.paperpig.maimaidata.shared.ui.LocalMaimaiImageRenderer
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiImage
import com.paperpig.maimaidata.shared.ui.MaimaiImageSource

private enum class LevelKind { Basic, Advanced, Expert, Master, Remaster }

/**
 * 重置主题默认的 24sp 行高与字距，按原 TextView（含字体内边距）的紧凑行高排版，
 * 避免曲名、作者、标签之间的间距被撑大。
 */
internal fun songLineStyle(fontSize: TextUnit): TextStyle = TextStyle(
    lineHeight = fontSize * 1.3f,
    letterSpacing = 0.sp,
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None
    )
)

private val LevelKinds = listOf(
    LevelKind.Basic,
    LevelKind.Advanced,
    LevelKind.Expert,
    LevelKind.Master,
    LevelKind.Remaster
)

private fun LevelKind.fill(): Color? = when (this) {
    LevelKind.Basic -> MaimaiColors.DifficultyBasic
    LevelKind.Advanced -> MaimaiColors.DifficultyAdvanced
    LevelKind.Expert -> MaimaiColors.DifficultyExpert
    LevelKind.Master -> MaimaiColors.DifficultyMaster
    LevelKind.Remaster -> null
}

private fun LevelKind.textColor(): Color =
    if (this == LevelKind.Remaster) SongListColors.Remaster else Color.White

/** 按 Android `GradientDrawable` 的规则描边：外沿对齐边界，圆角保持不变。 */
private fun DrawScope.strokeRoundRect(
    inset: Dp,
    radius: Dp,
    width: Dp,
    color: Color
) {
    val widthPx = width.toPx()
    val edge = inset.toPx() + widthPx / 2f
    drawRoundRect(
        color = color,
        topLeft = Offset(edge, edge),
        size = Size(size.width - edge * 2f, size.height - edge * 2f),
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(widthPx)
    )
}

private fun DrawScope.drawNormalCardBackground(style: SongGenreStyle) {
    drawRoundRect(Color.White, cornerRadius = CornerRadius(14.dp.toPx()))

    val top = 1.dp.toPx()
    val bottom = size.height - 80.dp.toPx()
    if (bottom > top) {
        val corner = CornerRadius(12.dp.toPx())
        val path = Path().apply {
            addRoundRect(
                RoundRect(
                    left = 1.dp.toPx(),
                    top = top,
                    right = size.width - 1.dp.toPx(),
                    bottom = bottom,
                    topLeftCornerRadius = corner,
                    topRightCornerRadius = corner,
                    bottomRightCornerRadius = CornerRadius.Zero,
                    bottomLeftCornerRadius = CornerRadius.Zero
                )
            )
        }
        drawPath(path, style.color)
    }
    strokeRoundRect(6.dp, 8.dp, 3.dp, style.color)
    strokeRoundRect(0.dp, 12.dp, 2.dp, Color.White)
    strokeRoundRect(2.dp, 10.dp, 4.dp, style.strokeColor)
    strokeRoundRect(5.dp, 8.dp, 1.dp, Color.White)
}

private fun DrawScope.drawCompactCardBackground(outline: Color, stripe: Color) {
    drawRoundRect(Color.White, cornerRadius = CornerRadius(10.dp.toPx()))
    strokeRoundRect(0.dp, 10.dp, 2.dp, outline)
    drawRoundRect(
        color = stripe,
        topLeft = Offset(6.dp.toPx(), 12.dp.toPx()),
        size = Size(3.dp.toPx(), size.height - 24.dp.toPx()),
        cornerRadius = CornerRadius(1.5.dp.toPx())
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.songCardClickable(
    rippleColor: Color?,
    onClick: () -> Unit,
    onLongClick: () -> Unit
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    return combinedClickable(
        interactionSource = interactionSource,
        indication = if (rippleColor != null) ripple(color = rippleColor) else ripple(),
        onClick = onClick,
        onLongClick = onLongClick
    )
}

private const val SONG_JACKET_DECODE_DP = 100

@Composable
private fun SongJacket(
    url: String,
    size: Dp,
    background: Color,
    animateFade: Boolean = true,
    modifier: Modifier = Modifier
) {
    // 统一普通/紧凑卡片的解码尺寸，使布局切换时 100% 命中同一份 Glide 内存缓存。
    val painter = LocalMaimaiImageRenderer.current.rememberPainter(
        MaimaiImageSource.RemoteUrl(url, targetSizeDp = SONG_JACKET_DECODE_DP)
    )
    if (!animateFade) {
        Box(
            modifier = modifier
                .size(size)
                .background(background)
                .padding(2.dp)
        ) {
            if (painter != null) {
                Image(
                    painter = painter,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        return
    }
    val alpha by animateFloatAsState(
        targetValue = if (painter != null) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "songJacketAlpha"
    )
    Box(
        modifier = modifier
            .size(size)
            .background(background)
            .padding(2.dp)
    ) {
        if (painter != null) {
            Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(alpha)
            )
        }
    }
}

@Composable
private fun NewBadge(
    label: String,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val borderWidth = if (compact) 1.5.dp else 2.dp
    Box(
        modifier = modifier
            .height(if (compact) 17.dp else 24.dp)
            .drawBehind {
                drawRoundRect(
                    SongListColors.NewBadge,
                    cornerRadius = CornerRadius(size.height / 2f)
                )
                strokeRoundRect(0.dp, 999.dp, borderWidth, Color.White)
            }
            .padding(horizontal = if (compact) 7.dp else 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = if (compact) 9.sp else 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = if (compact) 0.04.em else 0.06.em,
            maxLines = 1
        )
    }
}

@Composable
private fun GenreTag(text: String, style: SongGenreStyle, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .shadow(7.dp, shape)
            .defaultMinSize(minWidth = 150.dp)
            .height(32.dp)
            .drawBehind {
                drawRoundRect(style.color, cornerRadius = CornerRadius(24.dp.toPx()))
                strokeRoundRect(0.dp, 24.dp, 2.dp, Color.White)
            }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun NormalLevelBox(
    text: String,
    fill: Color?,
    textColor: Color,
    utage: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .drawBehind {
                if (fill != null) {
                    drawRoundRect(fill, cornerRadius = CornerRadius(6.dp.toPx()))
                    strokeRoundRect(2.dp, 4.dp, 1.dp, Color.White)
                } else {
                    strokeRoundRect(0.dp, 6.dp, 1.dp, SongListColors.Remaster)
                    strokeRoundRect(2.dp, 5.dp, 0.5.dp, SongListColors.Remaster)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (utage) Color.White else textColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun CompactChip(
    text: String,
    fill: Color?,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(18.dp)
            .defaultMinSize(minWidth = 26.dp)
            .drawBehind {
                if (fill != null) {
                    drawRoundRect(fill, cornerRadius = CornerRadius(4.dp.toPx()))
                    strokeRoundRect(1.dp, 3.dp, 0.8.dp, Color.White)
                } else {
                    drawRoundRect(Color.White, cornerRadius = CornerRadius(4.dp.toPx()))
                    strokeRoundRect(1.dp, 3.dp, 1.dp, SongListColors.Remaster)
                }
            }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
internal fun NormalSongCard(
    item: SongListItem,
    artistLabel: String,
    newBadgeLabel: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    interactive: Boolean = true,
    animateJacketFade: Boolean = interactive,
    modifier: Modifier = Modifier
) {
    val style = SongGenreStyle.fromGenre(item.genre)
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 18.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(top = 16.dp)
                .fillMaxWidth()
                .shadow(6.dp, shape)
                .drawBehind { drawNormalCardBackground(style) }
                .semantics(mergeDescendants = true) {}
                .then(
                    if (interactive) {
                        Modifier.songCardClickable(Color(0x55FFFFFF), onClick, onLongClick)
                    } else {
                        Modifier
                    }
                )
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SongJacket(
                    url = item.imageUrl,
                    size = 100.dp,
                    background = style.strokeColor,
                    animateFade = animateJacketFade,
                    modifier = Modifier.padding(start = 18.dp)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(100.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = item.title,
                            color = Color.White,
                            fontSize = 18.sp,
                            style = songLineStyle(18.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(2f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = artistLabel,
                            color = Color.White,
                            fontSize = 10.sp,
                            style = songLineStyle(10.sp),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = item.artist,
                                color = Color.White,
                                fontSize = 10.sp,
                                style = songLineStyle(10.sp),
                                maxLines = 2,
                                minLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (item.isUtage) {
                                if (item.hasBuddy) {
                                    MaimaiImage(
                                        source = MaimaiImageSource.UtagePartyMark,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .padding(end = 8.dp)
                                            .size(24.dp)
                                    )
                                }
                            } else {
                                MaimaiImage(
                                    source = if (item.isDx) {
                                        MaimaiImageSource.DeluxeBadge
                                    } else {
                                        MaimaiImageSource.StandardBadge
                                    },
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(start = 4.dp)
                                        .width(80.dp)
                                        .height(30.dp)
                                )
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, top = 4.dp, end = 12.dp, bottom = 12.dp),
                horizontalArrangement = if (item.isUtage) {
                    Arrangement.spacedBy(4.dp)
                } else {
                    Arrangement.spacedBy(4.dp, Alignment.End)
                },
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.isUtage) {
                    Box(
                        modifier = Modifier
                            .padding(start = 2.dp)
                            .weight(1f)
                            .height(48.dp)
                            .background(SongListColors.CommentBackground)
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = item.utageComment,
                            color = Color.White,
                            fontSize = 12.sp,
                            style = songLineStyle(12.sp)
                        )
                    }
                    UtageLevelBox(item.utageKanji)
                    UtageLevelBox(item.utageLevel)
                } else {
                    LevelKinds.forEachIndexed { index, kind ->
                        NormalLevelBox(
                            text = item.levelLabels.getOrNull(index).orEmpty(),
                            fill = kind.fill(),
                            textColor = kind.textColor(),
                            utage = false
                        )
                    }
                }
            }
        }
        if (item.isLatestUpdate) {
            NewBadge(
                label = newBadgeLabel,
                compact = false,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 16.dp, top = 4.dp)
            )
        }
        GenreTag(
            text = item.genre,
            style = style,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 16.dp)
        )
    }
}

@Composable
private fun UtageLevelBox(text: String) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .drawBehind {
                drawRoundRect(SongListColors.LevelUtage, cornerRadius = CornerRadius(6.dp.toPx()))
                strokeRoundRect(2.dp, 4.dp, 1.dp, Color.White)
            },
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
internal fun CompactSongCard(
    item: SongListItem,
    newBadgeLabel: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    interactive: Boolean = true,
    animateJacketFade: Boolean = interactive,
    modifier: Modifier = Modifier
) {
    val style = SongGenreStyle.fromGenre(item.genre)
    val shape = RoundedCornerShape(10.dp)
    val outline = lerp(Color.White, style.color, 0.55f)
    val jacketBackground = lerp(Color.White, style.color, 0.28f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 5.dp, bottom = 5.dp)
            .shadow(1.dp, shape)
            .drawBehind { drawCompactCardBackground(outline, style.color) }
            .semantics(mergeDescendants = true) {}
            .then(
                if (interactive) {
                    Modifier.songCardClickable(null, onClick, onLongClick)
                } else {
                    Modifier
                }
            )
            .padding(start = 15.dp, top = 9.dp, end = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SongJacket(
            url = item.imageUrl,
            size = 54.dp,
            background = jacketBackground,
            animateFade = animateJacketFade
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 11.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.title,
                    color = MaimaiColors.PrimaryText,
                    fontSize = 14.sp,
                    style = songLineStyle(14.sp),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (item.isLatestUpdate) {
                    NewBadge(
                        label = newBadgeLabel,
                        compact = true,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
                if (item.isUtage) {
                    if (item.hasBuddy) {
                        MaimaiImage(
                            source = MaimaiImageSource.UtagePartyMark,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .size(16.dp)
                        )
                    }
                } else {
                    MaimaiImage(
                        source = if (item.isDx) {
                            MaimaiImageSource.DeluxeBadge
                        } else {
                            MaimaiImageSource.StandardBadge
                        },
                        contentDescription = null,
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .width(38.dp)
                            .height(14.dp)
                    )
                }
            }
            Text(
                text = item.artist,
                color = MaimaiColors.SecondaryText,
                fontSize = 11.sp,
                style = songLineStyle(11.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.isUtage) {
                    CompactChip(item.utageKanji, style.color, Color.White)
                    CompactChip(item.utageLevel, style.color, Color.White)
                    Text(
                        text = item.utageComment,
                        color = MaimaiColors.SecondaryText,
                        fontSize = 11.sp,
                        style = songLineStyle(11.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 2.dp)
                    )
                } else {
                    LevelKinds.forEachIndexed { index, kind ->
                        if (kind != LevelKind.Remaster || item.hasRemaster) {
                            CompactChip(
                                text = item.levelLabels.getOrNull(index).orEmpty(),
                                fill = kind.fill(),
                                textColor = kind.textColor()
                            )
                        }
                    }
                }
            }
        }
    }
}

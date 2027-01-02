package com.paperpig.maimaidata.shared.prober

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.new_version_divider
import com.paperpig.maimaidata.shared.resources.old_version_divider
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiImage
import com.paperpig.maimaidata.shared.ui.MaimaiImageSource
import org.jetbrains.compose.resources.stringResource

private val OuterCardShape = RoundedCornerShape(10.dp)
private val InnerCardShape = RoundedCornerShape(8.dp)
private val JacketOuterShape = RoundedCornerShape(6.dp)
private val JacketInnerShape = RoundedCornerShape(5.dp)
private val InfoChipShape = RoundedCornerShape(4.dp)
private val DividerPillShape = RoundedCornerShape(percent = 50)

private val TitleBgColor = Color(0xFF333333)
private val InfoChipBgColor = Color(0xE5FFFFFF)
private val InfoChipTextColor = Color(0xFF333333)
private val DividerWhiteFill = Color(0xFAFFFFFF)
private val DividerBorderGradient = Brush.horizontalGradient(
    colors = listOf(
        Color(0xFFFA3582),
        Color(0xFFBF9CFF),
        Color(0xFF6DBEFE)
    )
)

private val CompactTextStyle = TextStyle(
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.Both
    )
)

private fun difficultyMainColor(levelIndex: Int): Color = when (levelIndex) {
    0 -> Color(0xFF6FE163)
    1 -> Color(0xFFF8DF3B)
    2 -> Color(0xFFFF818D)
    3 -> Color(0xFFC27FF4)
    else -> Color(0xFFE5DDEA)
}

private fun difficultyShadowColor(levelIndex: Int): Color = when (levelIndex) {
    0 -> Color(0xFF025235)
    1 -> Color(0xFFC7450C)
    2 -> Color(0xFFC02138)
    3 -> Color(0xFF671B8D)
    else -> Color(0xFF8C2DD5)
}

@Composable
fun ProberRecordCard(
    item: ProberRecordCardItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mainColor = difficultyMainColor(item.levelIndex)
    val shadowColor = difficultyShadowColor(item.levelIndex)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clickable(onClick = onClick)
    ) {
        // 双层圆角阴影底框
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 7.dp)
                .clip(OuterCardShape)
                .background(shadowColor)
                .padding(start = 2.dp, top = 2.dp, end = 4.dp, bottom = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(InnerCardShape)
                    .background(mainColor)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    MaimaiImage(
                        source = MaimaiImageSource.ProberDifficultyBanner(item.levelIndex),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(25.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(JacketOuterShape)
                                .background(shadowColor)
                                .padding(2.dp)
                        ) {
                            val coverSource = item.coverUrl?.let {
                                MaimaiImageSource.RemoteUrl(url = it, targetSizeDp = 60)
                            } ?: MaimaiImageSource.JacketPlaceholder
                            MaimaiImage(
                                source = coverSource,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(JacketInnerShape)
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(60.dp)
                        ) {
                            // 曲名条：右侧预留 54dp 给悬浮定数盒（50dp 宽 + 4dp 间距）
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp, end = 54.dp)
                                    .height(28.dp)
                                    .clip(InfoChipShape)
                                    .background(TitleBgColor)
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = item.title,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    style = CompactTextStyle,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .basicMarquee(iterations = Int.MAX_VALUE)
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(26.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .height(24.dp)
                                        .clip(InfoChipShape)
                                        .background(InfoChipBgColor)
                                        .padding(horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = item.achievementText,
                                        color = InfoChipTextColor,
                                        fontSize = 10.sp,
                                        style = CompactTextStyle,
                                        maxLines = 1
                                    )
                                }

                                Spacer(modifier = Modifier.width(4.dp))

                                Row(
                                    modifier = Modifier
                                        .height(24.dp)
                                        .clip(InfoChipShape)
                                        .background(InfoChipBgColor)
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MaimaiImage(
                                        source = MaimaiImageSource.ProberRatingIcon,
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(width = 33.dp, height = 13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = item.ratingScopeText,
                                        color = InfoChipTextColor,
                                        fontSize = 10.sp,
                                        style = CompactTextStyle,
                                        maxLines = 1
                                    )
                                }

                                Spacer(modifier = Modifier.weight(1f))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    MaimaiImage(
                                        source = MaimaiImageSource.RecordRank(item.rate),
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .padding(top = 1.dp)
                                            .size(width = 51.dp, height = 26.dp)
                                    )
                                    MaimaiImage(
                                        source = MaimaiImageSource.RecordFc(item.fc),
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(width = 24.dp, height = 26.dp)
                                    )
                                    MaimaiImage(
                                        source = MaimaiImageSource.RecordFs(item.fs),
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(width = 24.dp, height = 26.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 悬浮右上角定数盒
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 13.dp, end = 4.dp)
                        .size(50.dp),
                    contentAlignment = Alignment.Center
                ) {
                    MaimaiImage(
                        source = MaimaiImageSource.ProberLevelBox,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
                    Text(
                        text = item.levelDisplay,
                        color = InfoChipTextColor,
                        fontSize = 18.sp,
                        style = CompactTextStyle,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
            }
        }

        // 顶部悬出 DX / SD 标记
        MaimaiImage(
            source = if (item.isDxChart) {
                MaimaiImageSource.ProberDxTypeIcon
            } else {
                MaimaiImageSource.ProberStandardTypeIcon
            },
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 4.dp)
                .size(width = 64.dp, height = 18.dp)
        )
    }
}

@Composable
fun ProberBestDivider(
    isOldVersion: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Surface(
            color = DividerWhiteFill,
            shape = DividerPillShape,
            shadowElevation = 3.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(width = 2.5.dp, brush = DividerBorderGradient, shape = DividerPillShape)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                MaimaiImage(
                    source = MaimaiImageSource.ProberDividerLeft,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(width = 24.dp, height = 28.dp)
                )
                Text(
                    text = stringResource(
                        if (isOldVersion) Res.string.old_version_divider else Res.string.new_version_divider
                    ),
                    color = MaimaiColors.BrandPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.06.em,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                MaimaiImage(
                    source = MaimaiImageSource.ProberDividerRight,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(width = 24.dp, height = 28.dp)
                )
            }
        }
    }
}

package com.paperpig.maimaidata.shared.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.ic_player_star
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiImage
import com.paperpig.maimaidata.shared.ui.MaimaiImageSource
import org.jetbrains.compose.resources.painterResource

private val ProfileDividerColor = Color(0xFFE0E0E0)
private val ProfileStarTextColor = Color(0xFF333333)
private val BadgeCornerShape = RoundedCornerShape(8.dp)
private val AvatarCornerShape = RoundedCornerShape(10.dp)
private val CardCornerShape = RoundedCornerShape(14.dp)

@Composable
fun PlayerProfileCard(
    profile: PlayerProfile,
    modifier: Modifier = Modifier
) {
    val presentation = remember(profile) { PlayerProfileRules.buildPresentation(profile) }
    val badgeTextStyle = remember {
        TextStyle(
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.Both
            )
        )
    }

    Surface(
        color = MaimaiColors.CardSurface,
        shape = CardCornerShape,
        border = BorderStroke(1.dp, MaimaiColors.CardStroke),
        modifier = modifier
            .fillMaxWidth()
            .testTag("player_profile_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .clip(AvatarCornerShape)
                    .background(MaimaiColors.StatusBoxSurface)
            ) {
                presentation.iconUrl?.let { iconUrl ->
                    MaimaiImage(
                        source = MaimaiImageSource.RemoteUrl(url = iconUrl, targetSizeDp = 74),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp)
            ) {
                if (presentation.trophyName != null && presentation.trophyPalette != null) {
                    Text(
                        text = presentation.trophyName,
                        color = Color(presentation.trophyPalette.textColorArgb),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .badgeBackground(presentation.trophyPalette)
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                            .testTag("player_profile_trophy")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                } else {
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = presentation.displayName,
                        color = Color.Black,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                            .testTag("player_profile_name")
                    )

                    Text(
                        text = presentation.ratingLabel,
                        color = Color(presentation.ratingPalette.textColorArgb),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        style = badgeTextStyle,
                        maxLines = 1,
                        modifier = Modifier
                            .badgeBackground(presentation.ratingPalette)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("player_profile_rating")
                    )
                }

                Spacer(modifier = Modifier.height(9.dp))
                HorizontalDivider(thickness = 1.dp, color = ProfileDividerColor)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BadgeChip(
                        text = presentation.courseLabel,
                        palette = presentation.coursePalette,
                        textStyle = badgeTextStyle,
                        horizontalPadding = 9.dp,
                        verticalPadding = 3.dp,
                        modifier = Modifier.testTag("player_profile_course")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    BadgeChip(
                        text = presentation.classLabel,
                        palette = presentation.classPalette,
                        textStyle = badgeTextStyle,
                        horizontalPadding = 9.dp,
                        verticalPadding = 3.dp,
                        modifier = Modifier.testTag("player_profile_class")
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Image(
                        painter = painterResource(Res.drawable.ic_player_star),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = presentation.starLabel,
                        color = ProfileStarTextColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.testTag("player_profile_star")
                    )
                }
            }
        }
    }
}

@Composable
private fun BadgeChip(
    text: String,
    palette: PlayerBadgePalette,
    textStyle: TextStyle,
    horizontalPadding: Dp,
    verticalPadding: Dp,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        color = Color(palette.textColorArgb),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        style = textStyle,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = modifier
            .badgeBackground(palette)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding)
    )
}

private fun Modifier.badgeBackground(palette: PlayerBadgePalette): Modifier {
    val clipped = this.clip(BadgeCornerShape)
    val painted = if (palette.fillColorsArgb.size >= 2) {
        clipped.background(
            brush = Brush.horizontalGradient(
                colors = palette.fillColorsArgb.map { Color(it) }
            ),
            shape = BadgeCornerShape
        )
    } else {
        clipped.background(
            color = Color(palette.fillColorsArgb.first()),
            shape = BadgeCornerShape
        )
    }
    return palette.strokeColorArgb?.let { strokeArgb ->
        painted.border(
            width = 1.dp,
            color = Color(strokeArgb),
            shape = BadgeCornerShape
        )
    } ?: painted
}

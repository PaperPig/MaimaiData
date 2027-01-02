package com.paperpig.maimaidata.shared.songdetail

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.song_detail_empty_value
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import org.jetbrains.compose.resources.stringResource

private val NoteCategoryLabels = listOf("Total", "Tap", "Hold", "Slide", "Touch", "Break")
private val TransitionEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private const val BAR_ANIMATION_MS = 220
private const val RANK_CROSSFADE_MS = 180

@Composable
fun NoteDistributionChart(
    values: List<Int>,
    ranks: List<Int>,
    ratios: List<Float>,
    barColor: Color,
    animateTransitions: Boolean,
    modifier: Modifier = Modifier
) {
    val emptyValue = stringResource(Res.string.song_detail_empty_value)
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    val normalizedValues = remember(values) {
        List(NoteCategoryLabels.size) { i -> (values.getOrNull(i) ?: 0).coerceAtLeast(0) }
    }
    val valueLabels = remember(normalizedValues) {
        normalizedValues.map { it.toString() }
    }
    val normalizedRanks = remember(ranks) {
        List(NoteCategoryLabels.size) { i -> (ranks.getOrNull(i) ?: 0).coerceAtLeast(0) }
    }
    val rankLabels = remember(normalizedRanks, emptyValue) {
        normalizedRanks.map { if (it > 0) "#$it" else emptyValue }
    }
    val targetRatios = remember(ratios) {
        List(NoteCategoryLabels.size) { i -> (ratios.getOrNull(i) ?: 0f).coerceIn(0f, 1f) }
    }

    val labelStyle = remember {
        TextStyle(
            fontSize = 13.sp,
            color = MaimaiColors.SecondaryText
        )
    }
    val valueStyle = remember {
        TextStyle(
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = MaimaiColors.PrimaryText,
            fontFeatureSettings = "tnum",
            textAlign = TextAlign.End
        )
    }
    val rankStyle = remember {
        TextStyle(
            fontSize = 11.5.sp,
            color = MaimaiColors.SecondaryText,
            fontFeatureSettings = "tnum",
            textAlign = TextAlign.Center
        )
    }

    val labelWidthDp = remember(textMeasurer, density) {
        val maxPx = NoteCategoryLabels.maxOf { textMeasurer.measure(it, labelStyle).size.width }
        with(density) { maxPx.toDp() }
    }
    val valueWidthDp = remember(textMeasurer, density, valueLabels) {
        val minPx = textMeasurer.measure("0000", valueStyle).size.width
        val maxPx = valueLabels.maxOf { textMeasurer.measure(it, valueStyle).size.width }
        with(density) { maxOf(minPx, maxPx).toDp() }
    }
    val rankWidthDp = remember(textMeasurer, density, rankLabels) {
        val minPx = textMeasurer.measure("#0000", rankStyle).size.width
        val maxPx = rankLabels.maxOf { textMeasurer.measure(it, rankStyle).size.width }
        with(density) { maxOf(minPx, maxPx).toDp() } + 10.dp
    }

    val combinedDescription = remember(valueLabels, rankLabels) {
        NoteCategoryLabels.indices.joinToString { i ->
            "${NoteCategoryLabels[i]} ${valueLabels[i]} ${rankLabels[i]}"
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = combinedDescription }
    ) {
        NoteCategoryLabels.indices.forEach { i ->
            val currentRatio = if (animateTransitions) {
                val animatedRatio by animateFloatAsState(
                    targetValue = targetRatios[i],
                    animationSpec = tween(
                        durationMillis = BAR_ANIMATION_MS,
                        easing = TransitionEasing
                    ),
                    label = "noteBarRatio_$i"
                )
                animatedRatio
            } else {
                targetRatios[i]
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                Text(
                    text = NoteCategoryLabels[i],
                    style = labelStyle,
                    maxLines = 1,
                    modifier = Modifier.width(labelWidthDp)
                )

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                        .height(10.dp)
                ) {
                    val trackWidth = size.width
                    if (trackWidth <= 0f) return@Canvas
                    val radius = size.height / 2f
                    drawRoundRect(
                        color = MaimaiColors.MutedSurface,
                        topLeft = Offset.Zero,
                        size = Size(trackWidth, size.height),
                        cornerRadius = CornerRadius(radius, radius)
                    )
                    if (currentRatio > 0f) {
                        val minVisibleWidth = minOf(6.dp.toPx(), trackWidth)
                        val fillWidth = (currentRatio * trackWidth).coerceIn(minVisibleWidth, trackWidth)
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset.Zero,
                            size = Size(fillWidth, size.height),
                            cornerRadius = CornerRadius(radius, radius)
                        )
                    }
                }

                Text(
                    text = valueLabels[i],
                    style = valueStyle,
                    maxLines = 1,
                    modifier = Modifier.width(valueWidthDp)
                )

                Box(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .width(rankWidthDp)
                        .height(19.dp)
                        .then(
                            if (normalizedRanks[i] > 0) {
                                Modifier.background(
                                    color = MaimaiColors.MutedSurface,
                                    shape = RoundedCornerShape(6.dp)
                                )
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (animateTransitions) {
                        Crossfade(
                            targetState = rankLabels[i],
                            animationSpec = tween(durationMillis = RANK_CROSSFADE_MS),
                            label = "noteRank_$i"
                        ) { label ->
                            Text(
                                text = label,
                                style = rankStyle,
                                maxLines = 1,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Text(
                            text = rankLabels[i],
                            style = rankStyle,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

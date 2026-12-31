package com.paperpig.maimaidata.shared.judgment

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.down100
import com.paperpig.maimaidata.shared.resources.down50
import com.paperpig.maimaidata.shared.resources.good
import com.paperpig.maimaidata.shared.resources.great
import com.paperpig.maimaidata.shared.resources.hold
import com.paperpig.maimaidata.shared.resources.miss
import com.paperpig.maimaidata.shared.resources.note_break
import com.paperpig.maimaidata.shared.resources.slide
import com.paperpig.maimaidata.shared.resources.song_detail_empty_value
import com.paperpig.maimaidata.shared.resources.song_detail_great_50
import com.paperpig.maimaidata.shared.resources.song_detail_great_60
import com.paperpig.maimaidata.shared.resources.song_detail_great_80
import com.paperpig.maimaidata.shared.resources.song_detail_note_type
import com.paperpig.maimaidata.shared.resources.tap
import com.paperpig.maimaidata.shared.resources.touch
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import org.jetbrains.compose.resources.stringResource

@Composable
fun JudgmentLossTable(
    loss: DxJudgmentLoss,
    modifier: Modifier = Modifier
) {
    val empty = stringResource(Res.string.song_detail_empty_value)

    Column(modifier = modifier.fillMaxWidth()) {
        // Header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TableCell(
                text = stringResource(Res.string.song_detail_note_type),
                weight = 0.9f,
                bold = true,
                textColor = MaimaiColors.PrimaryText,
                backgroundColor = MaimaiColors.MutedSurface,
                fillMaxHeight = true
            )
            TableCell(
                text = stringResource(Res.string.great),
                weight = 1.17f,
                bold = true,
                textColor = MaimaiColors.GreatText,
                backgroundColor = MaimaiColors.GreatSurface,
                fillMaxHeight = true
            )
            TableCell(
                text = stringResource(Res.string.good),
                weight = 1.17f,
                bold = true,
                textColor = MaimaiColors.GoodText,
                backgroundColor = MaimaiColors.GoodSurface,
                fillMaxHeight = true
            )
            TableCell(
                text = stringResource(Res.string.miss),
                weight = 1.17f,
                bold = true,
                textColor = MaimaiColors.SecondaryText,
                backgroundColor = MaimaiColors.MutedSurface,
                fillMaxHeight = true
            )
        }

        TableDivider()
        OrdinaryLossRow(stringResource(Res.string.tap), DxNoteType.TAP, loss, empty)
        TableDivider()
        OrdinaryLossRow(stringResource(Res.string.hold), DxNoteType.HOLD, loss, empty)
        TableDivider()
        OrdinaryLossRow(stringResource(Res.string.slide), DxNoteType.SLIDE, loss, empty)
        TableDivider()
        OrdinaryLossRow(stringResource(Res.string.touch), DxNoteType.TOUCH, loss, empty)
        TableDivider()

        // BREAK row with 3 GREAT tiers
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TableCell(
                text = stringResource(Res.string.note_break),
                weight = 0.9f,
                bold = true
            )
            Column(modifier = Modifier.weight(1.17f)) {
                BreakGreatTierCell(
                    tierLabel = stringResource(Res.string.song_detail_great_80),
                    value = loss.breakLossFormatted(DxBreakJudgment.GREAT_2000) ?: empty
                )
                BreakGreatTierCell(
                    tierLabel = stringResource(Res.string.song_detail_great_60),
                    value = loss.breakLossFormatted(DxBreakJudgment.GREAT_1500) ?: empty
                )
                BreakGreatTierCell(
                    tierLabel = stringResource(Res.string.song_detail_great_50),
                    value = loss.breakLossFormatted(DxBreakJudgment.GREAT_1250) ?: empty
                )
            }
            TableCell(
                text = loss.breakLossFormatted(DxBreakJudgment.GOOD) ?: empty,
                weight = 1.17f
            )
            TableCell(
                text = loss.breakLossFormatted(DxBreakJudgment.MISS) ?: empty,
                weight = 1.17f
            )
        }

        TableDivider()

        // 50-drop / 100-drop row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TableCell(
                text = stringResource(Res.string.down50),
                weight = 0.95f,
                bold = true,
                backgroundColor = MaimaiColors.MutedSurface,
                fillMaxHeight = true
            )
            TableCell(
                text = loss.breakLossFormatted(DxBreakJudgment.DOWN_50) ?: empty,
                weight = 1.25f,
                fillMaxHeight = true
            )
            TableCell(
                text = stringResource(Res.string.down100),
                weight = 0.95f,
                bold = true,
                backgroundColor = MaimaiColors.MutedSurface,
                fillMaxHeight = true
            )
            TableCell(
                text = loss.breakLossFormatted(DxBreakJudgment.DOWN_100) ?: empty,
                weight = 1.25f,
                fillMaxHeight = true
            )
        }
    }
}

@Composable
private fun OrdinaryLossRow(
    label: String,
    note: DxNoteType,
    loss: DxJudgmentLoss,
    empty: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TableCell(text = label, weight = 0.9f, bold = true)
        TableCell(text = loss.ordinaryFormatted(note, DxOrdinaryJudgment.GREAT) ?: empty, weight = 1.17f)
        TableCell(text = loss.ordinaryFormatted(note, DxOrdinaryJudgment.GOOD) ?: empty, weight = 1.17f)
        TableCell(text = loss.ordinaryFormatted(note, DxOrdinaryJudgment.MISS) ?: empty, weight = 1.17f)
    }
}

@Composable
private fun BreakGreatTierCell(
    tierLabel: String,
    value: String
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = tierLabel,
            color = MaimaiColors.GreatText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 1.dp, end = 1.dp, top = 3.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 22.dp)
                .padding(start = 1.dp, end = 1.dp, bottom = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = value,
                color = MaimaiColors.PrimaryText,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TableCell(
    text: String,
    weight: Float,
    bold: Boolean = false,
    textColor: Color = MaimaiColors.PrimaryText,
    backgroundColor: Color = Color.Transparent,
    minHeight: Dp = 40.dp,
    fillMaxHeight: Boolean = false
) {
    Box(
        modifier = Modifier
            .weight(weight)
            .then(if (fillMaxHeight) Modifier.fillMaxHeight() else Modifier)
            .heightIn(min = minHeight)
            .background(backgroundColor)
            .padding(horizontal = 1.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun TableDivider() {
    HorizontalDivider(thickness = 1.dp, color = MaimaiColors.CardStroke)
}

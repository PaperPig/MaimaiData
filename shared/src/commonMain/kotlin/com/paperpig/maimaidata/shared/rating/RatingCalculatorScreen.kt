package com.paperpig.maimaidata.shared.rating

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.achievement
import com.paperpig.maimaidata.shared.resources.calculate
import com.paperpig.maimaidata.shared.resources.coefficient
import com.paperpig.maimaidata.shared.resources.rank
import com.paperpig.maimaidata.shared.resources.rate
import com.paperpig.maimaidata.shared.resources.rating_calculator
import com.paperpig.maimaidata.shared.resources.rating_sheet
import com.paperpig.maimaidata.shared.resources.rating_single_formula
import com.paperpig.maimaidata.shared.resources.rating_single_title
import com.paperpig.maimaidata.shared.resources.rating_target_hint
import com.paperpig.maimaidata.shared.resources.rating_target_invalid
import com.paperpig.maimaidata.shared.resources.rating_target_no_results
import com.paperpig.maimaidata.shared.resources.rating_target_title
import com.paperpig.maimaidata.shared.resources.rating_total_formula
import com.paperpig.maimaidata.shared.resources.single_rating
import com.paperpig.maimaidata.shared.resources.song_level
import com.paperpig.maimaidata.shared.resources.target_rating
import com.paperpig.maimaidata.shared.resources.total_rating
import com.paperpig.maimaidata.shared.resources.version_check_target_ap
import com.paperpig.maimaidata.shared.ui.MaimaiCard
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiTheme
import com.paperpig.maimaidata.shared.ui.MaimaiTopBar
import org.jetbrains.compose.resources.stringResource

private val RatingCalculatorUiStateSaver = listSaver<RatingCalculatorUiState, String>(
    save = { state ->
        listOf(
            state.targetRatingInput,
            state.lastCalculatedTarget?.toString().orEmpty(),
            state.hasCalculatedTarget.toString(),
            state.invalidTargetError.toString(),
            state.songLevelInput,
            state.songAchievementInput,
            state.isAp.toString()
        )
    },
    restore = { saved ->
        RatingCalculatorUiState(
            targetRatingInput = saved[0],
            lastCalculatedTarget = saved[1].toIntOrNull(),
            hasCalculatedTarget = saved[2].toBooleanStrictOrNull() ?: false,
            invalidTargetError = saved[3].toBooleanStrictOrNull() ?: false,
            songLevelInput = saved[4],
            songAchievementInput = saved[5],
            isAp = saved[6].toBooleanStrictOrNull() ?: false
        ).rebuildAfterRestore()
    }
)

@Composable
fun RatingCalculatorScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    MaimaiTheme {
        var uiState by rememberSaveable(stateSaver = RatingCalculatorUiStateSaver) {
            mutableStateOf(RatingCalculatorUiState())
        }
        val focusManager = LocalFocusManager.current
        val keyboardController = LocalSoftwareKeyboardController.current
        val scrollState = rememberScrollState()

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaimaiColors.CanvasBackground)
        ) {
            MaimaiTopBar(
                title = stringResource(Res.string.rating_calculator),
                onNavigateBack = onNavigateBack
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .windowInsetsPadding(
                        WindowInsets.navigationBars
                            .union(WindowInsets.ime)
                            .union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TargetRatingCard(
                    uiState = uiState,
                    onTargetRatingChanged = { uiState = uiState.onTargetRatingChanged(it) },
                    onCalculateClick = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        uiState = uiState.calculateTarget()
                    }
                )

                SingleRatingCard(
                    uiState = uiState,
                    onSongLevelChanged = { uiState = uiState.onSongLevelChanged(it) },
                    onSongAchievementChanged = { uiState = uiState.onSongAchievementChanged(it) },
                    onApChanged = { uiState = uiState.onApChanged(it) }
                )

                RankCoefficientCard()
            }
        }
    }
}

@Composable
private fun TargetRatingCard(
    uiState: RatingCalculatorUiState,
    onTargetRatingChanged: (String) -> Unit,
    onCalculateClick: () -> Unit
) {
    MaimaiCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Text(
                text = stringResource(Res.string.rating_target_title),
                color = MaimaiColors.PrimaryText,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = uiState.targetRatingInput,
                onValueChange = onTargetRatingChanged,
                label = { Text(text = stringResource(Res.string.target_rating)) },
                supportingText = if (uiState.invalidTargetError) {
                    { Text(text = stringResource(Res.string.rating_target_invalid)) }
                } else {
                    null
                },
                isError = uiState.invalidTargetError,
                singleLine = true,
                textStyle = TextStyle(
                    color = MaimaiColors.PrimaryText,
                    fontSize = 16.sp,
                    fontFeatureSettings = "tnum"
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = onCalculateClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaimaiColors.BrandPrimary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
            ) {
                Text(
                    text = stringResource(Res.string.calculate),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            val showMessage = !uiState.hasCalculatedTarget || uiState.targetResults.isEmpty()
            if (showMessage) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (uiState.hasCalculatedTarget) {
                        stringResource(Res.string.rating_target_no_results)
                    } else {
                        stringResource(Res.string.rating_target_hint)
                    },
                    color = MaimaiColors.SecondaryText,
                    fontSize = 12.sp,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            if (uiState.targetResults.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaimaiColors.MutedSurface),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RatingTableCell(stringResource(Res.string.song_level), weight = 1f, bold = true)
                    RatingTableCell(stringResource(Res.string.achievement), weight = 1f, bold = true)
                    RatingTableCell(stringResource(Res.string.single_rating), weight = 1f, bold = true)
                    RatingTableCell(stringResource(Res.string.total_rating), weight = 1f, bold = true)
                }

                uiState.targetResults.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RatingTableCell(item.formattedLevel, weight = 1f)
                        RatingTableCell(item.formattedAchievement, weight = 1f)
                        RatingTableCell(item.singleRating.toString(), weight = 1f)
                        RatingTableCell(item.totalRating.toString(), weight = 1f, bold = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun SingleRatingCard(
    uiState: RatingCalculatorUiState,
    onSongLevelChanged: (String) -> Unit,
    onSongAchievementChanged: (String) -> Unit,
    onApChanged: (Boolean) -> Unit
) {
    MaimaiCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Text(
                text = stringResource(Res.string.rating_single_title),
                color = MaimaiColors.PrimaryText,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = uiState.songLevelInput,
                    onValueChange = onSongLevelChanged,
                    label = { Text(text = stringResource(Res.string.song_level), maxLines = 1) },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = MaimaiColors.PrimaryText,
                        fontSize = 16.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedTextField(
                    value = uiState.songAchievementInput,
                    onValueChange = onSongAchievementChanged,
                    label = { Text(text = stringResource(Res.string.achievement), maxLines = 1) },
                    suffix = { Text(text = "%") },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = MaimaiColors.PrimaryText,
                        fontSize = 16.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    modifier = Modifier.heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = uiState.isAp,
                        onCheckedChange = onApChanged
                    )
                    Text(
                        text = stringResource(Res.string.version_check_target_ap),
                        color = MaimaiColors.PrimaryText,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaimaiColors.MutedSurface)
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(Res.string.single_rating),
                    color = MaimaiColors.SecondaryText,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = uiState.singleRatingText,
                    color = MaimaiColors.PrimaryText,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
        }
    }
}

@Composable
private fun RankCoefficientCard() {
    MaimaiCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Text(
                text = stringResource(Res.string.rating_sheet),
                color = MaimaiColors.PrimaryText,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaimaiColors.MutedSurface),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RatingTableCell(stringResource(Res.string.rank), weight = 2f, bold = true)
                RatingTableCell(stringResource(Res.string.achievement), weight = 3f, bold = true)
                RatingTableCell(stringResource(Res.string.coefficient), weight = 3f, bold = true)
                RatingTableCell(stringResource(Res.string.rate), weight = 4f, bold = true)
            }

            RatingCalculator.RANK_COEFFICIENT_ROWS.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RatingTableCell(row.rank, weight = 2f)
                    RatingTableCell(row.achievement, weight = 3f)
                    RatingTableCell(row.coefficient, weight = 3f)
                    RatingTableCell(row.rate, weight = 4f)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(Res.string.rating_single_formula),
                color = MaimaiColors.SecondaryText,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(Res.string.rating_total_formula),
                color = MaimaiColors.SecondaryText,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun RowScope.RatingTableCell(
    text: String,
    weight: Float,
    bold: Boolean = false
) {
    Box(
        modifier = Modifier
            .weight(weight)
            .heightIn(min = 40.dp)
            .padding(horizontal = 1.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = MaimaiColors.PrimaryText,
            fontSize = 12.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

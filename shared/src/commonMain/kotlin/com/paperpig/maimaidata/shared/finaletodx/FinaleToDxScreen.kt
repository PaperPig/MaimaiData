package com.paperpig.maimaidata.shared.finaletodx

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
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
import com.paperpig.maimaidata.shared.resources.calculate
import com.paperpig.maimaidata.shared.resources.dx_score_transform
import com.paperpig.maimaidata.shared.resources.finale_break_score_hint
import com.paperpig.maimaidata.shared.resources.finale_dx_achievement
import com.paperpig.maimaidata.shared.resources.finale_invalid_break_score
import com.paperpig.maimaidata.shared.resources.finale_judgment_hint
import com.paperpig.maimaidata.shared.resources.finale_judgment_input_label
import com.paperpig.maimaidata.shared.resources.finale_judgments
import com.paperpig.maimaidata.shared.resources.finale_no_judgments
import com.paperpig.maimaidata.shared.resources.finale_optional_break_score
import com.paperpig.maimaidata.shared.resources.good
import com.paperpig.maimaidata.shared.resources.great
import com.paperpig.maimaidata.shared.resources.hold
import com.paperpig.maimaidata.shared.resources.ic_arrow_back
import com.paperpig.maimaidata.shared.resources.miss
import com.paperpig.maimaidata.shared.resources.navigate_back
import com.paperpig.maimaidata.shared.resources.note_break
import com.paperpig.maimaidata.shared.resources.perfect
import com.paperpig.maimaidata.shared.resources.slide
import com.paperpig.maimaidata.shared.resources.song_detail_empty_value
import com.paperpig.maimaidata.shared.resources.song_detail_note_type
import com.paperpig.maimaidata.shared.resources.tap
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val BrandPrimary = Color(0xFFFA3582)
private val CanvasBackground = Color(0xFFF4F6FA)
private val CardSurface = Color(0xFFFFFFFF)
private val PrimaryText = Color(0xFF1D2839)
private val SecondaryText = Color(0xFF516075)
private val CardStroke = Color(0xFFE6E8EC)
private val MutedSurface = Color(0xFFEEF2F7)
private val InputUnfocusedSurface = Color(0xFFF7F8FA)
private val PerfectSurface = Color(0xFFFFF3D9)
private val PerfectText = Color(0xFF74510E)
private val GreatSurface = Color(0xFFFBEAF2)
private val GreatText = Color(0xFF9D3264)
private val GoodSurface = Color(0xFFE9F6EF)
private val GoodText = Color(0xFF20683F)

private val MaimaiLightColorScheme = lightColorScheme(
    primary = BrandPrimary,
    onPrimary = Color.White,
    background = CanvasBackground,
    onBackground = PrimaryText,
    surface = CardSurface,
    onSurface = PrimaryText,
    onSurfaceVariant = SecondaryText,
    outline = CardStroke
)

private val FinaleToDxUiStateSaver = listSaver<FinaleToDxUiState, String>(
    save = { state ->
        val resultType: String
        val resultFirst: String
        val resultSecond: String
        when (val result = state.result) {
            is FinaleCalculationResult.Exact -> {
                resultType = "exact"
                resultFirst = result.achievement.toString()
                resultSecond = ""
            }
            is FinaleCalculationResult.Range -> {
                resultType = "range"
                resultFirst = result.minAchievement.toString()
                resultSecond = result.maxAchievement.toString()
            }
            FinaleCalculationResult.NoJudgments,
            FinaleCalculationResult.InvalidBreakScore,
            null -> {
                resultType = "none"
                resultFirst = ""
                resultSecond = ""
            }
        }
        listOf(
            state.tapPerfectInput,
            state.tapGreatInput,
            state.tapGoodInput,
            state.tapMissInput,
            state.holdPerfectInput,
            state.holdGreatInput,
            state.holdGoodInput,
            state.holdMissInput,
            state.slidePerfectInput,
            state.slideGreatInput,
            state.slideGoodInput,
            state.slideMissInput,
            state.breakPerfectInput,
            state.breakGreatInput,
            state.breakGoodInput,
            state.breakMissInput,
            state.breakScoreInput,
            resultType,
            resultFirst,
            resultSecond,
            state.noJudgmentsError.toString(),
            state.invalidBreakScoreError.toString()
        )
    },
    restore = { saved ->
        val restoredResult: FinaleCalculationResult? = when (saved[17]) {
            "exact" -> saved[18].toDoubleOrNull()?.let { FinaleCalculationResult.Exact(it) }
            "range" -> {
                val min = saved[18].toDoubleOrNull()
                val max = saved[19].toDoubleOrNull()
                if (min != null && max != null) FinaleCalculationResult.Range(min, max) else null
            }
            else -> null
        }
        FinaleToDxUiState(
            tapPerfectInput = saved[0],
            tapGreatInput = saved[1],
            tapGoodInput = saved[2],
            tapMissInput = saved[3],
            holdPerfectInput = saved[4],
            holdGreatInput = saved[5],
            holdGoodInput = saved[6],
            holdMissInput = saved[7],
            slidePerfectInput = saved[8],
            slideGreatInput = saved[9],
            slideGoodInput = saved[10],
            slideMissInput = saved[11],
            breakPerfectInput = saved[12],
            breakGreatInput = saved[13],
            breakGoodInput = saved[14],
            breakMissInput = saved[15],
            breakScoreInput = saved[16],
            result = restoredResult,
            noJudgmentsError = saved[20].toBooleanStrictOrNull() ?: false,
            invalidBreakScoreError = saved[21].toBooleanStrictOrNull() ?: false
        )
    }
)

private data class JudgmentColumnMeta(
    val type: FinaleJudgmentType,
    val label: String,
    val surfaceColor: Color,
    val textColor: Color
)

private data class NoteRowMeta(
    val type: FinaleNoteType,
    val label: String
)

@Composable
fun FinaleToDxScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    MaterialTheme(colorScheme = MaimaiLightColorScheme) {
        var uiState by rememberSaveable(stateSaver = FinaleToDxUiStateSaver) {
            mutableStateOf(FinaleToDxUiState())
        }
        val focusManager = LocalFocusManager.current
        val keyboardController = LocalSoftwareKeyboardController.current
        val tapPerfectFocusRequester = remember { FocusRequester() }
        val scrollState = rememberScrollState()

        val judgmentColumns = listOf(
            JudgmentColumnMeta(
                type = FinaleJudgmentType.PERFECT,
                label = stringResource(Res.string.perfect),
                surfaceColor = PerfectSurface,
                textColor = PerfectText
            ),
            JudgmentColumnMeta(
                type = FinaleJudgmentType.GREAT,
                label = stringResource(Res.string.great),
                surfaceColor = GreatSurface,
                textColor = GreatText
            ),
            JudgmentColumnMeta(
                type = FinaleJudgmentType.GOOD,
                label = stringResource(Res.string.good),
                surfaceColor = GoodSurface,
                textColor = GoodText
            ),
            JudgmentColumnMeta(
                type = FinaleJudgmentType.MISS,
                label = stringResource(Res.string.miss),
                surfaceColor = MutedSurface,
                textColor = SecondaryText
            )
        )
        val noteRows = listOf(
            NoteRowMeta(FinaleNoteType.TAP, stringResource(Res.string.tap)),
            NoteRowMeta(FinaleNoteType.HOLD, stringResource(Res.string.hold)),
            NoteRowMeta(FinaleNoteType.SLIDE, stringResource(Res.string.slide)),
            NoteRowMeta(FinaleNoteType.BREAK, stringResource(Res.string.note_break))
        )

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(CanvasBackground)
        ) {
            FinaleTopBar(onNavigateBack = onNavigateBack)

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
                FinaleCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.finale_judgments),
                            color = PrimaryText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(Res.string.finale_judgment_hint),
                            color = SecondaryText,
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(52.dp)
                                    .fillMaxHeight()
                                    .heightIn(min = 40.dp)
                                    .background(MutedSurface)
                                    .padding(horizontal = 1.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(Res.string.song_detail_note_type),
                                    color = PrimaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            }
                            judgmentColumns.forEach { column ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .heightIn(min = 40.dp)
                                        .background(column.surfaceColor)
                                        .padding(horizontal = 1.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = column.label,
                                        color = column.textColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        noteRows.forEach { row ->
                            Spacer(modifier = Modifier.height(7.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(52.dp)
                                        .heightIn(min = 40.dp)
                                        .padding(horizontal = 1.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = row.label,
                                        color = PrimaryText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                }
                                judgmentColumns.forEach { column ->
                                    val isTapPerfect =
                                        row.type == FinaleNoteType.TAP && column.type == FinaleJudgmentType.PERFECT
                                    val accessibilityLabel = stringResource(
                                        Res.string.finale_judgment_input_label,
                                        row.label,
                                        column.label
                                    )
                                    FinaleMatrixInputCell(
                                        value = uiState.getJudgmentInput(row.type, column.type),
                                        onValueChange = { newValue ->
                                            uiState = uiState.onJudgmentChanged(row.type, column.type, newValue)
                                        },
                                        accessibilityLabel = accessibilityLabel,
                                        isError = isTapPerfect && uiState.noJudgmentsError,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 3.dp)
                                            .then(
                                                if (isTapPerfect) {
                                                    Modifier.focusRequester(tapPerfectFocusRequester)
                                                } else {
                                                    Modifier
                                                }
                                            )
                                    )
                                }
                            }
                        }

                        if (uiState.noJudgmentsError) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(Res.string.finale_no_judgments),
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 12.sp,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        val breakScoreHelper = if (uiState.invalidBreakScoreError) {
                            stringResource(Res.string.finale_invalid_break_score)
                        } else {
                            stringResource(Res.string.finale_break_score_hint)
                        }
                        OutlinedTextField(
                            value = uiState.breakScoreInput,
                            onValueChange = { newValue ->
                                uiState = uiState.onBreakScoreChanged(newValue)
                            },
                            label = {
                                Text(text = stringResource(Res.string.finale_optional_break_score))
                            },
                            supportingText = {
                                Text(text = breakScoreHelper)
                            },
                            isError = uiState.invalidBreakScoreError,
                            singleLine = true,
                            textStyle = TextStyle(
                                color = PrimaryText,
                                fontSize = 16.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Button(
                    onClick = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        val nextState = uiState.calculate()
                        uiState = nextState
                        if (nextState.noJudgmentsError) {
                            tapPerfectFocusRequester.requestFocus()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandPrimary,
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

                FinaleCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(Res.string.finale_dx_achievement),
                            color = SecondaryText,
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = uiState.formattedResultOrNull()
                                ?: stringResource(Res.string.song_detail_empty_value),
                            color = PrimaryText,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FinaleTopBar(onNavigateBack: () -> Unit) {
    Surface(
        color = BrandPrimary,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.statusBars.union(
                        WindowInsets.displayCutout.only(
                            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                        )
                    )
                )
                .heightIn(min = 56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    painter = painterResource(Res.drawable.ic_arrow_back),
                    contentDescription = stringResource(Res.string.navigate_back),
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(Res.string.dx_score_transform),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FinaleCard(content: @Composable () -> Unit) {
    Surface(
        color = CardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier.fillMaxWidth(),
        content = content
    )
}

@Composable
private fun FinaleMatrixInputCell(
    value: String,
    onValueChange: (String) -> Unit,
    accessibilityLabel: String,
    isError: Boolean,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    val backgroundColor = if (isFocused) CardSurface else InputUnfocusedSurface
    val borderColor = when {
        isError -> MaterialTheme.colorScheme.error
        isFocused -> BrandPrimary
        else -> CardStroke
    }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(
            color = PrimaryText,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            fontFeatureSettings = "tnum"
        ),
        cursorBrush = SolidColor(BrandPrimary),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
            .heightIn(min = 48.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .semantics { contentDescription = accessibilityLabel }
            .background(backgroundColor, shape)
            .border(1.dp, borderColor, shape),
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = "0",
                        color = SecondaryText,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
                innerTextField()
            }
        }
    )
}

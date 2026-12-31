package com.paperpig.maimaidata.shared.breakdistribution

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperpig.maimaidata.shared.judgment.DxJudgmentLoss
import com.paperpig.maimaidata.shared.judgment.DxNoteType
import com.paperpig.maimaidata.shared.judgment.JudgmentLossTable
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.achievement
import com.paperpig.maimaidata.shared.resources.break_calculate
import com.paperpig.maimaidata.shared.resources.break_calculating
import com.paperpig.maimaidata.shared.resources.break_count_error
import com.paperpig.maimaidata.shared.resources.break_count_label
import com.paperpig.maimaidata.shared.resources.break_distribution
import com.paperpig.maimaidata.shared.resources.break_good_short
import com.paperpig.maimaidata.shared.resources.break_great_1250
import com.paperpig.maimaidata.shared.resources.break_great_1500
import com.paperpig.maimaidata.shared.resources.break_great_2000
import com.paperpig.maimaidata.shared.resources.break_great_short
import com.paperpig.maimaidata.shared.resources.break_input_hint
import com.paperpig.maimaidata.shared.resources.break_input_label
import com.paperpig.maimaidata.shared.resources.break_miss_short
import com.paperpig.maimaidata.shared.resources.break_more_results
import com.paperpig.maimaidata.shared.resources.break_no_results
import com.paperpig.maimaidata.shared.resources.break_note_total_error
import com.paperpig.maimaidata.shared.resources.break_number_error
import com.paperpig.maimaidata.shared.resources.break_perfect_short
import com.paperpig.maimaidata.shared.resources.break_result_count
import com.paperpig.maimaidata.shared.resources.break_show_judgment_loss
import com.paperpig.maimaidata.shared.resources.break_target_error
import com.paperpig.maimaidata.shared.resources.break_target_optional
import com.paperpig.maimaidata.shared.resources.break_total_error
import com.paperpig.maimaidata.shared.resources.common_confirm
import com.paperpig.maimaidata.shared.resources.down100
import com.paperpig.maimaidata.shared.resources.down50
import com.paperpig.maimaidata.shared.resources.hold
import com.paperpig.maimaidata.shared.resources.note_break
import com.paperpig.maimaidata.shared.resources.slide
import com.paperpig.maimaidata.shared.resources.song_detail_empty_value
import com.paperpig.maimaidata.shared.resources.song_detail_judgment_loss
import com.paperpig.maimaidata.shared.resources.song_detail_note_type
import com.paperpig.maimaidata.shared.resources.tap
import com.paperpig.maimaidata.shared.resources.touch
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiTheme
import com.paperpig.maimaidata.shared.ui.MaimaiTopBar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

private const val PAGE_SIZE = 10

private val BreakDistributionUiStateSaver = listSaver<BreakDistributionUiState, String>(
    save = { state ->
        state.editableValuesInOrder() + state.targetInput
    },
    restore = { saved ->
        val count = BreakDistributionUiState.EDITABLE_KEYS.size
        val values = saved.take(count)
        val target = saved.getOrNull(count).orEmpty()
        BreakDistributionUiState.fromEditableValues(values, target)
    }
)

@Composable
fun BreakDistributionScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    MaimaiTheme {
        var uiState by rememberSaveable(stateSaver = BreakDistributionUiStateSaver) {
            mutableStateOf(BreakDistributionUiState())
        }
        var shouldAutoCalculate by rememberSaveable { mutableStateOf(false) }

        val focusManager = LocalFocusManager.current
        val keyboardController = LocalSoftwareKeyboardController.current
        val coroutineScope = rememberCoroutineScope()
        val scrollState = rememberScrollState()

        val focusRequesters = remember {
            BreakDistributionUiState.EDITABLE_KEYS.associateWith { FocusRequester() }
        }

        val displayedResults = remember {
            mutableStateListOf<BreakDistributionCalculator.Distribution>()
        }
        var activeJob by remember { mutableStateOf<Job?>(null) }
        var activeIterator by remember {
            mutableStateOf<Iterator<BreakDistributionCalculator.Distribution>?>(null)
        }
        var isCalculating by remember { mutableStateOf(false) }
        var hasResultState by remember { mutableStateOf(false) }
        var hasMoreResults by remember { mutableStateOf(false) }
        var calculationSessionId by remember { mutableIntStateOf(0) }
        var judgmentLossDialogData by remember { mutableStateOf<DxJudgmentLoss?>(null) }

        fun clearResults(resetAutoCalculate: Boolean) {
            calculationSessionId++
            activeJob?.cancel()
            activeJob = null
            activeIterator = null
            isCalculating = false
            hasResultState = false
            hasMoreResults = false
            displayedResults.clear()
            if (resetAutoCalculate) {
                shouldAutoCalculate = false
            }
        }

        fun appendResults() {
            val iterator = activeIterator ?: return
            repeat(PAGE_SIZE) {
                if (iterator.hasNext()) {
                    displayedResults.add(iterator.next())
                }
            }
            hasResultState = true
            hasMoreResults = iterator.hasNext()
        }

        fun errorFocusKey(error: BreakInputError): BreakCellKey? = when (error) {
            is BreakInputError.InvalidNumber -> error.cell
            is BreakInputError.ExceedsTotal -> BreakCellKey(error.noteType, BreakInputColumn.TOTAL)
            BreakInputError.ZeroBreakTotal -> BreakCellKey(DxNoteType.BREAK, BreakInputColumn.TOTAL)
            BreakInputError.AllTotalsZero -> BreakCellKey(DxNoteType.TAP, BreakInputColumn.TOTAL)
            BreakInputError.InvalidTarget -> null
        }

        fun startCalculation(hideKeyboard: Boolean) {
            clearResults(resetAutoCalculate = true)
            when (val validation = uiState.validateForCalculation()) {
                is CalculationValidationResult.Invalid -> {
                    uiState = uiState.withError(validation.error)
                    errorFocusKey(validation.error)?.let { key ->
                        focusRequesters[key]?.requestFocus()
                    }
                    return
                }

                is CalculationValidationResult.Valid -> {
                    uiState = uiState.withError(null)
                    if (hideKeyboard) {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                    }
                    shouldAutoCalculate = true
                    val sessionId = calculationSessionId
                    isCalculating = true
                    hasResultState = true
                    activeJob = coroutineScope.launch {
                        try {
                            val iterator = withContext(Dispatchers.Default) {
                                BreakDistributionCalculator.calculate(
                                    notes = validation.judgments,
                                    target = validation.target
                                )
                            }
                            if (sessionId != calculationSessionId) return@launch
                            activeJob = null
                            activeIterator = iterator
                            isCalculating = false
                            appendResults()
                        } catch (e: CancellationException) {
                            throw e
                        }
                    }
                }
            }
        }

        LaunchedEffect(Unit) {
            if (shouldAutoCalculate) {
                startCalculation(hideKeyboard = false)
            }
        }

        val noteLabels = mapOf(
            DxNoteType.TAP to stringResource(Res.string.tap),
            DxNoteType.HOLD to stringResource(Res.string.hold),
            DxNoteType.SLIDE to stringResource(Res.string.slide),
            DxNoteType.TOUCH to stringResource(Res.string.touch),
            DxNoteType.BREAK to stringResource(Res.string.note_break)
        )
        val columnLabels = mapOf(
            BreakInputColumn.TOTAL to stringResource(Res.string.break_count_label),
            BreakInputColumn.PERFECT to stringResource(Res.string.break_perfect_short),
            BreakInputColumn.GREAT to stringResource(Res.string.break_great_short),
            BreakInputColumn.GOOD to stringResource(Res.string.break_good_short),
            BreakInputColumn.MISS to stringResource(Res.string.break_miss_short)
        )
        val emptyValue = stringResource(Res.string.song_detail_empty_value)

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaimaiColors.CardSurface)
        ) {
            MaimaiTopBar(
                title = stringResource(Res.string.break_distribution),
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
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                Text(
                    text = stringResource(Res.string.break_input_hint),
                    color = MaimaiColors.SecondaryText,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Input matrix header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .background(MaimaiColors.StatusBoxSurface),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MatrixHeaderCell(stringResource(Res.string.song_detail_note_type), weight = 1.4f)
                    BreakInputColumn.entries.forEach { column ->
                        MatrixHeaderCell(columnLabels.getValue(column), weight = 1f)
                    }
                }

                val currentErrorKey = uiState.error?.let(::errorFocusKey)

                DxNoteType.entries.forEach { noteType ->
                    val noteLabel = noteLabels.getValue(noteType)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1.4f)
                                .padding(horizontal = 2.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = noteLabel,
                                color = MaimaiColors.PrimaryText,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }

                        BreakInputColumn.entries.forEach { column ->
                            val key = BreakCellKey(noteType, column)
                            if (BreakDistributionUiState.isCellEditable(noteType, column)) {
                                val columnLabel = columnLabels.getValue(column)
                                val accessibilityLabel = stringResource(
                                    Res.string.break_input_label,
                                    noteLabel,
                                    columnLabel
                                )
                                BreakMatrixInputCell(
                                    value = uiState.getCellInput(noteType, column),
                                    onValueChange = { newValue ->
                                        uiState = uiState.onCellChanged(noteType, column, newValue)
                                        clearResults(resetAutoCalculate = true)
                                    },
                                    accessibilityLabel = accessibilityLabel,
                                    isError = currentErrorKey == key,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 2.dp)
                                        .focusRequester(focusRequesters.getValue(key))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 2.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = emptyValue,
                                        color = MaimaiColors.SecondaryText,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                val tableErrorText = when (val error = uiState.error) {
                    is BreakInputError.InvalidNumber -> stringResource(Res.string.break_number_error)
                    is BreakInputError.ExceedsTotal -> stringResource(
                        Res.string.break_count_error,
                        noteLabels.getValue(error.noteType)
                    )
                    BreakInputError.ZeroBreakTotal -> stringResource(Res.string.break_total_error)
                    BreakInputError.AllTotalsZero -> stringResource(Res.string.break_note_total_error)
                    BreakInputError.InvalidTarget, null -> null
                }
                if (tableErrorText != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = tableErrorText,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        when (val validation = uiState.validateForJudgmentLoss()) {
                            is JudgmentLossValidationResult.Invalid -> {
                                uiState = uiState.withError(validation.error)
                                errorFocusKey(validation.error)?.let { key ->
                                    focusRequesters[key]?.requestFocus()
                                }
                            }

                            is JudgmentLossValidationResult.Valid -> {
                                uiState = uiState.withError(null)
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                judgmentLossDialogData = validation.loss
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = stringResource(Res.string.break_show_judgment_loss))
                }

                Spacer(modifier = Modifier.height(12.dp))

                val isTargetError = uiState.error == BreakInputError.InvalidTarget
                OutlinedTextField(
                    value = uiState.targetInput,
                    onValueChange = { newValue ->
                        uiState = uiState.onTargetChanged(newValue)
                        clearResults(resetAutoCalculate = true)
                    },
                    label = { Text(text = stringResource(Res.string.break_target_optional)) },
                    suffix = { Text(text = "%") },
                    supportingText = if (isTargetError) {
                        { Text(text = stringResource(Res.string.break_target_error)) }
                    } else {
                        null
                    },
                    isError = isTargetError,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = MaimaiColors.PrimaryText,
                        fontSize = 16.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = { startCalculation(hideKeyboard = true) },
                    enabled = !isCalculating,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaimaiColors.BrandPrimary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = stringResource(Res.string.break_calculate))
                }

                if (hasResultState) {
                    val statusText = when {
                        isCalculating -> stringResource(Res.string.break_calculating)
                        displayedResults.isEmpty() -> stringResource(Res.string.break_no_results)
                        else -> stringResource(Res.string.break_result_count, displayedResults.size)
                    }
                    Text(
                        text = statusText,
                        color = MaimaiColors.PrimaryText,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }

                if (displayedResults.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .background(MaimaiColors.StatusBoxSurface),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MatrixHeaderCell(stringResource(Res.string.achievement), weight = 2.25f)
                        MatrixHeaderCell(stringResource(Res.string.down50), weight = 1f)
                        MatrixHeaderCell(stringResource(Res.string.down100), weight = 1f)
                        MatrixHeaderCell(stringResource(Res.string.break_great_2000), weight = 1f)
                        MatrixHeaderCell(stringResource(Res.string.break_great_1500), weight = 1f)
                        MatrixHeaderCell(stringResource(Res.string.break_great_1250), weight = 1f)
                    }

                    displayedResults.forEach { result ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ResultCell(
                                text = BreakDistributionCalculator.formatAchievement(result.achievement),
                                weight = 2.25f
                            )
                            ResultCell(result.down50.toString(), weight = 1f)
                            ResultCell(result.down100.toString(), weight = 1f)
                            ResultCell(result.great2000.toString(), weight = 1f)
                            ResultCell(result.great1500.toString(), weight = 1f)
                            ResultCell(result.great1250.toString(), weight = 1f)
                        }
                    }
                }

                if (hasMoreResults) {
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { appendResults() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = stringResource(Res.string.break_more_results))
                    }
                }
            }
        }

        judgmentLossDialogData?.let { loss ->
            AlertDialog(
                onDismissRequest = { judgmentLossDialogData = null },
                containerColor = MaimaiColors.CardSurface,
                title = {
                    Text(
                        text = stringResource(Res.string.song_detail_judgment_loss),
                        color = MaimaiColors.PrimaryText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        JudgmentLossTable(loss = loss)
                    }
                },
                confirmButton = {
                    TextButton(onClick = { judgmentLossDialogData = null }) {
                        Text(text = stringResource(Res.string.common_confirm))
                    }
                }
            )
        }
    }
}

@Composable
private fun RowScope.MatrixHeaderCell(
    text: String,
    weight: Float
) {
    Box(
        modifier = Modifier
            .weight(weight)
            .fillMaxHeight()
            .padding(horizontal = 2.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = MaimaiColors.PrimaryText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun RowScope.ResultCell(
    text: String,
    weight: Float
) {
    Box(
        modifier = Modifier
            .weight(weight)
            .padding(horizontal = 2.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = MaimaiColors.PrimaryText,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun BreakMatrixInputCell(
    value: String,
    onValueChange: (String) -> Unit,
    accessibilityLabel: String,
    isError: Boolean,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(6.dp)
    val borderColor = when {
        isError -> MaterialTheme.colorScheme.error
        isFocused -> MaimaiColors.BrandPrimary
        else -> MaimaiColors.CardStroke
    }
    val backgroundColor = if (isFocused) MaimaiColors.CardSurface else MaimaiColors.StatusBoxSurface

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(
            color = MaimaiColors.PrimaryText,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            fontFeatureSettings = "tnum"
        ),
        cursorBrush = SolidColor(MaimaiColors.BrandPrimary),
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
                    .padding(horizontal = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = "0",
                        color = MaimaiColors.SecondaryText,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
                innerTextField()
            }
        }
    )
}

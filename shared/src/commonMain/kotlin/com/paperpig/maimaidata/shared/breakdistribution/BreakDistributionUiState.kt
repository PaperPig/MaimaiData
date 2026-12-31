package com.paperpig.maimaidata.shared.breakdistribution

import com.paperpig.maimaidata.shared.judgment.DxJudgmentLoss
import com.paperpig.maimaidata.shared.judgment.DxNoteType

enum class BreakInputColumn {
    TOTAL,
    PERFECT,
    GREAT,
    GOOD,
    MISS
}

data class BreakCellKey(
    val noteType: DxNoteType,
    val column: BreakInputColumn
)

sealed interface BreakInputError {
    data class InvalidNumber(val cell: BreakCellKey) : BreakInputError
    data class ExceedsTotal(val noteType: DxNoteType) : BreakInputError
    data object ZeroBreakTotal : BreakInputError
    data object AllTotalsZero : BreakInputError
    data object InvalidTarget : BreakInputError
}

sealed interface CalculationValidationResult {
    data class Valid(
        val judgments: List<BreakDistributionCalculator.Judgments>,
        val target: Double?
    ) : CalculationValidationResult

    data class Invalid(val error: BreakInputError) : CalculationValidationResult
}

sealed interface JudgmentLossValidationResult {
    data class Valid(val loss: DxJudgmentLoss) : JudgmentLossValidationResult
    data class Invalid(val error: BreakInputError) : JudgmentLossValidationResult
}

data class BreakDistributionUiState(
    val cellInputs: Map<BreakCellKey, String> = emptyMap(),
    val targetInput: String = "",
    val error: BreakInputError? = null
) {
    fun getCellInput(noteType: DxNoteType, column: BreakInputColumn): String =
        cellInputs[BreakCellKey(noteType, column)].orEmpty()

    fun onCellChanged(
        noteType: DxNoteType,
        column: BreakInputColumn,
        rawValue: String
    ): BreakDistributionUiState {
        val key = BreakCellKey(noteType, column)
        val updated = cellInputs.toMutableMap().apply {
            if (rawValue.isEmpty()) remove(key) else put(key, rawValue)
        }
        return copy(cellInputs = updated, error = null)
    }

    fun onTargetChanged(rawValue: String): BreakDistributionUiState =
        copy(targetInput = rawValue, error = null)

    fun withError(error: BreakInputError?): BreakDistributionUiState =
        copy(error = error)

    fun editableValuesInOrder(): List<String> = buildList(EDITABLE_KEYS.size) {
        EDITABLE_KEYS.forEach { key ->
            add(cellInputs[key].orEmpty())
        }
    }

    fun validateForCalculation(): CalculationValidationResult {
        val parsed = ArrayList<BreakDistributionCalculator.Judgments>(DxNoteType.entries.size)
        for (note in DxNoteType.entries) {
            val counts = IntArray(BreakInputColumn.entries.size)
            for (column in BreakInputColumn.entries) {
                if (column == BreakInputColumn.PERFECT && note != DxNoteType.BREAK) {
                    counts[column.ordinal] = 0
                    continue
                }
                val parsedCount = parseNonNegativeInt(getCellInput(note, column))
                    ?: return CalculationValidationResult.Invalid(
                        BreakInputError.InvalidNumber(BreakCellKey(note, column))
                    )
                counts[column.ordinal] = parsedCount
            }
            val judgments = BreakDistributionCalculator.Judgments(
                total = counts[BreakInputColumn.TOTAL.ordinal],
                perfect = counts[BreakInputColumn.PERFECT.ordinal],
                great = counts[BreakInputColumn.GREAT.ordinal],
                good = counts[BreakInputColumn.GOOD.ordinal],
                miss = counts[BreakInputColumn.MISS.ordinal]
            )
            if (!judgments.isValid) {
                return CalculationValidationResult.Invalid(BreakInputError.ExceedsTotal(note))
            }
            if (note == DxNoteType.BREAK && judgments.total == 0) {
                return CalculationValidationResult.Invalid(BreakInputError.ZeroBreakTotal)
            }
            parsed.add(judgments)
        }

        val trimmedTarget = targetInput.trim()
        val target = if (trimmedTarget.isEmpty()) {
            null
        } else {
            val value = trimmedTarget.replace(',', '.').toDoubleOrNull()
            if (value == null || !value.isFinite() || value !in 0.0..101.0) {
                return CalculationValidationResult.Invalid(BreakInputError.InvalidTarget)
            }
            value
        }

        return CalculationValidationResult.Valid(judgments = parsed, target = target)
    }

    fun validateForJudgmentLoss(): JudgmentLossValidationResult {
        val totals = ArrayList<Int>(DxNoteType.entries.size)
        for (note in DxNoteType.entries) {
            val total = parseNonNegativeInt(getCellInput(note, BreakInputColumn.TOTAL))
                ?: return JudgmentLossValidationResult.Invalid(
                    BreakInputError.InvalidNumber(BreakCellKey(note, BreakInputColumn.TOTAL))
                )
            totals.add(total)
        }
        val loss = DxJudgmentLoss(totals)
        if (loss.weightedTotal == 0L) {
            return JudgmentLossValidationResult.Invalid(BreakInputError.AllTotalsZero)
        }
        return JudgmentLossValidationResult.Valid(loss)
    }

    private fun parseNonNegativeInt(raw: String): Int? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return 0
        return trimmed.toIntOrNull()?.takeIf { it >= 0 }
    }

    companion object {
        val EDITABLE_KEYS: List<BreakCellKey> = buildList {
            for (note in DxNoteType.entries) {
                for (column in BreakInputColumn.entries) {
                    if (column == BreakInputColumn.PERFECT && note != DxNoteType.BREAK) continue
                    add(BreakCellKey(note, column))
                }
            }
        }

        fun fromEditableValues(values: List<String>, targetInput: String): BreakDistributionUiState {
            val map = LinkedHashMap<BreakCellKey, String>()
            EDITABLE_KEYS.forEachIndexed { index, key ->
                val value = values.getOrNull(index).orEmpty()
                if (value.isNotEmpty()) map[key] = value
            }
            return BreakDistributionUiState(cellInputs = map, targetInput = targetInput)
        }

        fun isCellEditable(note: DxNoteType, column: BreakInputColumn): Boolean =
            column != BreakInputColumn.PERFECT || note == DxNoteType.BREAK
    }
}

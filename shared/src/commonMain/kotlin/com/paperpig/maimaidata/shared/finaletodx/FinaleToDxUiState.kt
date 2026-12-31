package com.paperpig.maimaidata.shared.finaletodx

private const val MAX_NUMERIC_INPUT_LENGTH = 7

fun sanitizeNumericInput(raw: String): String =
    raw.filter { it in '0'..'9' }.take(MAX_NUMERIC_INPUT_LENGTH)

private fun String.parseNonNegativeInt(): Int = toIntOrNull() ?: 0

data class FinaleToDxUiState(
    val tapPerfectInput: String = "",
    val tapGreatInput: String = "",
    val tapGoodInput: String = "",
    val tapMissInput: String = "",
    val holdPerfectInput: String = "",
    val holdGreatInput: String = "",
    val holdGoodInput: String = "",
    val holdMissInput: String = "",
    val slidePerfectInput: String = "",
    val slideGreatInput: String = "",
    val slideGoodInput: String = "",
    val slideMissInput: String = "",
    val breakPerfectInput: String = "",
    val breakGreatInput: String = "",
    val breakGoodInput: String = "",
    val breakMissInput: String = "",
    val breakScoreInput: String = "",
    val result: FinaleCalculationResult? = null,
    val noJudgmentsError: Boolean = false,
    val invalidBreakScoreError: Boolean = false
) {
    fun getJudgmentInput(note: FinaleNoteType, judgment: FinaleJudgmentType): String =
        when (note) {
            FinaleNoteType.TAP -> when (judgment) {
                FinaleJudgmentType.PERFECT -> tapPerfectInput
                FinaleJudgmentType.GREAT -> tapGreatInput
                FinaleJudgmentType.GOOD -> tapGoodInput
                FinaleJudgmentType.MISS -> tapMissInput
            }

            FinaleNoteType.HOLD -> when (judgment) {
                FinaleJudgmentType.PERFECT -> holdPerfectInput
                FinaleJudgmentType.GREAT -> holdGreatInput
                FinaleJudgmentType.GOOD -> holdGoodInput
                FinaleJudgmentType.MISS -> holdMissInput
            }

            FinaleNoteType.SLIDE -> when (judgment) {
                FinaleJudgmentType.PERFECT -> slidePerfectInput
                FinaleJudgmentType.GREAT -> slideGreatInput
                FinaleJudgmentType.GOOD -> slideGoodInput
                FinaleJudgmentType.MISS -> slideMissInput
            }

            FinaleNoteType.BREAK -> when (judgment) {
                FinaleJudgmentType.PERFECT -> breakPerfectInput
                FinaleJudgmentType.GREAT -> breakGreatInput
                FinaleJudgmentType.GOOD -> breakGoodInput
                FinaleJudgmentType.MISS -> breakMissInput
            }
        }

    fun onJudgmentChanged(
        note: FinaleNoteType,
        judgment: FinaleJudgmentType,
        rawValue: String
    ): FinaleToDxUiState {
        val value = sanitizeNumericInput(rawValue)
        val cleared = copy(noJudgmentsError = false)
        return when (note) {
            FinaleNoteType.TAP -> when (judgment) {
                FinaleJudgmentType.PERFECT -> cleared.copy(tapPerfectInput = value)
                FinaleJudgmentType.GREAT -> cleared.copy(tapGreatInput = value)
                FinaleJudgmentType.GOOD -> cleared.copy(tapGoodInput = value)
                FinaleJudgmentType.MISS -> cleared.copy(tapMissInput = value)
            }

            FinaleNoteType.HOLD -> when (judgment) {
                FinaleJudgmentType.PERFECT -> cleared.copy(holdPerfectInput = value)
                FinaleJudgmentType.GREAT -> cleared.copy(holdGreatInput = value)
                FinaleJudgmentType.GOOD -> cleared.copy(holdGoodInput = value)
                FinaleJudgmentType.MISS -> cleared.copy(holdMissInput = value)
            }

            FinaleNoteType.SLIDE -> when (judgment) {
                FinaleJudgmentType.PERFECT -> cleared.copy(slidePerfectInput = value)
                FinaleJudgmentType.GREAT -> cleared.copy(slideGreatInput = value)
                FinaleJudgmentType.GOOD -> cleared.copy(slideGoodInput = value)
                FinaleJudgmentType.MISS -> cleared.copy(slideMissInput = value)
            }

            FinaleNoteType.BREAK -> when (judgment) {
                FinaleJudgmentType.PERFECT -> cleared.copy(breakPerfectInput = value)
                FinaleJudgmentType.GREAT -> cleared.copy(breakGreatInput = value)
                FinaleJudgmentType.GOOD -> cleared.copy(breakGoodInput = value)
                FinaleJudgmentType.MISS -> cleared.copy(breakMissInput = value)
            }
        }
    }

    fun onBreakScoreChanged(rawValue: String): FinaleToDxUiState = copy(
        breakScoreInput = sanitizeNumericInput(rawValue),
        invalidBreakScoreError = false
    )

    fun toJudgments(): FinaleJudgments = FinaleJudgments(
        tapPerfect = tapPerfectInput.parseNonNegativeInt(),
        tapGreat = tapGreatInput.parseNonNegativeInt(),
        tapGood = tapGoodInput.parseNonNegativeInt(),
        tapMiss = tapMissInput.parseNonNegativeInt(),
        holdPerfect = holdPerfectInput.parseNonNegativeInt(),
        holdGreat = holdGreatInput.parseNonNegativeInt(),
        holdGood = holdGoodInput.parseNonNegativeInt(),
        holdMiss = holdMissInput.parseNonNegativeInt(),
        slidePerfect = slidePerfectInput.parseNonNegativeInt(),
        slideGreat = slideGreatInput.parseNonNegativeInt(),
        slideGood = slideGoodInput.parseNonNegativeInt(),
        slideMiss = slideMissInput.parseNonNegativeInt(),
        breakPerfect = breakPerfectInput.parseNonNegativeInt(),
        breakGreat = breakGreatInput.parseNonNegativeInt(),
        breakGood = breakGoodInput.parseNonNegativeInt(),
        breakMiss = breakMissInput.parseNonNegativeInt()
    )

    fun calculate(): FinaleToDxUiState {
        val computed = FinaleToDxCalculator.calculate(
            judgments = toJudgments(),
            breakScore = breakScoreInput.parseNonNegativeInt()
        )
        return when (computed) {
            FinaleCalculationResult.NoJudgments -> copy(
                result = null,
                noJudgmentsError = true,
                invalidBreakScoreError = false
            )

            FinaleCalculationResult.InvalidBreakScore -> copy(
                result = null,
                noJudgmentsError = false,
                invalidBreakScoreError = true
            )

            is FinaleCalculationResult.Exact,
            is FinaleCalculationResult.Range -> copy(
                result = computed,
                noJudgmentsError = false,
                invalidBreakScoreError = false
            )
        }
    }

    fun formattedResultOrNull(): String? = when (val current = result) {
        is FinaleCalculationResult.Exact -> FinaleToDxCalculator.formatAchievement(current.achievement)
        is FinaleCalculationResult.Range -> FinaleToDxCalculator.formatAchievementRange(
            minAchievement = current.minAchievement,
            maxAchievement = current.maxAchievement
        )
        FinaleCalculationResult.NoJudgments,
        FinaleCalculationResult.InvalidBreakScore,
        null -> null
    }
}

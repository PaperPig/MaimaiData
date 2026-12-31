package com.paperpig.maimaidata.shared.rating

private const val MAX_TARGET_RATING_LENGTH = 5
private const val MAX_SONG_LEVEL_LENGTH = 6
private const val MAX_SONG_ACHIEVEMENT_LENGTH = 10

internal fun sanitizeTargetRatingInput(raw: String): String =
    raw.filter { it in '0'..'9' }.take(MAX_TARGET_RATING_LENGTH)

internal fun sanitizeDecimalInput(raw: String, maxLength: Int): String {
    val result = StringBuilder()
    var hasDot = false
    for (ch in raw) {
        if (result.length >= maxLength) break
        when {
            ch in '0'..'9' -> result.append(ch)
            (ch == '.' || ch == ',') && !hasDot -> {
                result.append('.')
                hasDot = true
            }
        }
    }
    return result.toString()
}

data class RatingCalculatorUiState(
    val targetRatingInput: String = "",
    val lastCalculatedTarget: Int? = null,
    val hasCalculatedTarget: Boolean = false,
    val invalidTargetError: Boolean = false,
    val targetResults: List<TargetRatingRecommendation> = emptyList(),
    val songLevelInput: String = "",
    val songAchievementInput: String = "",
    val isAp: Boolean = false,
    val singleRatingText: String = "0"
) {
    fun onTargetRatingChanged(raw: String): RatingCalculatorUiState = copy(
        targetRatingInput = sanitizeTargetRatingInput(raw),
        invalidTargetError = false
    )

    fun calculateTarget(): RatingCalculatorUiState {
        val target = targetRatingInput.toIntOrNull() ?: 0
        if (target <= 0) {
            return copy(invalidTargetError = true)
        }
        return copy(
            lastCalculatedTarget = target,
            hasCalculatedTarget = true,
            invalidTargetError = false,
            targetResults = RatingCalculator.calculateTargetRecommendations(target)
        )
    }

    fun onSongLevelChanged(raw: String): RatingCalculatorUiState {
        val sanitized = sanitizeDecimalInput(raw, MAX_SONG_LEVEL_LENGTH)
        return copy(songLevelInput = sanitized).recomputeSingleRating()
    }

    fun onSongAchievementChanged(raw: String): RatingCalculatorUiState {
        val sanitized = sanitizeDecimalInput(raw, MAX_SONG_ACHIEVEMENT_LENGTH)
        return copy(songAchievementInput = sanitized).recomputeSingleRating()
    }

    fun onApChanged(checked: Boolean): RatingCalculatorUiState =
        copy(isAp = checked).recomputeSingleRating()

    fun recomputeSingleRating(): RatingCalculatorUiState {
        val level = songLevelInput.toDoubleOrNull()
        val achievement = songAchievementInput.toDoubleOrNull()
        val rating = RatingCalculator.calculateSingleRating(level, achievement, isAp)
        return copy(singleRatingText = rating?.toString() ?: "0")
    }

    fun rebuildAfterRestore(): RatingCalculatorUiState {
        val rebuiltResults = if (hasCalculatedTarget && lastCalculatedTarget != null && lastCalculatedTarget > 0) {
            RatingCalculator.calculateTargetRecommendations(lastCalculatedTarget)
        } else {
            emptyList()
        }
        return copy(targetResults = rebuiltResults).recomputeSingleRating()
    }
}

package com.paperpig.maimaidata.model

internal enum class DxNoteType(val weight: Int) {
    TAP(1), HOLD(2), SLIDE(3), TOUCH(1), BREAK(5)
}

internal enum class DxOrdinaryJudgment(val baseLossTenths: Int) {
    GREAT(2), GOOD(5), MISS(10)
}

internal enum class DxBreakJudgment(val baseLossTenths: Int, val bonusLossTwentieths: Int) {
    DOWN_50(0, 5), DOWN_100(0, 10), GREAT_2000(10, 12), GREAT_1500(20, 12),
    GREAT_1250(25, 12), GOOD(30, 14), MISS(50, 20)
}

/** Single-judgment deductions as fractions of achievement, with 0.01 equal to one percentage point. */
internal class DxJudgmentLoss(private val totals: List<Int>) {
    val weightedTotal: Long = DxNoteType.entries.sumOf { note ->
        totals[note.ordinal].toLong() * note.weight
    }

    fun ordinary(note: DxNoteType, judgment: DxOrdinaryJudgment): Double? {
        if (totals[note.ordinal] <= 0 || weightedTotal <= 0) return null
        return note.weight * judgment.baseLossTenths / (10.0 * weightedTotal)
    }

    fun breakLoss(judgment: DxBreakJudgment): Double? {
        val breakTotal = totals[DxNoteType.BREAK.ordinal]
        if (breakTotal <= 0 || weightedTotal <= 0) return null
        return judgment.baseLossTenths / (10.0 * weightedTotal) +
            judgment.bonusLossTwentieths / (2000.0 * breakTotal)
    }
}

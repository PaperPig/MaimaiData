package com.paperpig.maimaidata.shared.judgment

enum class DxNoteType(val weight: Int) {
    TAP(1),
    HOLD(2),
    SLIDE(3),
    TOUCH(1),
    BREAK(5)
}

enum class DxOrdinaryJudgment(val baseLossTenths: Int) {
    GREAT(2),
    GOOD(5),
    MISS(10)
}

enum class DxBreakJudgment(val baseLossTenths: Int, val bonusLossTwentieths: Int) {
    DOWN_50(0, 5),
    DOWN_100(0, 10),
    GREAT_2000(10, 12),
    GREAT_1500(20, 12),
    GREAT_1250(25, 12),
    GOOD(30, 14),
    MISS(50, 20)
}

/**
 * Single-judgment deductions as fractions of achievement, with 0.01 equal to one percentage point.
 * `totals` are ordered TAP, HOLD, SLIDE, TOUCH, BREAK.
 */
class DxJudgmentLoss(private val totals: List<Int>) {
    init {
        require(totals.size == DxNoteType.entries.size) {
            "Expected ${DxNoteType.entries.size} note totals, got ${totals.size}"
        }
    }

    val weightedTotal: Long = DxNoteType.entries.sumOf { note ->
        totals[note.ordinal].toLong() * note.weight
    }

    fun ordinary(note: DxNoteType, judgment: DxOrdinaryJudgment): Double? {
        if (totals[note.ordinal] <= 0 || weightedTotal <= 0L) return null
        return note.weight * judgment.baseLossTenths / (10.0 * weightedTotal)
    }

    fun breakLoss(judgment: DxBreakJudgment): Double? {
        val breakTotal = totals[DxNoteType.BREAK.ordinal]
        if (breakTotal <= 0 || weightedTotal <= 0L) return null
        return judgment.baseLossTenths / (10.0 * weightedTotal) +
            judgment.bonusLossTwentieths / (2000.0 * breakTotal)
    }

    /**
     * Formats an ordinary note deduction as percentage with up to 5 fractional digits,
     * rounding down without trailing zeroes (equivalent to DecimalFormat("0.#####%") + DOWN).
     */
    fun ordinaryFormatted(note: DxNoteType, judgment: DxOrdinaryJudgment): String? {
        if (totals[note.ordinal] <= 0 || weightedTotal <= 0L) return null
        // Fraction * 100 * 100_000 = weight * baseLossTenths * 1_000_000 / weightedTotal.
        val numerator = note.weight.toLong() * judgment.baseLossTenths.toLong() * SCALE_DIVIDEND
        val scaled = numerator / weightedTotal
        return formatHundredThousandthsPercent(scaled)
    }

    /**
     * Formats a BREAK note deduction as percentage with up to 5 fractional digits,
     * rounding down without trailing zeroes (equivalent to DecimalFormat("0.#####%") + DOWN).
     */
    fun breakLossFormatted(judgment: DxBreakJudgment): String? {
        val breakTotal = totals[DxNoteType.BREAK.ordinal]
        if (breakTotal <= 0 || weightedTotal <= 0L) return null
        val breakTotalLong = breakTotal.toLong()

        // Term 1 (scaled by 10^7): baseLossTenths * 1_000_000 / weightedTotal
        val num1 = judgment.baseLossTenths.toLong() * SCALE_DIVIDEND
        val q1 = num1 / weightedTotal
        val r1 = num1 % weightedTotal

        // Term 2 (scaled by 10^7): bonusLossTwentieths * 5_000 / breakTotal
        val num2 = judgment.bonusLossTwentieths.toLong() * BONUS_SCALE_DIVIDEND
        val q2 = num2 / breakTotalLong
        val r2 = num2 % breakTotalLong

        // Carry 1 iff r1 / weightedTotal + r2 / breakTotal >= 1
        // i.e. r1 * breakTotal >= (breakTotal - r2) * weightedTotal (overflow-safe 64x64 compare).
        val carry = if (compareUnsignedProducts(r1, breakTotalLong, breakTotalLong - r2, weightedTotal) >= 0) {
            1L
        } else {
            0L
        }
        return formatHundredThousandthsPercent(q1 + q2 + carry)
    }

    private companion object {
        const val SCALE_DIVIDEND = 1_000_000L
        const val BONUS_SCALE_DIVIDEND = 5_000L
        const val FRACTION_SCALE = 100_000L

        fun formatHundredThousandthsPercent(scaled: Long): String {
            val integerPart = scaled / FRACTION_SCALE
            val fractionPart = scaled % FRACTION_SCALE
            if (fractionPart == 0L) return "$integerPart%"
            val trimmedFraction = fractionPart.toString().padStart(5, '0').trimEnd('0')
            return "$integerPart.$trimmedFraction%"
        }

        /**
         * Overflow-safe comparison of two products a * b and c * d where all values are non-negative.
         */
        fun compareUnsignedProducts(a: Long, b: Long, c: Long, d: Long): Int {
            val abHigh = multiplyHighNonNegative(a, b)
            val abLow = a * b
            val cdHigh = multiplyHighNonNegative(c, d)
            val cdLow = c * d
            return when {
                abHigh != cdHigh -> abHigh.toULong().compareTo(cdHigh.toULong())
                else -> abLow.toULong().compareTo(cdLow.toULong())
            }
        }

        fun multiplyHighNonNegative(x: Long, y: Long): Long {
            val xHigh = x ushr 32
            val xLow = x and 0xFFFFFFFFL
            val yHigh = y ushr 32
            val yLow = y and 0xFFFFFFFFL

            val lowLow = xLow * yLow
            val mid1 = xHigh * yLow
            val mid2 = xLow * yHigh
            val highHigh = xHigh * yHigh

            val carry = ((lowLow ushr 32) + (mid1 and 0xFFFFFFFFL) + (mid2 and 0xFFFFFFFFL)) ushr 32
            return highHigh + (mid1 ushr 32) + (mid2 ushr 32) + carry
        }
    }
}

package com.paperpig.maimaidata.ui

import android.widget.TextView
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.ViewJudgmentLossBinding
import com.paperpig.maimaidata.model.DxBreakJudgment
import com.paperpig.maimaidata.model.DxJudgmentLoss
import com.paperpig.maimaidata.model.DxNoteType
import com.paperpig.maimaidata.model.DxOrdinaryJudgment
import java.math.RoundingMode
import java.text.DecimalFormat

internal fun ViewJudgmentLossBinding.bindLoss(loss: DxJudgmentLoss) {
    val empty = root.resources.getString(R.string.song_detail_empty_value)
    val format = DecimalFormat("0.#####%").apply { roundingMode = RoundingMode.DOWN }
    fun formatted(value: Double?) = value?.let(format::format) ?: empty

    fun bindOrdinary(note: DxNoteType, great: TextView, good: TextView, miss: TextView) {
        great.text = formatted(loss.ordinary(note, DxOrdinaryJudgment.GREAT))
        good.text = formatted(loss.ordinary(note, DxOrdinaryJudgment.GOOD))
        miss.text = formatted(loss.ordinary(note, DxOrdinaryJudgment.MISS))
    }

    bindOrdinary(DxNoteType.TAP, tapGreatScore, tapGoodScore, tapMissScore)
    bindOrdinary(DxNoteType.HOLD, holdGreatScore, holdGoodScore, holdMissScore)
    bindOrdinary(DxNoteType.SLIDE, slideGreatScore, slideGoodScore, slideMissScore)
    bindOrdinary(DxNoteType.TOUCH, touchGreatScore, touchGoodScore, touchMissScore)
    breakGreat4xScore.text = formatted(loss.breakLoss(DxBreakJudgment.GREAT_2000))
    breakGreat3xScore.text = formatted(loss.breakLoss(DxBreakJudgment.GREAT_1500))
    breakGreat25xScore.text = formatted(loss.breakLoss(DxBreakJudgment.GREAT_1250))
    breakGoodScore.text = formatted(loss.breakLoss(DxBreakJudgment.GOOD))
    breakMissScore.text = formatted(loss.breakLoss(DxBreakJudgment.MISS))
    break50Score.text = formatted(loss.breakLoss(DxBreakJudgment.DOWN_50))
    break100Score.text = formatted(loss.breakLoss(DxBreakJudgment.DOWN_100))
}

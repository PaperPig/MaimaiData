package com.paperpig.maimaidata.ui

import android.widget.TextView
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.ViewJudgmentLossBinding
import com.paperpig.maimaidata.shared.judgment.DxBreakJudgment
import com.paperpig.maimaidata.shared.judgment.DxJudgmentLoss
import com.paperpig.maimaidata.shared.judgment.DxNoteType
import com.paperpig.maimaidata.shared.judgment.DxOrdinaryJudgment

internal fun ViewJudgmentLossBinding.bindLoss(loss: DxJudgmentLoss) {
    val empty = root.resources.getString(R.string.song_detail_empty_value)

    fun bindOrdinary(note: DxNoteType, great: TextView, good: TextView, miss: TextView) {
        great.text = loss.ordinaryFormatted(note, DxOrdinaryJudgment.GREAT) ?: empty
        good.text = loss.ordinaryFormatted(note, DxOrdinaryJudgment.GOOD) ?: empty
        miss.text = loss.ordinaryFormatted(note, DxOrdinaryJudgment.MISS) ?: empty
    }

    bindOrdinary(DxNoteType.TAP, tapGreatScore, tapGoodScore, tapMissScore)
    bindOrdinary(DxNoteType.HOLD, holdGreatScore, holdGoodScore, holdMissScore)
    bindOrdinary(DxNoteType.SLIDE, slideGreatScore, slideGoodScore, slideMissScore)
    bindOrdinary(DxNoteType.TOUCH, touchGreatScore, touchGoodScore, touchMissScore)
    breakGreat4xScore.text = loss.breakLossFormatted(DxBreakJudgment.GREAT_2000) ?: empty
    breakGreat3xScore.text = loss.breakLossFormatted(DxBreakJudgment.GREAT_1500) ?: empty
    breakGreat25xScore.text = loss.breakLossFormatted(DxBreakJudgment.GREAT_1250) ?: empty
    breakGoodScore.text = loss.breakLossFormatted(DxBreakJudgment.GOOD) ?: empty
    breakMissScore.text = loss.breakLossFormatted(DxBreakJudgment.MISS) ?: empty
    break50Score.text = loss.breakLossFormatted(DxBreakJudgment.DOWN_50) ?: empty
    break100Score.text = loss.breakLossFormatted(DxBreakJudgment.DOWN_100) ?: empty
}

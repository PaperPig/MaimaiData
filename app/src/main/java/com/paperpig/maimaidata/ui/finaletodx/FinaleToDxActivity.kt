package com.paperpig.maimaidata.ui.finaletodx

import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.core.widget.doAfterTextChanged
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.ActivityFinaleToDxBinding
import com.paperpig.maimaidata.ui.BaseActivity
import com.paperpig.maimaidata.utils.getInt

class FinaleToDxActivity : BaseActivity<ActivityFinaleToDxBinding>() {

    override val includeImeInBottomInset: Boolean = true


    private var tapCount = 0
    private var holdCount = 0
    private var slideCount = 0
    private var breakCount = 0
    private var dxPlayMaxScore = 0
    private var dxPlayMinScore = 0
    private var dxTotalScore = 0


    private var breakScore = 0

    private var tapPerfect = 0
    private var tapGreat = 0
    private var tapGood = 0
    private var tapMiss = 0

    private var holdPerfect = 0
    private var holdGreat = 0
    private var holdGood = 0
    private var holdMiss = 0

    private var slidePerfect = 0
    private var slideGreat = 0
    private var slideGood = 0
    private var slideMiss = 0

    private var breakPerfect = 0
    private var breakGreat = 0
    private var breakGood = 0
    private var breakMiss = 0

    override fun inflateBinding() = ActivityFinaleToDxBinding.inflate(layoutInflater)

    override fun topInsetTargetView(): View = binding.toolbarLayout.toolbar

    override fun bottomInsetTargetView(): View = binding.finaleScrollView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setSupportActionBar(binding.toolbarLayout.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
            setTitle(R.string.dx_score_transform)
        }

        with(binding) {
            val judgmentLabels = listOf(R.string.perfect, R.string.great, R.string.good, R.string.miss)
            val judgmentRows = listOf(
                R.string.tap to listOf(tapPerfectEt, tapGreatEt, tapGoodEt, tapMissEt),
                R.string.hold to listOf(holdPerfectEt, holdGreatEt, holdGoodEt, holdMissEt),
                R.string.slide to listOf(slidePerfectEt, slideGreatEt, slideGoodEt, slideMissEt),
                R.string._break to listOf(breakPerfectEt, breakGreatEt, breakGoodEt, breakMissEt)
            )
            for ((note, inputs) in judgmentRows) {
                inputs.forEachIndexed { column, input ->
                    input.contentDescription = getString(
                        R.string.finale_judgment_input_label, getString(note), getString(judgmentLabels[column])
                    )
                }
            }
            breakScoreEt.doAfterTextChanged { breakScoreLayout.error = null }

            calculate.setOnClickListener {
                getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(root.windowToken, 0)
                currentFocus?.clearFocus()
                breakScoreLayout.error = null

                tapPerfect = tapPerfectEt.text.toString().getInt()
                tapGreat = tapGreatEt.text.toString().getInt()
                tapGood = tapGoodEt.text.toString().getInt()
                tapMiss = tapMissEt.text.toString().getInt()

                holdPerfect = holdPerfectEt.text.toString().getInt()
                holdGreat = holdGreatEt.text.toString().getInt()
                holdGood = holdGoodEt.text.toString().getInt()
                holdMiss = holdMissEt.text.toString().getInt()

                slidePerfect = slidePerfectEt.text.toString().getInt()
                slideGreat = slideGreatEt.text.toString().getInt()
                slideGood = slideGoodEt.text.toString().getInt()
                slideMiss = slideMissEt.text.toString().getInt()

                breakPerfect = breakPerfectEt.text.toString().getInt()
                breakGreat = breakGreatEt.text.toString().getInt()
                breakGood = breakGoodEt.text.toString().getInt()
                breakMiss = breakMissEt.text.toString().getInt()
                breakScore = breakScoreEt.text.toString().getInt()


                tapCount = tapPerfect + tapGreat + tapGood + tapMiss
                holdCount = holdPerfect + holdGreat + holdGood + holdMiss
                slideCount = slidePerfect + slideGreat + slideGood + slideMiss
                breakCount = breakPerfect + breakGreat + breakGood + breakMiss

                dxTotalScore = tapCount * 10 + holdCount * 20 + slideCount * 30 + breakCount * 50
                if (dxTotalScore == 0) {
                    dxScore.setText(R.string.song_detail_empty_value)
                    tapPerfectEt.error = getString(R.string.finale_no_judgments)
                    tapPerfectEt.requestFocus()
                    return@setOnClickListener
                }
                dxPlayMaxScore = tapPerfect * 10 + tapGreat * 8 + tapGood * 5 +
                        holdPerfect * 20 + holdGreat * 16 + holdGood * 10 +
                        slidePerfect * 30 + slideGreat * 24 + slideGood * 15 +
                        breakPerfect * 50 + breakGreat * 40 + breakGood * 20

                dxPlayMinScore = tapPerfect * 10 + tapGreat * 8 + tapGood * 5 +
                        holdPerfect * 20 + holdGreat * 16 + holdGood * 10 +
                        slidePerfect * 30 + slideGreat * 24 + slideGood * 15 +
                        breakPerfect * 50 + breakGreat * 25 + breakGood * 20

                if (breakScore == 0) {
                    if (breakCount == 0) {
                        dxScore.text = getString(R.string.maimaidx_achievement_desc, dxPlayMaxScore.toFloat() / dxTotalScore * 100)
                        return@setOnClickListener
                    }
                    val dxMaxScore =
                        dxPlayMaxScore.toFloat() / dxTotalScore * 100 + breakPerfect.toFloat() / breakCount * 1 + breakGreat.toFloat() / breakCount * 0.4 + breakGood.toFloat() / breakCount * 0.3
                    val dxMinScore =
                        dxPlayMinScore.toFloat() / dxTotalScore * 100 + breakPerfect.toFloat() / breakCount * 0.5 + breakGreat.toFloat() / breakCount * 0.4 + breakGood.toFloat() / breakCount * 0.3


                    dxScore.text = String.format(
                        getString(R.string.finale_dx_achievement_range),
                        dxMinScore,
                        dxMaxScore
                    )
                } else {
                    if (breakGreat > 0 || breakGood > 0 || breakMiss > 0 || breakPerfect * 2600 < breakScore || breakPerfect * 2500 > breakScore) {
                        dxScore.setText(R.string.song_detail_empty_value)
                        breakScoreLayout.error = getString(R.string.finale_invalid_break_score)
                    } else {
                        val dxBreakScore =
                            1 - 0.25 * (breakCount * 2600 - breakScore) / 50 / breakCount
                        val dxCurrentScore =
                            dxPlayMaxScore.toFloat() / dxTotalScore * 100 + dxBreakScore

                        dxScore.text =
                            String.format(
                                getString(R.string.maimaidx_achievement_desc),
                                dxCurrentScore
                            )

                    }

                }

            }
        }

    }
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            android.R.id.home ->
                finish()
        }
        return true
    }
}
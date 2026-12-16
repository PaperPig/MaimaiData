package com.paperpig.maimaidata.widgets

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.view.animation.PathInterpolator
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.utils.toDp
import kotlin.math.ceil

class ChartBarView(
    context: Context, attrs: AttributeSet
) : View(context, attrs) {

    private val labels = listOf("Total", "Tap", "Hold", "Slide", "Touch", "Break")
    private val values = IntArray(labels.size)
    private val maxValues = IntArray(labels.size)
    private val ranks = IntArray(labels.size)
    private val displayRatios = FloatArray(labels.size)
    private val startRatios = FloatArray(labels.size)
    private val targetRatios = FloatArray(labels.size)
    private var showRank = false
    private var rankTextAlpha = 255
    private var transitionAnimator: ValueAnimator? = null
    private val transitionInterpolator = PathInterpolator(0.2f, 0f, 0f, 1f)
    private val emptyValue = context.getString(R.string.song_detail_empty_value)
    private val valueLabels = MutableList(labels.size) { "0" }
    private val rankLabels = MutableList(labels.size) { emptyValue }

    private val gap = 10.toDp()
    private val rankGap = 8.toDp()
    private val barHeight = 10.toDp()
    private val cornerRadius = barHeight / 2
    private val minBarWidth = 6.toDp()
    private val rankBadgeHeight = 19.toDp()
    private val rankBadgeRadius = 6.toDp()
    private val rankBadgePaddingH = 5.toDp()
    private val barRect = RectF()
    private val rankBadgeRect = RectF()

    private val labelColor = ContextCompat.getColor(context, R.color.song_detail_secondary)
    private val valueColor = ContextCompat.getColor(context, R.color.song_detail_text)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            13f,
            resources.displayMetrics
        )
        color = labelColor
        textAlign = Paint.Align.LEFT
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            13f,
            resources.displayMetrics
        )
        typeface = Typeface.DEFAULT_BOLD
        fontFeatureSettings = "tnum"
        color = valueColor
        textAlign = Paint.Align.RIGHT
    }
    private val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            11.5f,
            resources.displayMetrics
        )
        fontFeatureSettings = "tnum"
        color = labelColor
        textAlign = Paint.Align.CENTER
    }
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.song_detail_muted_surface)
    }

    private val rowHeight = maxOf(28.toDp(), valuePaint.descent() - valuePaint.ascent() + gap)
    private val labelWidth = labels.maxOf(labelPaint::measureText)
    private val minValueWidth = valuePaint.measureText("0000")
    private val minRankWidth = rankPaint.measureText("#0000")
    private var valueWidth = minValueWidth
    private var rankWidth = minRankWidth

    fun setMaxValues(maxList: List<Int>) {
        for (i in maxValues.indices) {
            maxValues[i] = (maxList.getOrNull(i) ?: 0).coerceAtLeast(0)
        }
        syncRatiosImmediately()
        invalidate()
    }

    fun setValues(newValues: List<Int>) {
        for (i in values.indices) {
            values[i] = (newValues.getOrNull(i) ?: 0).coerceAtLeast(0)
            valueLabels[i] = values[i].toString()
        }
        valueWidth = maxOf(minValueWidth, valueLabels.maxOf(valuePaint::measureText))
        syncRatiosImmediately()
        updateContentDescription()
        invalidate()
    }

    fun setShowRank(show: Boolean) {
        if (showRank == show) return
        showRank = show
        updateContentDescription()
        invalidate()
    }

    fun setRanks(newRanks: List<Int>) {
        applyRanks(newRanks)
        updateContentDescription()
        invalidate()
    }

    fun setScopeData(newRanks: List<Int>, newMaxValues: List<Int>, animate: Boolean) {
        val rankChanged = applyRanks(newRanks)
        if (newMaxValues.isNotEmpty()) {
            for (i in maxValues.indices) {
                maxValues[i] = (newMaxValues.getOrNull(i) ?: 0).coerceAtLeast(0)
            }
        }
        var ratioChanged = false
        for (i in labels.indices) {
            targetRatios[i] = computeTargetRatio(i)
            if (displayRatios[i] != targetRatios[i]) {
                ratioChanged = true
            }
        }
        updateContentDescription()

        if (animate && isLaidOut && (ratioChanged || rankChanged)) {
            transitionAnimator?.cancel()
            displayRatios.copyInto(startRatios)
            val animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 220L
                interpolator = transitionInterpolator
                addUpdateListener { anim ->
                    val fraction = anim.animatedFraction
                    for (i in labels.indices) {
                        displayRatios[i] = startRatios[i] + (targetRatios[i] - startRatios[i]) * fraction
                    }
                    if (rankChanged) {
                        rankTextAlpha = (90 + 165 * fraction).toInt().coerceIn(90, 255)
                    }
                    invalidate()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        rankTextAlpha = 255
                        if (transitionAnimator === animation) {
                            transitionAnimator = null
                        }
                    }

                    override fun onAnimationCancel(animation: Animator) {
                        rankTextAlpha = 255
                        if (transitionAnimator === animation) {
                            transitionAnimator = null
                        }
                    }
                })
            }
            transitionAnimator = animator
            animator.start()
        } else {
            transitionAnimator?.cancel()
            transitionAnimator = null
            targetRatios.copyInto(displayRatios)
            rankTextAlpha = 255
            invalidate()
        }
    }

    private fun applyRanks(newRanks: List<Int>): Boolean {
        var changed = false
        for (i in ranks.indices) {
            val next = (newRanks.getOrNull(i) ?: 0).coerceAtLeast(0)
            if (ranks[i] != next) {
                changed = true
            }
            ranks[i] = next
            rankLabels[i] = if (next > 0) "#$next" else emptyValue
        }
        rankWidth = maxOf(minRankWidth, rankLabels.maxOf(rankPaint::measureText))
        return changed
    }

    private fun computeTargetRatio(i: Int): Float {
        return if (values[i] > 0 && maxValues[i] > 0) {
            (values[i].toFloat() / maxValues[i]).coerceIn(0f, 1f)
        } else {
            0f
        }
    }

    private fun syncRatiosImmediately() {
        transitionAnimator?.cancel()
        transitionAnimator = null
        for (i in labels.indices) {
            targetRatios[i] = computeTargetRatio(i)
            displayRatios[i] = targetRatios[i]
        }
        rankTextAlpha = 255
    }

    private fun updateContentDescription() {
        contentDescription = labels.indices.joinToString { i ->
            if (showRank) "${labels[i]} ${valueLabels[i]} ${rankLabels[i]}"
            else "${labels[i]} ${valueLabels[i]}"
        }
    }

    fun setBarColor(@ColorRes colorRes: Int) {
        barPaint.color = ContextCompat.getColor(context, colorRes)
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredHeight = rowHeight * labels.size + paddingTop + paddingBottom
        setMeasuredDimension(
            getDefaultSize(suggestedMinimumWidth, widthMeasureSpec),
            resolveSize(ceil(desiredHeight).toInt(), heightMeasureSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val valueEnd = (width - paddingRight).toFloat()
        val rankBadgeWidth = rankWidth + rankBadgePaddingH * 2
        val countEnd = if (showRank) valueEnd - rankBadgeWidth - rankGap else valueEnd
        val barStart = paddingLeft + labelWidth + gap
        val trackWidth = (countEnd - valueWidth - gap - barStart).coerceAtLeast(0f)
        val minimumVisibleWidth = minOf(minBarWidth, trackWidth)
        val labelTextOffset = (labelPaint.descent() + labelPaint.ascent()) / 2
        val valueTextOffset = (valuePaint.descent() + valuePaint.ascent()) / 2
        val rankTextOffset = (rankPaint.descent() + rankPaint.ascent()) / 2

        for (i in labels.indices) {
            val centerY = paddingTop + rowHeight * (i + 0.5f)
            canvas.drawText(labels[i], paddingLeft.toFloat(), centerY - labelTextOffset, labelPaint)

            if (trackWidth > 0f) {
                barRect.set(barStart, centerY - cornerRadius, barStart + trackWidth, centerY + cornerRadius)
                canvas.drawRoundRect(barRect, cornerRadius, cornerRadius, trackPaint)

                if (displayRatios[i] > 0f) {
                    val barWidth = displayRatios[i] * trackWidth
                    barRect.right = barStart + barWidth.coerceIn(minimumVisibleWidth, trackWidth)
                    canvas.drawRoundRect(barRect, cornerRadius, cornerRadius, barPaint)
                }
            }

            canvas.drawText(valueLabels[i], countEnd, centerY - valueTextOffset, valuePaint)

            if (showRank) {
                val badgeLeft = valueEnd - rankBadgeWidth
                val badgeCenterX = badgeLeft + rankBadgeWidth / 2f
                if (ranks[i] > 0) {
                    rankBadgeRect.set(
                        badgeLeft,
                        centerY - rankBadgeHeight / 2f,
                        valueEnd,
                        centerY + rankBadgeHeight / 2f
                    )
                    canvas.drawRoundRect(rankBadgeRect, rankBadgeRadius, rankBadgeRadius, trackPaint)
                }
                rankPaint.alpha = rankTextAlpha
                canvas.drawText(rankLabels[i], badgeCenterX, centerY - rankTextOffset, rankPaint)
            }
        }
    }

    override fun onDetachedFromWindow() {
        transitionAnimator?.cancel()
        transitionAnimator = null
        super.onDetachedFromWindow()
    }
}

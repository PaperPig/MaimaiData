package com.paperpig.maimaidata.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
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
    private val maxValues = IntArray(labels.size) { 100 }
    private val valueLabels = MutableList(labels.size) { "0" }

    private val gap = 10.toDp()
    private val barHeight = 12.toDp()
    private val cornerRadius = barHeight / 2
    private val minBarWidth = 6.toDp()
    private val barRect = RectF()

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            13f,
            resources.displayMetrics
        )
    }
    private val labelColor = ContextCompat.getColor(context, R.color.song_detail_secondary)
    private val valueColor = ContextCompat.getColor(context, R.color.song_detail_text)
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.song_detail_muted_surface)
    }

    private val rowHeight = maxOf(26.toDp(), textPaint.descent() - textPaint.ascent() + gap)
    private val labelWidth = labels.maxOf(textPaint::measureText)
    private var valueWidth = textPaint.measureText("0")

    fun setMaxValues(maxList: List<Int>) {
        for (i in maxValues.indices) {
            maxValues[i] = (maxList.getOrNull(i) ?: 100).coerceAtLeast(1)
        }
        invalidate()
    }

    fun setValues(newValues: List<Int>) {
        for (i in values.indices) {
            values[i] = (newValues.getOrNull(i) ?: 0).coerceAtLeast(0)
            valueLabels[i] = values[i].toString()
        }
        valueWidth = valueLabels.maxOf(textPaint::measureText)
        contentDescription = labels.indices.joinToString { "${labels[it]} ${valueLabels[it]}" }
        invalidate()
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
        val barStart = paddingLeft + labelWidth + gap
        val trackWidth = (valueEnd - valueWidth - gap - barStart).coerceAtLeast(0f)
        val minimumVisibleWidth = minOf(minBarWidth, trackWidth)
        val textOffset = (textPaint.descent() + textPaint.ascent()) / 2

        for (i in labels.indices) {
            val centerY = paddingTop + rowHeight * (i + 0.5f)
            val baseline = centerY - textOffset
            textPaint.color = labelColor
            textPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(labels[i], paddingLeft.toFloat(), baseline, textPaint)

            if (trackWidth > 0f) {
                barRect.set(barStart, centerY - cornerRadius, barStart + trackWidth, centerY + cornerRadius)
                canvas.drawRoundRect(barRect, cornerRadius, cornerRadius, trackPaint)

                if (values[i] > 0) {
                    val barWidth = values[i].toFloat() / maxValues[i] * trackWidth
                    barRect.right = barStart + barWidth.coerceIn(minimumVisibleWidth, trackWidth)
                    canvas.drawRoundRect(barRect, cornerRadius, cornerRadius, barPaint)
                }
            }

            textPaint.color = valueColor
            textPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(valueLabels[i], valueEnd, baseline, textPaint)
        }
    }
}

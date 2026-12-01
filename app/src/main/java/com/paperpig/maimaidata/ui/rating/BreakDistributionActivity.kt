package com.paperpig.maimaidata.ui.rating

import android.content.res.ColorStateList
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.shape.MaterialShapeDrawable
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.ActivityBreakDistributionBinding
import com.paperpig.maimaidata.databinding.ViewJudgmentLossBinding
import com.paperpig.maimaidata.model.DxJudgmentLoss
import com.paperpig.maimaidata.ui.BaseActivity
import com.paperpig.maimaidata.ui.bindLoss
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class BreakDistributionActivity : BaseActivity<ActivityBreakDistributionBinding>() {
    override val includeImeInBottomInset = true

    private val noteLabels = listOf(R.string.tap, R.string.hold, R.string.slide, R.string.touch, R.string._break)
    private val inputLabels = listOf(R.string.break_count_label, R.string.perfect, R.string.great,
        R.string.good, R.string.miss)
    private lateinit var inputs: List<List<EditText?>>
    private var calculation: Job? = null
    private var results: Iterator<BreakDistributionCalculator.Distribution>? = null
    private var displayedResults = 0

    override fun inflateBinding() = ActivityBreakDistributionBinding.inflate(layoutInflater)
    override fun topInsetTargetView() = binding.toolbarLayout.toolbar
    override fun bottomInsetTargetView() = binding.breakScroll

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding.toolbarLayout.toolbar.apply {
            setTitle(R.string.break_distribution)
            setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material)
            setNavigationContentDescription(androidx.appcompat.R.string.abc_action_bar_up_description)
            setNavigationOnClickListener { finish() }
        }

        val savedInputs = savedInstanceState?.getStringArrayList(STATE_INPUTS).orEmpty().iterator()
        addRow(binding.judgments, listOf(R.string.song_detail_note_type, R.string.break_count_label,
            R.string.break_perfect_short, R.string.break_great_short, R.string.break_good_short,
            R.string.break_miss_short).map { cell(getString(it), heading = true) }, firstWeight = 1.4f, heading = true)
        inputs = noteLabels.mapIndexed { row, label ->
            val note = getString(label)
            val fields = inputLabels.mapIndexed { column, input ->
                if (column == 1 && row != noteLabels.lastIndex) null else EditText(this).apply {
                    inputType = InputType.TYPE_CLASS_NUMBER
                    isSingleLine = true
                    gravity = Gravity.CENTER
                    textSize = 14f
                    hint = "0"
                    contentDescription = getString(R.string.break_input_label, note, getString(input))
                    setPadding(0, 0, 0, 0)
                    minimumHeight = dp(48)
                    importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
                    if (savedInputs.hasNext()) setText(savedInputs.next())
                }
            }
            addRow(binding.judgments, listOf(cell(note)) + fields.map { it ?: cell("—") }, firstWeight = 1.4f)
            fields
        }
        binding.target.setText(savedInstanceState?.getString(STATE_TARGET))
        binding.target.isSaveEnabled = false

        for (row in inputs) {
            row.forEach { input -> input?.doAfterTextChanged { clearResults() } }
        }
        binding.target.doAfterTextChanged {
            binding.targetLayout.error = null
            clearResults()
        }
        binding.showJudgmentLoss.setOnClickListener { showJudgmentLoss() }
        binding.calculateBreak.setOnClickListener { calculate() }
        binding.moreDistributions.setOnClickListener { appendResults() }

        if (savedInstanceState?.getBoolean(STATE_CALCULATED) == true) calculate()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(STATE_INPUTS, ArrayList(inputs.flatten().filterNotNull().map { it.text.toString() }))
        outState.putString(STATE_TARGET, binding.target.text.toString())
        outState.putBoolean(STATE_CALCULATED, calculation != null || results != null)
    }

    private fun calculate() {
        clearResults()
        val judgments = readJudgments() ?: return
        val targetText = binding.target.text.toString().trim()
        val target = targetText.replace(',', '.').toDoubleOrNull()
        if (targetText.isNotEmpty() && (target == null || target !in 0.0..101.0)) {
            binding.targetLayout.error = getString(R.string.break_target_error)
            return
        }
        getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(binding.root.windowToken, 0)
        currentFocus?.clearFocus()
        binding.breakStatus.setText(R.string.break_calculating)
        binding.breakStatus.isVisible = true
        binding.calculateBreak.isEnabled = false
        calculation = lifecycleScope.launch {
            results = withContext(Dispatchers.Default) { BreakDistributionCalculator.calculate(judgments, target) }
            calculation = null
            binding.calculateBreak.isEnabled = true
            appendResults()
        }
    }

    private fun readJudgments(): List<BreakDistributionCalculator.Judgments>? {
        return inputs.mapIndexed { row, fields ->
            val counts = fields.map { readCount(it) ?: return null }
            val judgments = BreakDistributionCalculator.Judgments(counts[0], counts[1], counts[2], counts[3], counts[4])
            val error = when {
                !judgments.isValid -> getString(R.string.break_count_error, getString(noteLabels[row]))
                row == inputs.lastIndex && judgments.total == 0 -> getString(R.string.break_total_error)
                else -> null
            }
            if (error != null) {
                fields[0]?.error = error
                fields[0]?.requestFocus()
                return null
            }
            judgments
        }
    }

    private fun readCount(field: EditText?): Int? {
        val value = field?.text?.toString()?.trim().orEmpty()
        if (value.isEmpty()) return 0
        val count = value.toIntOrNull()?.takeIf { it >= 0 }
        if (count == null) {
            field?.error = getString(R.string.break_number_error)
            field?.requestFocus()
        }
        return count
    }

    private fun showJudgmentLoss() {
        val totals = inputs.map { readCount(it.first()) ?: return }
        val loss = DxJudgmentLoss(totals)
        if (loss.weightedTotal == 0L) {
            inputs.first().first()?.apply {
                error = getString(R.string.break_note_total_error)
                requestFocus()
            }
            return
        }

        getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(binding.root.windowToken, 0)
        currentFocus?.clearFocus()
        val scroll = ScrollView(this).apply { setPadding(dp(16), 0, dp(16), dp(12)) }
        ViewJudgmentLossBinding.inflate(layoutInflater, scroll, true).bindLoss(loss)

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.song_detail_judgment_loss)
            .setView(scroll)
            .setPositiveButton(R.string.common_confirm, null)
            .apply {
                (background as? MaterialShapeDrawable)?.fillColor = ColorStateList.valueOf(
                    ContextCompat.getColor(this@BreakDistributionActivity, R.color.white)
                )
            }
            .show()
    }

    private fun clearResults() {
        calculation?.cancel()
        calculation = null
        results = null
        displayedResults = 0
        binding.distributions.removeAllViews()
        binding.breakStatus.isVisible = false
        binding.moreDistributions.isVisible = false
        binding.calculateBreak.isEnabled = true
    }

    private fun appendResults() {
        val iterator = results ?: return
        if (displayedResults == 0 && iterator.hasNext()) {
            addRow(binding.distributions, listOf(R.string.achievement, R.string.down50, R.string.down100,
                R.string.break_great_2000, R.string.break_great_1500, R.string.break_great_1250)
                .map { cell(getString(it), heading = true) }, firstWeight = 2.25f, heading = true)
        }
        repeat(10) {
            if (iterator.hasNext()) {
                val result = iterator.next()
                val achievement = getString(R.string.break_result_achievement, result.achievement)
                val counts = listOf(result.down50, result.down100, result.great2000, result.great1500, result.great1250)
                addRow(binding.distributions, listOf(cell(achievement)) + counts.map { cell(it.toString()) },
                    firstWeight = 2.25f)
                displayedResults++
            }
        }
        binding.breakStatus.text = if (displayedResults == 0) getString(R.string.break_no_results)
            else getString(R.string.break_result_count, displayedResults)
        binding.moreDistributions.isVisible = iterator.hasNext()
    }

    private fun addRow(
        table: LinearLayout, cells: List<View>, firstWeight: Float, heading: Boolean = false
    ) {
        val row = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            if (heading) setBackgroundResource(R.color.status_box_bg)
        }
        val cellHeight = if (heading) LinearLayout.LayoutParams.MATCH_PARENT
            else LinearLayout.LayoutParams.WRAP_CONTENT
        cells.forEachIndexed { index, view ->
            row.addView(view, LinearLayout.LayoutParams(0, cellHeight,
                if (index == 0) firstWeight else 1f))
        }
        table.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT))
    }

    private fun cell(value: String, heading: Boolean = false) = TextView(this).apply {
        gravity = Gravity.CENTER
        setPadding(dp(2), dp(8), dp(2), dp(8))
        text = value
        setTextAppearance(if (heading) R.style.TextAppearance_Material3_LabelSmall
            else R.style.TextAppearance_Material3_BodySmall)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

    private companion object {
        const val STATE_INPUTS = "break_inputs"
        const val STATE_TARGET = "break_target"
        const val STATE_CALCULATED = "break_calculated"
    }
}

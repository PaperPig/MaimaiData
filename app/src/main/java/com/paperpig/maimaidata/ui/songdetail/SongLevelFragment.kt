package com.paperpig.maimaidata.ui.songdetail

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.Typeface
import android.text.TextUtils
import android.view.Gravity
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.lifecycleScope
import com.paperpig.maimaidata.MaimaiDataApplication
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.FragmentSongLevelBinding
import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.db.entity.RecordEntity
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.model.ChartNotesRank
import com.paperpig.maimaidata.model.DifficultyType
import com.paperpig.maimaidata.model.FriendChartKey
import com.paperpig.maimaidata.model.FriendRanking
import com.paperpig.maimaidata.shared.judgment.DxJudgmentLoss
import com.paperpig.maimaidata.model.NoteRankScope
import com.paperpig.maimaidata.repository.ChartRepository
import com.paperpig.maimaidata.repository.ChartStatsRepository
import com.paperpig.maimaidata.ui.BaseFragment
import com.paperpig.maimaidata.ui.bindLoss
import com.paperpig.maimaidata.utils.Constants
import com.paperpig.maimaidata.utils.FriendStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.paperpig.maimaidata.utils.applyBottomSystemBarsPadding
import com.paperpig.maimaidata.utils.setCopyOnLongClick
import com.paperpig.maimaidata.utils.setShrinkOnTouch
import com.paperpig.maimaidata.utils.toDp
import java.math.BigDecimal
import java.math.RoundingMode

private const val ARG_SONG_DATA = "song_data"
private const val ARG_POSITION = "position"
private const val ARG_RECORD = "record"


class SongLevelFragment : BaseFragment<FragmentSongLevelBinding>() {
    private lateinit var binding: FragmentSongLevelBinding
    private lateinit var data: SongWithChartsEntity
    private var record: RecordEntity? = null
    private var position: Int = 0
    private var scopeIndicatorAnimator: ValueAnimator? = null
    private var friendRankingJob: Job? = null

    override fun onResume() {
        super.onResume()
        refreshFriendRankings()
    }

    private fun refreshFriendRankings() {
        if (!::binding.isInitialized || view == null) return
        val chart = data.charts[position]
        val key = FriendChartKey.fromCatalog(data.songData.id, chart.difficultyType)
        friendRankingJob?.cancel()
        binding.friendRankingPanel.isVisible = false
        binding.friendRankingList.removeAllViews()
        if (key == null) return
        friendRankingJob = viewLifecycleOwner.lifecycleScope.launch {
            val ranks = try {
                withContext(Dispatchers.IO) { FriendStore.getInstance().getChartRankings(key) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return@launch // A friend cache error must not prevent local song details.
            }
            if (ranks.isEmpty()) return@launch
            binding.friendRankingPanel.isVisible = true
            ranks.forEach { addFriendRankingRow(it) }
        }
    }

    // 三列分别对齐名次、昵称和达成率，长昵称使用中间列的剩余空间。
    private fun addFriendRankingRow(entry: FriendRanking) {
        val context = requireContext()
        val row = TableRow(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 5.toDp().toInt(), 0, 5.toDp().toInt())
        }
        val rank = TextView(context).apply {
            text = getString(R.string.song_friend_ranking_rank, entry.rank)
            setTextAppearance(R.style.SongDetailLabel)
            fontFeatureSettings = "tnum"
            isSingleLine = true
        }
        val name = TextView(context).apply {
            text = entry.friend.effectiveDisplayName
            setTextAppearance(R.style.SongDetailValue)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            setPaddingRelative(8.toDp().toInt(), 0, 12.toDp().toInt(), 0)
        }
        val value = TextView(context).apply {
            text = getString(R.string.song_friend_ranking_achievement, BigDecimal.valueOf(entry.achievement.toLong(), 4).toPlainString())
            setTextAppearance(R.style.SongDetailValue)
            fontFeatureSettings = "tnum"
            isSingleLine = true
            gravity = Gravity.END
        }
        val wrapContent = ViewGroup.LayoutParams.WRAP_CONTENT
        row.addView(rank, wrapContent, wrapContent)
        row.addView(name, wrapContent, wrapContent)
        row.addView(value, wrapContent, wrapContent)
        binding.friendRankingList.addView(row)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            data = it.getParcelable<SongWithChartsEntity>(ARG_SONG_DATA)!!
            position = it.getInt(ARG_POSITION)
            record = it.getParcelable<RecordEntity>(ARG_RECORD)
        }
    }


    override fun getViewBinding(container: ViewGroup?): FragmentSongLevelBinding {
        binding = FragmentSongLevelBinding.inflate(layoutInflater, container, false)
        return binding
    }


    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.root.applyBottomSystemBarsPadding(
            includeHorizontal = true,
            useRootInsets = true
        )

        // 标明 Buddy 成绩是两人合计，避免将它误读为当前谱面一侧的成绩。
        val chart = data.charts[position]
        val isBuddy = data.songData.buddy != null
        if (isBuddy) {
            binding.chartAchievementLabel.setText(R.string.song_detail_buddy_achievement)
        }

        val chartRecord = record
        binding.chartStatusGroup.isVisible = chartRecord != null
        binding.recordTips.isVisible = chartRecord == null
        if (chartRecord != null) {
            binding.chartAchievement.text =
                getString(R.string.maimaidx_achievement_desc, chartRecord.achievements)
            binding.chartRank.setImageResource(chartRecord.getRankIcon())
            binding.chartRank.contentDescription = chartRecord.rate.uppercase().replace('P', '+')
            binding.chartFcap.setImageResource(chartRecord.getFcIcon())
            binding.chartFcap.contentDescription = when (chartRecord.fc) {
                "fcp" -> "FC+"
                "app" -> "AP+"
                else -> chartRecord.fc.uppercase().ifBlank { null }
            }
            binding.chartFsfsd.setImageResource(chartRecord.getFsIcon())
            binding.chartFsfsd.contentDescription = chartRecord.fs.uppercase().replace('P', '+')
                .ifBlank { null }
        } else {
            binding.recordTips.setOnClickListener {
                Toast.makeText(context, R.string.no_record_tips, Toast.LENGTH_LONG).show()
            }
        }
        // 双人合计分数按两侧谱面的总物量计算满分和星级，切换 1P/2P 时使用同一基准。
        val noteCount = if (isBuddy) {
            data.charts.takeIf { it.size == 2 && it.all { side -> side.notesTotal > 0 } }
                ?.sumOf { it.notesTotal } ?: 0
        } else {
            chart.notesTotal
        }
        val maxDxScore = noteCount * 3
        val dxScore = chartRecord?.dxScore ?: 0
        val emptyValue = getString(R.string.song_detail_empty_value)
        binding.chartDxScoreLabel.setText(
            if (isBuddy) R.string.song_detail_buddy_dx_score else R.string.song_detail_dx_score
        )
        // 缺少成绩时仍展示谱面满分，缺少物量时用占位符代替满分。
        binding.chartDxScore.text = getString(
            R.string.song_detail_dx_score_with_max,
            dxScore.takeIf { it > 0 }?.toString() ?: emptyValue,
            maxDxScore.takeIf { it > 0 }?.toString() ?: emptyValue
        )
        val stars = if (dxScore in 1..maxDxScore) {
            val percentage = dxScore * 100L / maxDxScore
            listOf(85, 90, 93, 95, 97).count { percentage >= it }
        } else {
            0
        }
        // 每个星级使用舞萌 DX NET 对应的完整徽章，保留各档位的颜色和样式。
        val starsDrawable = when (stars) {
            1 -> R.drawable.music_icon_dxstar_detail_1
            2 -> R.drawable.music_icon_dxstar_detail_2
            3 -> R.drawable.music_icon_dxstar_detail_3
            4 -> R.drawable.music_icon_dxstar_detail_4
            5 -> R.drawable.music_icon_dxstar_detail_5
            else -> 0
        }
        binding.chartDxStars.isVisible = starsDrawable != 0
        binding.chartDxStars.setImageResource(starsDrawable)
        // 按星数收紧显示区域，去掉原图两侧的透明留白并保留星星大小。
        binding.chartDxStars.updateLayoutParams {
            width = (stars * 16).toDp().toInt()
        }
        binding.chartDxStars.contentDescription = getString(R.string.song_detail_dx_stars, stars)

        val songData = data.songData
        //显示拟合定数
        ChartStatsRepository.getInstance(AppDataBase.getInstance().chartStatsDao())
            .getChartStatsBySongIdAndDifficultyIndex(songData.id, position).observe(viewLifecycleOwner) { stats ->
                binding.songFitDiff.text = stats?.fitDiff?.let {
                    BigDecimal(it).setScale(2, RoundingMode.HALF_UP).toString()
                } ?: getString(R.string.song_detail_empty_value)
            }


        chart.oldDs?.let {
            binding.oldLevel.isVisible = true
            if (it < chart.ds) {
                binding.songLevel.setTextColor(
                    ContextCompat.getColor(
                        requireContext(),
                        R.color.song_detail_increase_text
                    )
                )
                binding.songLevel.text = getString(R.string.inner_level_up, chart.ds)
                binding.oldLevel.text =
                    getString(R.string.inner_level_old, it)
            } else if (it > chart.ds) {
                binding.songLevel.setTextColor(
                    ContextCompat.getColor(
                        requireContext(),
                        R.color.song_detail_good_text
                    )
                )
                binding.songLevel.text = getString(R.string.inner_level_down, chart.ds)
                binding.oldLevel.text =
                    getString(R.string.inner_level_old, it)
            } else {
                binding.songLevel.text = "${chart.ds}"
                binding.oldLevel.text =
                    getString(R.string.inner_level_old, it)
            }
        } ?: run {
            binding.songLevel.text = chart.ds.toString()
        }

        binding.chartDesigner.apply {
            text = data.charts[position].charter

            setShrinkOnTouch()
            setCopyOnLongClick(data.charts[position].charter)
        }

        val isUtage = chart.difficultyType == DifficultyType.UTAGE ||
            chart.difficultyType == DifficultyType.UTAGE_PLAYER2
        val canToggleLevelScope = !isUtage && chart.level.isNotBlank()
        val defaultMaxValues = if (!isUtage) {
            (MaimaiDataApplication.instance.maxNotesStats?.let {
                listOf(
                    it.total,
                    it.tap,
                    it.hold,
                    it.slide,
                    it.touch,
                    it.break_
                )
            }) ?: emptyList()
        } else {
            emptyList()
        }
        binding.chartView.setMaxValues(defaultMaxValues)
        val noteValueList = listOf(
            chart.notesTotal,
            chart.notesTap,
            chart.notesHold,
            chart.notesSlide,
            chart.notesTouch,
            chart.notesBreak
        )
        binding.chartView.setValues(noteValueList)

        binding.chartView.setBarColor(songData.bgColor)

        binding.chartView.setShowRank(true)
        binding.noteDistributionScopeToggle.isVisible = canToggleLevelScope

        var currentScope = NoteRankScope.ALL
        var lastRenderedScope: NoteRankScope? = null
        var allRank: ChartNotesRank? = null
        var sameLevelRank: ChartNotesRank? = null

        fun renderRankScope() {
            val stats = if (currentScope == NoteRankScope.SAME_LEVEL && canToggleLevelScope) {
                sameLevelRank
            } else {
                allRank
            }
            val animate = lastRenderedScope != null && lastRenderedScope != currentScope
            lastRenderedScope = currentScope
            val maxValues = stats?.maxValues()?.takeIf { values -> values.any { it > 0 } }
                ?: if (currentScope == NoteRankScope.ALL) defaultMaxValues else emptyList()
            binding.chartView.setScopeData(stats?.ranks().orEmpty(), maxValues, animate = animate)
            if (canToggleLevelScope) {
                updateScopeOption(binding.noteScopeAll, currentScope == NoteRankScope.ALL)
                updateScopeOption(
                    binding.noteScopeSameLevel,
                    currentScope == NoteRankScope.SAME_LEVEL
                )
                val selectedView = if (currentScope == NoteRankScope.SAME_LEVEL) {
                    binding.noteScopeSameLevel
                } else {
                    binding.noteScopeAll
                }
                moveScopeIndicator(selectedView, animate = animate)
            }
        }

        val chartRepository = ChartRepository.getInstance(AppDataBase.getInstance().chartDao())
        chartRepository.getChartNotesRank(chart, level = null)
            .observe(viewLifecycleOwner) { rank ->
                allRank = rank
                renderRankScope()
            }
        if (canToggleLevelScope) {
            binding.noteScopeSameLevel.text =
                getString(R.string.song_detail_note_scope_same_level, chart.level)
            chartRepository.getChartNotesRank(chart, level = chart.level)
                .observe(viewLifecycleOwner) { rank ->
                    sameLevelRank = rank
                    renderRankScope()
                }
            val hostActivity = activity as? SongDetailActivity
            val selectScope = { scope: NoteRankScope ->
                if (hostActivity != null) {
                    hostActivity.setNoteRankScope(scope)
                } else {
                    currentScope = scope
                    renderRankScope()
                }
            }
            binding.noteScopeAll.setOnClickListener { selectScope(NoteRankScope.ALL) }
            binding.noteScopeSameLevel.setOnClickListener {
                selectScope(NoteRankScope.SAME_LEVEL)
            }
            if (hostActivity != null) {
                hostActivity.noteRankScope.observe(viewLifecycleOwner) { scope ->
                    currentScope = scope
                    renderRankScope()
                }
            } else {
                renderRankScope()
            }
        } else {
            renderRankScope()
        }

        binding.judgmentLossTable.bindLoss(DxJudgmentLoss(noteValueList.drop(1)))
        if (chart.type == Constants.CHART_TYPE_DX) {
            binding.finaleGroup.visibility = View.GONE
        } else {
            binding.finaleGroup.visibility = View.VISIBLE
            binding.finaleAchievement.text =
                String.format(
                    getString(R.string.maimai_achievement_format), BigDecimal(
                        (chart.notesTap * 500 + chart.notesHold * 1000 + chart.notesSlide * 1500 + chart.notesBreak * 2600) * 1.0 /
                                (chart.notesTap * 500 + chart.notesHold * 1000 + chart.notesSlide * 1500 + chart.notesBreak * 2500) * 100
                    ).setScale(2, RoundingMode.DOWN)
                )
        }
    }


    private fun moveScopeIndicator(target: TextView, animate: Boolean) {
        if (target.width == 0 || target.height == 0) {
            target.doOnLayout { applyScopeIndicatorPosition(it, animate = false) }
        } else {
            applyScopeIndicatorPosition(target, animate)
        }
    }

    private fun applyScopeIndicatorPosition(target: View, animate: Boolean) {
        val indicator = binding.noteScopeIndicator
        val targetX = target.left.toFloat()
        val targetWidth = target.width
        val targetHeight = target.height
        scopeIndicatorAnimator?.cancel()

        if (!animate || indicator.width == 0) {
            indicator.updateLayoutParams {
                width = targetWidth
                height = targetHeight
            }
            indicator.translationX = targetX
            scopeIndicatorAnimator = null
            return
        }

        val startX = indicator.translationX
        val startWidth = indicator.width
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 220L
            interpolator = PathInterpolator(0.2f, 0f, 0f, 1f)
            addUpdateListener { anim ->
                val fraction = anim.animatedFraction
                indicator.translationX = startX + (targetX - startX) * fraction
                val interpolatedWidth = (startWidth + (targetWidth - startWidth) * fraction).toInt()
                if (indicator.layoutParams.width != interpolatedWidth ||
                    indicator.layoutParams.height != targetHeight
                ) {
                    indicator.updateLayoutParams {
                        width = interpolatedWidth
                        height = targetHeight
                    }
                }
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (scopeIndicatorAnimator === animation) {
                        scopeIndicatorAnimator = null
                    }
                }

                override fun onAnimationCancel(animation: Animator) {
                    if (scopeIndicatorAnimator === animation) {
                        scopeIndicatorAnimator = null
                    }
                }
            })
        }
        scopeIndicatorAnimator = animator
        animator.start()
    }

    override fun onDestroyView() {
        friendRankingJob?.cancel()
        scopeIndicatorAnimator?.cancel()
        scopeIndicatorAnimator = null
        super.onDestroyView()
    }

    private fun updateScopeOption(view: TextView, selected: Boolean) {
        view.isSelected = selected
        view.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                if (selected) R.color.song_detail_text else R.color.song_detail_secondary
            )
        )
        view.typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    companion object {
        fun newInstance(chart: SongWithChartsEntity, position: Int, record: RecordEntity?) =
            SongLevelFragment().apply {
                arguments = Bundle().apply {
                    putParcelable(ARG_SONG_DATA, chart)
                    putInt(ARG_POSITION, position)
                    putParcelable(ARG_RECORD, record)
                }
            }
    }
}

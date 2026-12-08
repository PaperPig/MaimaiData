package com.paperpig.maimaidata.ui.songdetail

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import com.paperpig.maimaidata.MaimaiDataApplication
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.FragmentSongLevelBinding
import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.db.entity.RecordEntity
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.model.DxJudgmentLoss
import com.paperpig.maimaidata.repository.ChartStatsRepository
import com.paperpig.maimaidata.ui.BaseFragment
import com.paperpig.maimaidata.ui.bindLoss
import com.paperpig.maimaidata.utils.Constants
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

        binding.chartView.setMaxValues((MaimaiDataApplication.instance.maxNotesStats?.let {
            listOf(
                it.total,
                it.tap,
                it.hold,
                it.slide,
                it.touch,
                it.break_
            )
        }) ?: emptyList())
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

package com.paperpig.maimaidata.ui.songdetail

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.paperpig.maimaidata.MaimaiDataApplication
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.FragmentSongLevelBinding
import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.db.entity.RecordEntity
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.repository.ChartStatsRepository
import com.paperpig.maimaidata.ui.BaseFragment
import com.paperpig.maimaidata.utils.Constants
import com.paperpig.maimaidata.utils.applyBottomSystemBarsPadding
import com.paperpig.maimaidata.utils.setCopyOnLongClick
import com.paperpig.maimaidata.utils.setShrinkOnTouch
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat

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
        val chart = data.charts[position]
        val songData = data.songData
        //显示拟合定数
        ChartStatsRepository.getInstance(AppDataBase.getInstance().chartStatsDao())
            .getChartStatsBySongIdAndDifficultyIndex(songData.id, position).observe(viewLifecycleOwner) { stats ->
                binding.songFitDiff.text = stats?.fitDiff?.let {
                    BigDecimal(it).setScale(2, RoundingMode.HALF_UP).toString()
                } ?: getString(R.string.song_detail_empty_value)
            }

        val totalScore =
            (chart.notesTap + chart.notesTouch) + chart.notesHold * 2 + chart.notesSlide * 3 + chart.notesBreak * 5
        val format = DecimalFormat("0.#####%")
        format.roundingMode = RoundingMode.DOWN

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

        binding.tapGreatScore.text = format.format(1f / totalScore * 0.2)
        binding.tapGoodScore.text = format.format(1f / totalScore * 0.5)
        binding.tapMissScore.text = format.format(1f / totalScore)
        binding.holdGreatScore.text = format.format(2f / totalScore * 0.2)
        binding.holdGoodScore.text = format.format(2f / totalScore * 0.5)
        binding.holdMissScore.text = format.format(2f / totalScore)
        binding.slideGreatScore.text = format.format(3f / totalScore * 0.2)
        binding.slideGoodScore.text = format.format(3f / totalScore * 0.5)
        binding.slideMissScore.text = format.format(3f / totalScore)
        binding.breakGreat4xScore.text =
            format.format(5f / totalScore * 0.2 + (0.01 / chart.notesBreak) * 0.6)
        binding.breakGreat3xScore.text =
            format.format(5f / totalScore * 0.4 + (0.01 / chart.notesBreak) * 0.6)
        binding.breakGreat25xScore.text =
            format.format(5f / totalScore * 0.5 + (0.01 / chart.notesBreak) * 0.6)
        binding.breakGoodScore.text =
            format.format(5f / totalScore * 0.6 + (0.01 / chart.notesBreak) * 0.7)
        binding.breakMissScore.text = format.format(5f / totalScore + 0.01 / chart.notesBreak)
        binding.break50Score.text = format.format(0.01 / chart.notesBreak * 0.25)
        binding.break100Score.text = (format.format((0.01 / chart.notesBreak) * 0.5))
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

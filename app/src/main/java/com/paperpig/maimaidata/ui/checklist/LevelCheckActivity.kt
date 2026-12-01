package com.paperpig.maimaidata.ui.checklist

import android.os.Bundle
import android.view.MenuItem
import android.view.View
import androidx.lifecycle.MediatorLiveData
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.ActivityLevelCheckBinding
import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.db.entity.RecordEntity
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.repository.RecordRepository
import com.paperpig.maimaidata.repository.SongWithChartRepository
import com.paperpig.maimaidata.ui.BaseActivity
import com.paperpig.maimaidata.utils.SpUtil
import com.paperpig.maimaidata.utils.applyBottomSystemBarsMargin

private const val STATE_DISPLAY_MODE = "level_song_display_mode"

class LevelCheckActivity : BaseActivity<ActivityLevelCheckBinding>() {
    private val levelCheckAdapter = LevelCheckAdapter()

    override fun inflateBinding() = ActivityLevelCheckBinding.inflate(layoutInflater)

    override fun topInsetTargetView(): View = binding.toolbarLayout.toolbar

    override fun bottomInsetTargetView(): View = binding.levelCheckRecycler

    /** 横屏时让选择卡片与下方进度卡共用左右安全边距。 */
    override fun onApplyCustomEdgeToEdgeInsets() {
        binding.levelSelectorCard.applyBottomSystemBarsMargin(includeBottom = false)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setSupportActionBar(binding.toolbarLayout.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
        }
        supportActionBar?.title = getString(R.string.level_query)

        initView()
        binding.switchBtn.setupCheckDisplay(
            savedInstanceState?.getString(STATE_DISPLAY_MODE), levelCheckAdapter::updateDisplay
        )
        getData()
    }

    /** 页面重建时恢复当前曲绘标记。 */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_DISPLAY_MODE, levelCheckAdapter.displayMode.name)
    }

    private fun getData() {
        var songs: List<SongWithChartsEntity>? = null
        var records: List<RecordEntity>? = null
        //获取所有的歌曲
        val allSongs = SongWithChartRepository.getInstance(
            AppDataBase.getInstance().songWithChartDao(),
        ).getAllSongWithCharts()
        //获取所有的记录
        val allRecords =
            RecordRepository.getInstance(AppDataBase.getInstance().recordDao()).getAllRecord()
        //使用MediatorLiveData来监听两个LiveData的变化
        MediatorLiveData<Pair<List<SongWithChartsEntity>, List<RecordEntity>>>().apply {
            addSource(allSongs) { newSongs ->
                songs = newSongs
                if (songs != null && records != null) {
                    value = Pair(songs!!, records!!)
                }
            }
            addSource(allRecords) { newRecords ->
                records = newRecords
                if (songs != null && records != null) {
                    value = Pair(songs!!, records!!)
                }
            }
            observe(this@LevelCheckActivity) { (songs, records) ->
                levelCheckAdapter.setData(songs, records)
            }
        }
    }

    private fun initView() {
        // 逐级统计需要具体等级，因此跳过筛选列表里的 ALL。
        val levels = resources.getStringArray(R.array.dxp_song_level).drop(1)
        binding.levelCheckRecycler.setupCheckSongGrid(levelCheckAdapter, LevelCheckAdapter.TYPE_NORMAL)

        // 恢复等级和滑动切换时使用同一处更新，保持标题与统计一致。
        fun showLevel(index: Int) {
            val level = levels[index]
            binding.levelText.text = getString(R.string.search_level_string, level)
            // 首尾等级禁用对应箭头，保留滑杆和按钮的位置。
            binding.btnLeft.isEnabled = index > 0
            binding.btnRight.isEnabled = index < levels.lastIndex
            levelCheckAdapter.updateData(level)
        }

        //设置slide监听器
        binding.levelSlider.apply {
            value = SpUtil.getLastQueryLevel().toInt().coerceIn(levels.indices).toFloat()
            showLevel(value.toInt())
            addOnChangeListener { _, value, _ ->
                showLevel(value.toInt())
                SpUtil.saveLastQueryLevel(value)
                // 切到新等级时回到顶部，便于查看新一组统计。
                binding.levelCheckRecycler.scrollToPosition(0)
            }

            setLabelFormatter { value ->
                getString(R.string.search_level_string, levels[value.toInt()])
            }
        }

        binding.btnLeft.setOnClickListener {
            if (binding.levelSlider.value > 0f) {
                binding.levelSlider.value -= 1f
            }
        }

        binding.btnRight.setOnClickListener {
            if (binding.levelSlider.value < levels.lastIndex) {
                binding.levelSlider.value += 1f
            }
        }
    }


    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            android.R.id.home -> finish()
        }
        return true
    }

}
package com.paperpig.maimaidata.ui.checklist

import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.widget.AdapterView
import android.widget.AdapterView.OnItemSelectedListener
import androidx.lifecycle.MediatorLiveData
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.ActivityVersionCheckBinding
import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.db.entity.RecordEntity
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.model.Version
import com.paperpig.maimaidata.model.Version.Plate
import com.paperpig.maimaidata.repository.RecordRepository
import com.paperpig.maimaidata.repository.SongWithChartRepository
import com.paperpig.maimaidata.ui.BaseActivity
import com.paperpig.maimaidata.utils.SpUtil

private const val STATE_DISPLAY_MODE = "version_song_display_mode"

class VersionCheckActivity : BaseActivity<ActivityVersionCheckBinding>() {
    private val versionCheckAdapter = VersionCheckAdapter()

    override fun inflateBinding() = ActivityVersionCheckBinding.inflate(layoutInflater)

    override fun topInsetTargetView(): View = binding.toolbarLayout.toolbar

    override fun bottomInsetTargetView(): View = binding.versionCheckRecycler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setSupportActionBar(binding.toolbarLayout.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
        }
        supportActionBar?.title = getString(R.string.version_query)

        initView()
        binding.displayModeBtn.setupCheckDisplay(
            savedInstanceState?.getString(STATE_DISPLAY_MODE), versionCheckAdapter::updateDisplay
        )
        getData()
    }

    /** 旋转屏幕或重建页面时恢复当前曲目标记。 */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_DISPLAY_MODE, versionCheckAdapter.displayMode.name)
    }

    private fun getData() {
        var songs: List<SongWithChartsEntity>? = null
        var records: List<RecordEntity>? = null
        //获取所有的歌曲
        val allSongs = SongWithChartRepository.getInstance(
            AppDataBase.getInstance().songWithChartDao(),
        ).getAllSongWithCharts()
        //获取MASTER难度记录
        val allRecords =
            RecordRepository.getInstance(AppDataBase.getInstance().recordDao())
                .getRecordsByDifficultyIndex(3)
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
            observe(this@VersionCheckActivity) { (songs, records) ->
                versionCheckAdapter.setData(songs, records)
            }
        }
    }


    private fun initView() {
        val versionList = getVersionList()
        val lastSelectedPosition = SpUtil.getLastQueryVersion().coerceIn(versionList.indices)

        // 先恢复版本和对应牌面，曲库与成绩异步加载后再填充统计。
        versionCheckAdapter.updateData(versionList[lastSelectedPosition])
        binding.versionCheckRecycler.setupCheckSongGrid(versionCheckAdapter, VersionCheckAdapter.TYPE_NORMAL)

        //设置spinner适配器
        binding.versionSpn.apply {
            adapter = VersionArrayAdapter(
                this@VersionCheckActivity,
                R.layout.item_spinner_version,
                versionList
            ).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            setSelection(lastSelectedPosition, true)
            onItemSelectedListener =
                object : OnItemSelectedListener {
                    override fun onItemSelected(
                        parent: AdapterView<*>?,
                        view: View?,
                        position: Int,
                        id: Long
                    ) {
                        SpUtil.saveLastQueryVersion(position)
                        versionCheckAdapter.updateData(versionList[position])
                        // 从上个版本的曲目列表回到新版本的牌面和统计。
                        binding.versionCheckRecycler.scrollToPosition(0)
                    }

                    override fun onNothingSelected(parent: AdapterView<*>?) {
                    }
                }
        }
    }

    private fun getVersionList(): MutableList<Version> {
        // 按国服曲库版本分组。两组牌面共用页面上该年度的 MASTER 统计。
        return mutableListOf(
            Version("maimai", R.drawable.maimai, listOf(Plate("真", "maimai_plus", hasSss = false))),
            Version("maimai PLUS", R.drawable.maimai_plus, listOf(Plate("真", "maimai_plus", hasSss = false))),
            Version("maimai GreeN", R.drawable.maimai_green, listOf(Plate("超", "maimai_green"))),
            Version("maimai GreeN PLUS", R.drawable.maimai_green_plus, listOf(Plate("檄", "maimai_green_plus"))),
            Version("maimai ORANGE", R.drawable.maimai_orange, listOf(Plate("橙", "maimai_orange"))),
            Version("maimai ORANGE PLUS", R.drawable.maimai_orange_plus, listOf(Plate("暁", "maimai_orange_plus"))),
            Version("maimai PiNK", R.drawable.maimai_pink, listOf(Plate("桃", "maimai_pink"))),
            Version("maimai PiNK PLUS", R.drawable.maimai_pink_plus, listOf(Plate("櫻", "maimai_pink_plus"))),
            Version("maimai MURASAKi", R.drawable.maimai_murasaki, listOf(Plate("紫", "maimai_murasaki"))),
            Version("maimai MURASAKi PLUS", R.drawable.maimai_murasaki_plus, listOf(Plate("菫", "maimai_murasaki_plus"))),
            Version("maimai MiLK", R.drawable.maimai_milk, listOf(Plate("白", "maimai_milk"))),
            Version("maimai MiLK PLUS", R.drawable.maimai_milk_plus, listOf(Plate("雪", "maimai_milk_plus"))),
            Version("maimai FiNALE", R.drawable.maimai_finale, listOf(Plate("輝", "maimai_finale"))),
            Version("舞萌DX", R.drawable.maimaidx_cn, listOf(Plate("熊", "maimaidx"), Plate("華", "maimaidx_plus"))),
            Version("舞萌DX 2021", R.drawable.maimaidx_2021, listOf(Plate("爽", "maimaidx_splash"), Plate("煌", "maimaidx_splash_plus"))),
            Version("舞萌DX 2022", R.drawable.maimaidx_2022, listOf(Plate("宙", "maimaidx_universe"), Plate("星", "maimaidx_universe_plus"))),
            Version("舞萌DX 2023", R.drawable.maimaidx_2023, listOf(Plate("祭", "maimaidx_festival"), Plate("祝", "maimaidx_festival_plus"))),
            Version("舞萌DX 2024", R.drawable.maimaidx_2024, listOf(Plate("双", "maimaidx_buddies"), Plate("宴", "maimaidx_buddies_plus"))),
            Version("舞萌DX 2025", R.drawable.maimaidx_2025, listOf(Plate("鏡", "maimaidx_prism"))),
            Version(
                "舞萌DX 2026", R.drawable.maimaidx_2026, listOf(Plate("彩", "maimaidx_prism_plus")),
                plateReleaseConfirmed = false
            ),
            Version("舞萌DX 2027", R.drawable.maimaidx_2027, emptyList()),
        )
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            android.R.id.home ->
                finish()
        }
        return true
    }

}
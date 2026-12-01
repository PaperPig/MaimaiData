package com.paperpig.maimaidata.ui.checklist

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.ItemCheckHeaderBinding
import com.paperpig.maimaidata.databinding.ItemCheckSongTileBinding
import com.paperpig.maimaidata.databinding.ItemLevelHeaderBinding
import com.paperpig.maimaidata.db.entity.RecordEntity
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.glide.GlideApp
import com.paperpig.maimaidata.model.DsSongData
import com.paperpig.maimaidata.network.MaimaiDataClient
import com.paperpig.maimaidata.ui.songdetail.SongDetailActivity
import com.paperpig.maimaidata.utils.Constants

class LevelCheckAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
    var displayMode = CheckDisplayMode.RANK
        private set

    //歌曲信息列表
    private var dataList: List<SongWithChartsEntity> = emptyList()

    //个人记录列表
    private var recordList: List<RecordEntity> = emptyList()

    //指定难度
    private var levelSelect: String? = null

    //显示的数据
    private var groupData: Map<Double, List<DsSongData>> = mapOf()

    /**
     * 转换为adapter数据源
     */
    private fun getFormatData(): Map<Double, List<DsSongData>> {
        return dataList.flatMap { datum ->
            datum.charts.indices
                .filter { i -> datum.charts[i].level == levelSelect }
                .map { i ->
                    DsSongData(
                        datum.songData.id,
                        datum.songData.title,
                        datum.songData.type,
                        datum.songData.imageUrl,
                        i,
                        datum.charts[i].ds
                    )
                }
        }.sortedByDescending { it.ds }.groupBy { it.ds }
    }

    companion object {
        const val TYPE_HEADER = 0
        const val TYPE_LEVEL = 1
        const val TYPE_NORMAL = 2
    }

    inner class HeaderViewHolder(val binding: ItemCheckHeaderBinding) :
        RecyclerView.ViewHolder(binding.root)

    inner class LevelViewHolder(binding: ItemLevelHeaderBinding) :
        RecyclerView.ViewHolder(binding.root) {
        val levelTitle = binding.levelTitle
    }

    inner class ItemViewHolder(binding: ItemCheckSongTileBinding) :
        RecyclerView.ViewHolder(binding.root) {
        val songJacket = binding.songTile.songJacket
        val songRecordMark = binding.songTile.songRecordMark
        val songType = binding.songTile.songType
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return when (viewType) {
            TYPE_HEADER -> HeaderViewHolder(
                ItemCheckHeaderBinding.inflate(
                    LayoutInflater.from(parent.context), parent, false
                ).apply {
                    progressTitle.setText(R.string.level_check_progress)
                    progressScope.isVisible = false
                }
            )

            TYPE_LEVEL -> LevelViewHolder(
                ItemLevelHeaderBinding.inflate(
                    LayoutInflater.from(parent.context), parent, false
                )
            )

            else -> ItemViewHolder(
                ItemCheckSongTileBinding.inflate(
                    LayoutInflater.from(parent.context), parent, false
                )
            )
        }
    }


    @SuppressLint("SetTextI18n")
    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (holder is HeaderViewHolder) {
            bindHeader(holder.binding)
        }
        if (holder is LevelViewHolder) {
            val data = getSongAt(position)
            holder.levelTitle.text = data.ds.toString()

        }
        if (holder is ItemViewHolder) {
            val data = getSongAt(position)
            holder.itemView.setOnClickListener {
                dataList.find { it.songData.id == data.songId }?.let {
                    SongDetailActivity.actionStart(holder.itemView.context, it)
                }
            }


            holder.songJacket.apply {
                setBackgroundColor(
                    ContextCompat.getColor(
                        holder.itemView.context, getBorderColor(data.levelIndex)
                    )
                )
                GlideApp.with(holder.itemView.context)
                    .load(MaimaiDataClient.IMAGE_BASE_URL + data.imageUrl).into(holder.songJacket)
            }
            if (data.type == Constants.CHART_TYPE_DX) {
                GlideApp.with(holder.itemView.context).load(R.drawable.ic_deluxe)
                    .into(holder.songType)
            } else {
                GlideApp.with(holder.itemView.context).clear(holder.songType)
            }

            bindRecordMark(holder, data)
        }
    }

    /** 切换模式时只重绑成绩标记，保留当前定数分组与曲绘。 */
    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int, payloads: MutableList<Any>) {
        if (payloads.isNotEmpty() && payloads.all { it == PAYLOAD_RECORD_MARK }) {
            if (holder is ItemViewHolder) {
                bindRecordMark(holder, getSongAt(position))
            }
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    /** 等级进度继续统计当前等级下的谱面。 */
    private fun bindHeader(binding: ItemCheckHeaderBinding) {
        val charts = groupData.values.flatten()
        val songIds = charts.map { it.songId }.toSet()
        val records = recordList.filter { it.level == levelSelect && it.songId in songIds }
        val total = charts.size

        binding.sssMetric.bindProgress(
            R.string.version_check_target_sss, records.count { it.achievements >= 100 }, total
        )
        binding.fcMetric.bindProgress(
            R.string.version_check_target_fc, records.count { it.fc.isNotEmpty() }, total
        )
        binding.apMetric.bindProgress(
            R.string.version_check_target_ap, records.count { it.isAp() }, total
        )
        binding.fdxMetric.bindProgress(
            R.string.version_check_target_fdx, records.count { it.fs == "fsd" || it.fs == "fsdp" }, total
        )
    }

    /** 同一曲目有多张谱面时按难度索引匹配成绩。 */
    private fun bindRecordMark(holder: ItemViewHolder, data: DsSongData) {
        val record = recordList.find { it.songId == data.songId && it.levelIndex == data.levelIndex }
        displayMode.bindRecordMark(holder.songJacket, holder.songRecordMark, record)
    }

    /** 切换标记时只通知曲目区域刷新。 */
    fun updateDisplay(mode: CheckDisplayMode) {
        if (displayMode == mode) return
        displayMode = mode
        notifyItemRangeChanged(1, itemCount - 1, PAYLOAD_RECORD_MARK)
    }

    fun setData(
        dataList: List<SongWithChartsEntity>,
        recordList: List<RecordEntity>
    ) {
        this.dataList = dataList
        this.recordList = recordList
        groupData = getFormatData()
        notifyDataSetChanged()
    }

    fun updateData(
        newLevelSelect: String
    ) {
        levelSelect = newLevelSelect
        groupData = getFormatData()
        notifyDataSetChanged()

    }


    override fun getItemCount(): Int {
        return groupData.size + groupData.values.sumOf { it.size } + 1
    }

    override fun getItemViewType(position: Int): Int {
        if (position == 0) return TYPE_HEADER
        var count = 0
        for (groupDatum in groupData) {
            val size = groupDatum.value.size + 1
            if (position - 1 < count + size) {
                return if (position - 1 == count) {
                    TYPE_LEVEL
                } else TYPE_NORMAL
            }
            count += size
        }
        throw IllegalArgumentException()
    }

    private fun getSongAt(position: Int): DsSongData {
        var count = 0

        for (groupDatum in groupData) {
            val size = groupDatum.value.size + 1
            if (position - 1 < count + size) {
                return if (position - 1 == count) {
                    groupDatum.value[0]
                } else groupDatum.value[position - count - 1 - 1]
            }
            count += size
        }
        throw IllegalArgumentException()
    }

    private fun getBorderColor(levelIndex: Int): Int {
        return when (levelIndex) {
            0 -> R.color.basic
            1 -> R.color.advanced
            2 -> R.color.expert
            3 -> R.color.master
            4 -> R.color.remaster_border
            else -> 0
        }
    }
}
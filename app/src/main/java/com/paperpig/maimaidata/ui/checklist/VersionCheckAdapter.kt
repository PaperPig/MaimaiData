package com.paperpig.maimaidata.ui.checklist

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.ItemCheckHeaderBinding
import com.paperpig.maimaidata.databinding.ItemCheckMetricBinding
import com.paperpig.maimaidata.databinding.ItemCheckSongTileBinding
import com.paperpig.maimaidata.databinding.ItemLevelHeaderBinding
import com.paperpig.maimaidata.db.entity.RecordEntity
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.glide.GlideApp
import com.paperpig.maimaidata.model.DifficultyType
import com.paperpig.maimaidata.model.Version
import com.paperpig.maimaidata.network.MaimaiDataClient
import com.paperpig.maimaidata.ui.songdetail.SongDetailActivity

class VersionCheckAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
    var displayMode = CheckDisplayMode.RANK
        private set

    //歌曲信息列表
    private var dataList: List<SongWithChartsEntity> = listOf()

    //个人记录列表
    private var recordList: List<RecordEntity> = listOf()

    //指定版本
    private var versionSelect: Version? = null

    private var groupData: Map<String, List<SongWithChartsEntity>> = mapOf()

    private fun getFormatData(): Map<String, List<SongWithChartsEntity>> {
        // 宴会场等无 MASTER 的曲目不计入版本进度。
        return dataList.filter {
            it.songData.from == versionSelect?.versionName &&
                it.charts.getOrNull(3)?.difficultyType == DifficultyType.MASTER
        }
            .sortedByDescending { it.charts[3].ds }.groupBy { it.charts[3].level }
    }


    companion object {
        const val TYPE_HEADER = 0
        const val TYPE_LEVEL = 1
        const val TYPE_NORMAL = 2
    }

    inner class HeaderViewHolder(val binding: ItemCheckHeaderBinding) :
        RecyclerView.ViewHolder(binding.root)

    inner class LevelHolder(binding: ItemLevelHeaderBinding) :
        RecyclerView.ViewHolder(binding.root) {
        val levelTitle = binding.levelTitle
    }

    inner class ViewHolder(binding: ItemCheckSongTileBinding) :
        RecyclerView.ViewHolder(binding.root) {
        val songJacket = binding.songTile.songJacket
        val songRecordMark = binding.songTile.songRecordMark
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return when (viewType) {
            TYPE_HEADER -> HeaderViewHolder(
                ItemCheckHeaderBinding.inflate(
                    LayoutInflater.from(parent.context), parent, false
                ).apply {
                    progressTitle.setText(R.string.version_check_plates)
                    progressScope.setText(R.string.version_check_master_scope)
                }
            )

            TYPE_LEVEL -> LevelHolder(
                ItemLevelHeaderBinding.inflate(
                    LayoutInflater.from(parent.context), parent, false
                )
            )

            else -> ViewHolder(
                ItemCheckSongTileBinding.inflate(
                    LayoutInflater.from(parent.context),
                    parent,
                    false
                )
            )
        }
    }


    @SuppressLint("SetTextI18n")
    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (holder is HeaderViewHolder) {
            bindHeader(holder.binding)
        }
        if (holder is LevelHolder) {
            val data = getSongAt(position)
            holder.levelTitle.text = "Level " + data.charts[3].level

        }
        if (holder is ViewHolder) {
            val data = getSongAt(position)
            holder.itemView.setOnClickListener {
                SongDetailActivity.actionStart(holder.itemView.context, data)
            }
            holder.songJacket.apply {
                setBackgroundColor(
                    ContextCompat.getColor(
                        holder.itemView.context, R.color.master
                    )
                )
                GlideApp.with(holder.itemView.context)
                    .load(MaimaiDataClient.IMAGE_BASE_URL + data.songData.imageUrl)
                    .into(this)
            }
            bindRecordMark(holder, data.songData.id)
        }
    }

    /** 切换模式时只更新可见标记，避免重绑曲绘和标题。 */
    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int, payloads: MutableList<Any>) {
        if (payloads.isNotEmpty() && payloads.all { it == PAYLOAD_RECORD_MARK }) {
            if (holder is ViewHolder) {
                bindRecordMark(holder, getSongAt(position).songData.id)
            }
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    /** 在复用的歌曲格子上显示当前模式的成绩标记。 */
    private fun bindRecordMark(holder: ViewHolder, songId: Int) {
        val record = recordList.find { it.songId == songId }
        displayMode.bindRecordMark(holder.songJacket, holder.songRecordMark, record)
    }

    /** 同一个版本的四项进度共用 MASTER 曲目范围。 */
    private fun bindHeader(binding: ItemCheckHeaderBinding) {
        val songIds = groupData.values.flatten().map { it.songData.id }.toSet()
        val records = recordList.filter { it.songId in songIds }
        val total = songIds.size

        // 附注只用于尚未核实国服获取状态的预览牌面。
        binding.plateAvailability.isVisible = versionSelect?.plateReleaseConfirmed == false

        bindMetric(
            binding.sssMetric, R.string.version_check_target_sss, "sss", "将",
            records.count { it.achievements >= 100 }, total
        )
        bindMetric(
            binding.fcMetric, R.string.version_check_target_fc, "fc", "極",
            records.count { it.fc.isNotEmpty() }, total
        )
        bindMetric(
            binding.apMetric, R.string.version_check_target_ap, "ap", "神",
            records.count { it.isAp() }, total
        )
        bindMetric(
            binding.fdxMetric, R.string.version_check_target_fdx, "fsd", "舞舞",
            records.count { it.fs == "fsd" || it.fs == "fsdp" }, total
        )
    }

    /** 在同一统计项下展示该目标对应的所有版本牌。 */
    private fun bindMetric(
        binding: ItemCheckMetricBinding,
        @StringRes target: Int,
        assetType: String,
        suffix: String,
        count: Int,
        total: Int
    ) {
        binding.bindProgress(target, count, total)

        // 真代的 SSS 卡片仍显示进度，无需为缺失的将牌加载素材。
        val isSss = target == R.string.version_check_target_sss
        val allPlates = versionSelect?.plates.orEmpty()
        val plates = allPlates
            .filter { !isSss || it.hasSss }
            .map { "${it.assetVersion}_$assetType" to (it.prefix + suffix) }
        bindPlate(binding.primaryPlate, plates.getOrNull(0))
        bindPlate(binding.secondaryPlate, plates.getOrNull(1))
        binding.noPlate.isVisible = allPlates.isNotEmpty() && plates.isEmpty() && isSss
    }

    /** 使用随包牌面，并在版本切换时清除已隐藏的图片。 */
    private fun bindPlate(view: ImageView, plate: Pair<String, String>?) {
        val glide = GlideApp.with(view)
        view.isVisible = plate != null
        view.contentDescription = plate?.second
        if (plate == null) {
            glide.clear(view)
        } else {
            glide.load("file:///android_asset/version_plates/mmd_version_plate_${plate.first}.webp")
                .into(view)
        }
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

    /** 保留列表位置，仅通知曲目区域刷新标记。 */
    fun updateDisplay(mode: CheckDisplayMode) {
        if (displayMode == mode) return
        displayMode = mode
        notifyItemRangeChanged(1, itemCount - 1, PAYLOAD_RECORD_MARK)
    }

    fun setData(
        newSongData: List<SongWithChartsEntity>,
        newRecordList: List<RecordEntity>,
    ) {
        dataList = newSongData
        recordList = newRecordList
        groupData = getFormatData()
        notifyDataSetChanged()
    }

    fun updateData(
        version: Version
    ) {
        versionSelect = version
        groupData = getFormatData()
        notifyDataSetChanged()

    }


    private fun getSongAt(position: Int): SongWithChartsEntity {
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

}
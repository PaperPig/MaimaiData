package com.paperpig.maimaidata.ui.checklist

import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.view.View
import android.widget.Button
import android.widget.ImageView
import androidx.annotation.StringRes
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.ItemCheckMetricBinding
import com.paperpig.maimaidata.db.entity.RecordEntity
import com.paperpig.maimaidata.glide.GlideApp
import com.paperpig.maimaidata.utils.toDp
import kotlin.math.roundToInt

/** 两个进度页按相同顺序切换曲绘上的成绩标记。 */
enum class CheckDisplayMode(@StringRes val label: Int) {
    RANK(R.string.version_song_mark_rank),
    COMBO(R.string.version_song_mark_combo),
    SYNC(R.string.version_song_mark_sync)
}

internal const val PAYLOAD_RECORD_MARK = "record_mark"

/** 恢复当前标记模式，单击时同步更新按钮和曲绘。 */
internal fun Button.setupCheckDisplay(savedMode: String?, updateDisplay: (CheckDisplayMode) -> Unit) {
    val modes = CheckDisplayMode.entries
    var mode = modes.firstOrNull { it.name == savedMode } ?: CheckDisplayMode.RANK

    // 初次进入和后续切换使用同一处更新，避免按钮状态落后于曲绘。
    fun showMode() {
        updateDisplay(mode)
        text = context.getString(R.string.version_song_mark_current, context.getString(mode.label))
    }

    showMode()
    setOnClickListener {
        mode = modes[(mode.ordinal + 1) % modes.size]
        showMode()
    }
}

/** 用相同的计数格式和进度条绘制四项完成情况。 */
internal fun ItemCheckMetricBinding.bindProgress(@StringRes targetLabel: Int, completed: Int, total: Int) {
    target.setText(targetLabel)
    count.text = root.context.getString(R.string.name_plate_achieved, completed, total)
    progress.max = total.coerceAtLeast(1)
    progress.progress = completed
}

/** 在复用的曲绘格子上加载当前模式的成绩标记。 */
internal fun CheckDisplayMode.bindRecordMark(jacket: ImageView, mark: ImageView, record: RecordEntity?) {
    val glide = GlideApp.with(mark.context)
    if (record == null) {
        // 无成绩的曲目复用格子时，取消旧标记的图片请求。
        jacket.colorFilter = null
        glide.clear(mark)
        return
    }

    jacket.colorFilter = PorterDuffColorFilter(
        Color.argb(128, 128, 128, 128), PorterDuff.Mode.SRC_ATOP
    )
    val icon = when (this) {
        CheckDisplayMode.RANK -> record.getRankIcon()
        CheckDisplayMode.COMBO -> record.getFcIcon()
        CheckDisplayMode.SYNC -> record.getFsIcon()
    }
    val width = if (this == CheckDisplayMode.RANK) 50 else 30
    val height = if (this == CheckDisplayMode.RANK) 22 else 30
    glide.load(icon)
        .override(width.toDp().toInt(), height.toDp().toInt())
        .into(mark)
}

/** 按可用宽度布置方形曲绘，让完整行与进度卡共用左右边缘。 */
internal fun RecyclerView.setupCheckSongGrid(checkAdapter: RecyclerView.Adapter<*>, songViewType: Int) {
    val gap = 2.toDp().roundToInt()
    val tileSize = 60.toDp().roundToInt()
    val grid = GridLayoutManager(context, 1).apply {
        spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int {
                // 进度卡与分组标题独占一行，使每组曲目从首列开始。
                return if (checkAdapter.getItemViewType(position) == songViewType) 1 else spanCount
            }
        }
    }

    layoutManager = grid
    adapter = checkAdapter
    addItemDecoration(object : RecyclerView.ItemDecoration() {
        override fun getItemOffsets(
            outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State
        ) {
            val params = view.layoutParams as GridLayoutManager.LayoutParams
            if (params.spanSize != 1 || grid.spanCount == 1) return

            // 间隙只分配在列之间，首列和末列沿用列表的外边距。
            val column = if (parent.layoutDirection == View.LAYOUT_DIRECTION_RTL) {
                grid.spanCount - 1 - params.spanIndex
            } else {
                params.spanIndex
            }
            outRect.left = gap * column / grid.spanCount
            outRect.right = gap - gap * (column + 1) / grid.spanCount
        }
    })

    // 横屏、分屏或系统边距变化后，按实际内容宽度重新选列数。
    addOnLayoutChangeListener { view, left, _, right, _, _, _, _, _ ->
        val width = right - left - view.paddingLeft - view.paddingRight
        val columns = ((width + gap) / (tileSize + gap)).coerceAtLeast(1)
        if (grid.spanCount != columns) {
            grid.spanCount = columns
            invalidateItemDecorations()
        }
    }
}

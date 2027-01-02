package com.paperpig.maimaidata.quickupload

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.crawler.LxnsHtmlUploader
import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.network.lxns.LxnsClient
import com.paperpig.maimaidata.ui.MainActivity
import com.paperpig.maimaidata.utils.Constants
import com.paperpig.maimaidata.utils.SpUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class ScoreWidgetProvider : AppWidgetProvider() {

    private data class RowIds(
        val rowId: Int,
        val coverId: Int,
        val typeId: Int,
        val titleId: Int,
        val diffDsId: Int,
        val scoreId: Int,
        val dxStarId: Int,
        val fcIconId: Int
    )

    companion object {
        private const val TAG = "ScoreWidgetProvider"
        private const val MAX_WIDGET_ROWS = 3
        private const val COVER_DP = 32f
        private const val COVER_CORNER_RATIO = 16f / 96f
        private const val WAHLAP_FRESH_WINDOW_MS = 30_000L
        private const val BROADCAST_WORK_TIMEOUT_MS = 7_000L

        private val isRefreshing = AtomicBoolean(false)

        private val ROW_IDS = listOf(
            RowIds(
                rowId = R.id.widget_row_1,
                coverId = R.id.widget_cover_1,
                typeId = R.id.widget_type_1,
                titleId = R.id.widget_title_1,
                diffDsId = R.id.widget_diff_ds_1,
                scoreId = R.id.widget_score_1,
                dxStarId = R.id.widget_dx_star_1,
                fcIconId = R.id.widget_fc_icon_1
            ),
            RowIds(
                rowId = R.id.widget_row_2,
                coverId = R.id.widget_cover_2,
                typeId = R.id.widget_type_2,
                titleId = R.id.widget_title_2,
                diffDsId = R.id.widget_diff_ds_2,
                scoreId = R.id.widget_score_2,
                dxStarId = R.id.widget_dx_star_2,
                fcIconId = R.id.widget_fc_icon_2
            ),
            RowIds(
                rowId = R.id.widget_row_3,
                coverId = R.id.widget_cover_3,
                typeId = R.id.widget_type_3,
                titleId = R.id.widget_title_3,
                diffDsId = R.id.widget_diff_ds_3,
                scoreId = R.id.widget_score_3,
                dxStarId = R.id.widget_dx_star_3,
                fcIconId = R.id.widget_fc_icon_3
            )
        )

        private val coverHttpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .build()
        }

        // 小组件刷新专用短超时客户端，避免 BroadcastReceiver goAsync() 超时触发 ANR
        private val widgetLxnsClient: LxnsClient by lazy {
            val shortTimeoutHttp = OkHttpClient.Builder()
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .writeTimeout(5, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .build()
            LxnsClient(
                okHttpClient = shortTimeoutHttp,
                sleeper = {}
            )
        }

        @JvmStatic
        fun hasActiveWidgets(context: Context): Boolean {
            return runCatching {
                val appContext = context.applicationContext
                val manager = AppWidgetManager.getInstance(appContext)
                manager.getAppWidgetIds(
                    ComponentName(appContext, ScoreWidgetProvider::class.java)
                ).isNotEmpty()
            }.getOrDefault(false)
        }

        @JvmStatic
        fun refreshAll(context: Context) {
            runCatching {
                val appContext = context.applicationContext
                val manager = AppWidgetManager.getInstance(appContext)
                val ids = manager.getAppWidgetIds(
                    ComponentName(appContext, ScoreWidgetProvider::class.java)
                )
                if (ids.isEmpty()) return
                val intent = Intent(appContext, ScoreWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                appContext.sendBroadcast(intent)
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val coverSizePx = resolveCoverSizePx(context)
                // 1. 立即渲染本地缓存，确保零延迟响应
                val cached = RecentScoreStore.getRecentScores(context).take(MAX_WIDGET_ROWS)
                val cachedCovers = cached.map { loadRoundedCover(context, it, coverSizePx, allowNetwork = false) }
                val quickViews = buildRemoteViews(context, cached, cachedCovers)
                appWidgetIds.forEach { widgetId ->
                    appWidgetManager.updateAppWidget(widgetId, quickViews)
                }

                // 2. 单飞保护 + 硬超时（7 秒），防止并发刷新或慢网触发广播超时 ANR
                if (!isRefreshing.compareAndSet(false, true)) {
                    return@launch
                }
                try {
                    val refreshedResult = withTimeoutOrNull(BROADCAST_WORK_TIMEOUT_MS) {
                        val scores = loadRecentScores(context)
                        val covers = coroutineScope {
                            scores.map { item ->
                                async { loadRoundedCover(context, item, coverSizePx, allowNetwork = true) }
                            }.awaitAll()
                        }
                        scores to covers
                    }
                    if (refreshedResult != null) {
                        val views = buildRemoteViews(context, refreshedResult.first, refreshedResult.second)
                        appWidgetIds.forEach { widgetId ->
                            appWidgetManager.updateAppWidget(widgetId, views)
                        }
                    }
                } finally {
                    isRefreshing.set(false)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun resolveCoverSizePx(context: Context): Int {
        val density = context.resources.displayMetrics.density
        return (COVER_DP * density).toInt().coerceIn(64, 144)
    }

    private fun loadRecentScores(context: Context): List<RecentScoreItem> {
        val existing = RecentScoreStore.getRecentScores(context)
        val updatedAt = RecentScoreStore.getUpdatedAt(context)
        val justUpdated = (System.currentTimeMillis() - updatedAt) in 0L..WAHLAP_FRESH_WINDOW_MS
        val justCapturedFresh = justUpdated && existing.isNotEmpty()

        // 若已绑定落雪查分器且并非刚刚完成一次抓取/查分同步，则短超时拉取落雪最新单局记录
        val lxnsToken = runCatching { SpUtil.getLxnsUserToken() }.getOrDefault("")
        if (lxnsToken.isNotBlank() && !justCapturedFresh) {
            val refreshed = runCatching {
                val localSongs = runCatching {
                    AppDataBase.getInstance().songWithChartDao().getAllSongsWithChartsSync()
                }.getOrDefault(emptyList())
                LxnsRecentScoreHelper.fetchAndSaveRecentScores(
                    context = context,
                    userToken = lxnsToken,
                    localSongs = localSongs,
                    lxnsClient = widgetLxnsClient
                )
            }.onFailure {
                Log.w(TAG, "Failed to refresh recent scores from LXNS API", it)
            }.getOrNull()

            if (!refreshed.isNullOrEmpty()) {
                return refreshed.take(MAX_WIDGET_ROWS)
            }
        }

        return existing.take(MAX_WIDGET_ROWS)
    }

    private fun buildRemoteViews(
        context: Context,
        scores: List<RecentScoreItem>,
        covers: List<Bitmap?>
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_score_quick_upload)

        // 右侧一键传分按钮
        val proxyRunning = QuickUploadBridge.isProxyRunning(context)
        views.setInt(
            R.id.widget_upload_btn,
            "setBackgroundResource",
            if (proxyRunning) R.drawable.bg_widget_upload_btn_active else R.drawable.bg_widget_upload_btn
        )
        views.setTextViewText(
            R.id.widget_upload_status,
            context.getString(
                if (proxyRunning) R.string.widget_upload_status_running
                else R.string.widget_upload_status_idle
            )
        )

        val uploadIntent = Intent(context, QuickUploadActivity::class.java).apply {
            action = QuickUploadActivity.ACTION_START_UPLOAD
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val uploadPendingIntent = PendingIntent.getActivity(
            context,
            1001,
            uploadIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_upload_btn, uploadPendingIntent)

        // 左侧点击进入 App
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            1002,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_scores_container, openAppPendingIntent)

        if (scores.isEmpty()) {
            views.setViewVisibility(R.id.widget_empty_hint, View.VISIBLE)
            ROW_IDS.forEach { views.setViewVisibility(it.rowId, View.GONE) }
            return views
        }

        views.setViewVisibility(R.id.widget_empty_hint, View.GONE)
        ROW_IDS.forEachIndexed { index, row ->
            val item = scores.getOrNull(index)
            if (item == null) {
                views.setViewVisibility(row.rowId, View.GONE)
            } else {
                views.setViewVisibility(row.rowId, View.VISIBLE)
                views.setTextViewText(row.titleId, item.title)

                // 官方标准谱 / DX 谱标志（宴会场隐藏）
                if (item.levelIndex == LxnsHtmlUploader.UTAGE_DIFFICULTY) {
                    views.setViewVisibility(row.typeId, View.GONE)
                } else {
                    views.setViewVisibility(row.typeId, View.VISIBLE)
                    views.setImageViewResource(row.typeId, chartTypeIconRes(item.chartType))
                }

                val diffLabel = formatDiffAndDs(item)
                views.setTextViewText(row.diffDsId, diffLabel)
                views.setInt(row.diffDsId, "setBackgroundResource", diffBackgroundRes(item.levelIndex))
                views.setTextColor(row.diffDsId, diffTextColor(context, item.levelIndex))

                views.setTextViewText(
                    row.scoreId,
                    String.format(Locale.US, "%.4f%%", item.achievements)
                )

                // 官方 DX 分星标（1~5★，0★ 时保持占位隐藏以维持右侧圆标对齐）
                val dxStarRes = dxStarIconRes(item.dxStar)
                if (dxStarRes != 0) {
                    views.setViewVisibility(row.dxStarId, View.VISIBLE)
                    views.setImageViewResource(row.dxStarId, dxStarRes)
                } else {
                    views.setViewVisibility(row.dxStarId, View.INVISIBLE)
                }

                // 官方 FC / FC+ / AP / AP+ 单圆标（未达成时展示半透明官方空圆环占位）
                val fcRes = fcIconRes(item.fc)
                views.setImageViewResource(row.fcIconId, fcRes)
                views.setInt(
                    row.fcIconId,
                    "setImageAlpha",
                    if (fcRes == R.drawable.mmd_player_rtsong_stub) 110 else 255
                )

                val coverBitmap = covers.getOrNull(index)
                if (coverBitmap != null) {
                    views.setImageViewBitmap(row.coverId, coverBitmap)
                } else {
                    views.setImageViewResource(row.coverId, R.mipmap.ic_launcher)
                }
            }
        }

        return views
    }

    private fun formatDiffAndDs(item: RecentScoreItem): String {
        val diffName = when (item.levelIndex) {
            0 -> "BAS"
            1 -> "ADV"
            2 -> "EXP"
            3 -> "MAS"
            4 -> "Re:M"
            LxnsHtmlUploader.UTAGE_DIFFICULTY -> "宴"
            else -> "MAS"
        }
        val dsPart = when {
            item.ds > 0.0 -> String.format(Locale.US, "%.1f", item.ds)
            item.level.isNotBlank() -> item.level
            else -> ""
        }
        return if (dsPart.isNotEmpty()) "$diffName $dsPart" else diffName
    }

    private fun diffBackgroundRes(levelIndex: Int): Int = when (levelIndex) {
        0 -> R.drawable.bg_widget_diff_bsc
        1 -> R.drawable.bg_widget_diff_adv
        2 -> R.drawable.bg_widget_diff_exp
        3 -> R.drawable.bg_widget_diff_mst
        4 -> R.drawable.bg_widget_diff_rem
        LxnsHtmlUploader.UTAGE_DIFFICULTY -> R.drawable.bg_widget_diff_utage
        else -> R.drawable.bg_widget_diff_mst
    }

    private fun diffTextColor(context: Context, levelIndex: Int): Int =
        if (levelIndex == 4) ContextCompat.getColor(context, R.color.widget_diff_rem_text) else Color.WHITE

    private fun chartTypeIconRes(chartType: String): Int =
        if (chartType.equals(Constants.CHART_TYPE_SD, ignoreCase = true) ||
            chartType.equals("standard", ignoreCase = true)
        ) {
            R.drawable.mmd_player_rtsong_icon_standard
        } else {
            R.drawable.mmd_player_rtsong_icon_dx
        }

    private fun dxStarIconRes(dxStar: Int): Int = when (dxStar) {
        1 -> R.drawable.music_icon_dxstar_detail_1
        2 -> R.drawable.music_icon_dxstar_detail_2
        3 -> R.drawable.music_icon_dxstar_detail_3
        4 -> R.drawable.music_icon_dxstar_detail_4
        5 -> R.drawable.music_icon_dxstar_detail_5
        else -> 0
    }

    private fun fcIconRes(fc: String): Int = when (fc.lowercase(Locale.ROOT)) {
        "app" -> R.drawable.mmd_player_rtsong_app
        "ap" -> R.drawable.mmd_player_rtsong_ap
        "fcp" -> R.drawable.mmd_player_rtsong_fcp
        "fc" -> R.drawable.mmd_player_rtsong_fc
        else -> R.drawable.mmd_player_rtsong_stub
    }

    private fun loadRoundedCover(
        context: Context,
        item: RecentScoreItem,
        sizePx: Int,
        allowNetwork: Boolean
    ): Bitmap? {
        val file = resolveCoverFile(context, item, allowNetwork) ?: return null
        val decoded = decodeSampledBitmap(file, sizePx) ?: return null
        return try {
            createRoundedBitmap(decoded, sizePx, sizePx * COVER_CORNER_RATIO)
        } finally {
            decoded.recycle()
        }
    }

    private fun resolveCoverFile(
        context: Context,
        item: RecentScoreItem,
        allowNetwork: Boolean
    ): File? {
        if (item.localCoverPath.isNotBlank()) {
            val localFile = File(item.localCoverPath)
            if (localFile.exists() && localFile.length() > 0L) {
                return localFile
            }
        }
        val key = if (item.songId > 0) "song_${item.songId}" else "title_${item.title.hashCode().toUInt()}"
        val cacheFile = File(RecentScoreStore.getCoverDir(context), "$key.png")
        if (cacheFile.exists() && cacheFile.length() > 0L) {
            return cacheFile
        }
        if (!allowNetwork) return null

        val candidateUrls = buildList {
            if (item.imageUrl.isNotBlank()) add(item.imageUrl)
            if (item.songId > 0 && item.songId < Constants.UTAGE_ID_THRESHOLD &&
                item.levelIndex != LxnsHtmlUploader.UTAGE_DIFFICULTY
            ) {
                add("${LxnsClient.COVER_URL}${item.songId % 10000}.png")
            }
        }.distinct()

        for (url in candidateUrls) {
            val ok = runCatching {
                val request = Request.Builder().url(url).get().build()
                coverHttpClient.newCall(request).execute().use { response ->
                    val contentType = response.header("Content-Type").orEmpty()
                    val bytes = response.body?.bytes()
                    if (!response.isSuccessful || bytes == null || bytes.isEmpty() ||
                        contentType.startsWith("text/html", ignoreCase = true)
                    ) {
                        return@use false
                    }
                    RecentScoreStore.writeCoverBytesAtomically(cacheFile, bytes)
                }
            }.getOrDefault(false)
            if (ok) return cacheFile
        }
        return null
    }

    private fun decodeSampledBitmap(file: File, targetSizePx: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > targetSizePx * 2 &&
                bounds.outHeight / sampleSize > targetSizePx * 2
            ) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
    }

    private fun createRoundedBitmap(source: Bitmap, sizePx: Int, radiusPx: Float): Bitmap {
        val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val rect = Rect(0, 0, sizePx, sizePx)
        val rectF = RectF(rect)
        canvas.drawRoundRect(rectF, radiusPx, radiusPx, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(source, null, rect, paint)
        return output
    }
}

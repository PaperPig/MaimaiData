package com.paperpig.maimaidata.ui.compose

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Drawable
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.core.content.ContextCompat
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.target.Target
import com.bumptech.glide.request.transition.Transition
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.glide.GlideApp
import com.paperpig.maimaidata.shared.ui.MaimaiImageRenderer
import com.paperpig.maimaidata.shared.ui.MaimaiImageSource
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

object AndroidMaimaiImageRenderer : MaimaiImageRenderer {
    private val staticBitmapPainters = ConcurrentHashMap<Int, Painter>()

    @Composable
    override fun rememberPainter(source: MaimaiImageSource): Painter? = when (source) {
        is MaimaiImageSource.RemoteUrl -> rememberGlidePainter(source.url, source.targetSizeDp)
        is MaimaiImageSource.VersionPlate -> rememberGlidePainter(
            "file:///android_asset/version_plates/mmd_version_plate_${source.assetKey}.webp"
        )

        is MaimaiImageSource.VersionLogo -> resolveVersionLogo(source.logoKey)
            .takeIf { it != 0 }
            ?.let { painterResource(it) }

        is MaimaiImageSource.RecordRank -> painterResource(resolveRankIcon(source.rate))
        is MaimaiImageSource.RecordFc -> painterResource(resolveFcIcon(source.fc))
        is MaimaiImageSource.RecordFs -> painterResource(resolveFsIcon(source.fs))
        is MaimaiImageSource.DxStarBadge -> resolveDxStarIcon(source.stars)
            .takeIf { it != 0 }
            ?.let { painterResource(it) }

        MaimaiImageSource.DeluxeBadge -> rememberCachedBitmapPainter(R.drawable.ic_deluxe)
        MaimaiImageSource.StandardBadge -> rememberCachedBitmapPainter(R.drawable.ic_standard)
        MaimaiImageSource.UtagePartyMark -> rememberCachedBitmapPainter(R.drawable.mmd_song_utage_party)
        MaimaiImageSource.JacketPlaceholder -> rememberCachedBitmapPainter(R.drawable.mmd_song_jacket_placeholder)
        MaimaiImageSource.TipsIcon -> painterResource(R.drawable.ic_tips)
        MaimaiImageSource.CoverSaveIcon -> painterResource(R.drawable.mmd_cover_save)
        MaimaiImageSource.CoverShareIcon -> painterResource(R.drawable.mmd_cover_share)
        is MaimaiImageSource.ProberDifficultyBanner -> rememberNinePatchDrawablePainter(
            resolveProberDifficultyBanner(source.levelIndex)
        )

        MaimaiImageSource.ProberLevelBox -> rememberCachedBitmapPainter(R.drawable.mmd_player_rtsong_level_bg)
        MaimaiImageSource.ProberRatingIcon -> rememberCachedBitmapPainter(R.drawable.mmd_player_rtsong_rating_icon)
        MaimaiImageSource.ProberDxTypeIcon -> rememberCachedBitmapPainter(R.drawable.mmd_player_rtsong_icon_dx)
        MaimaiImageSource.ProberStandardTypeIcon -> rememberCachedBitmapPainter(R.drawable.mmd_player_rtsong_icon_standard)
        MaimaiImageSource.ProberTabIndicator -> rememberCachedBitmapPainter(R.drawable.icon_on)
        MaimaiImageSource.ProberDividerLeft -> rememberCachedBitmapPainter(R.drawable.mmd_circle_divider_left)
        MaimaiImageSource.ProberDividerRight -> rememberCachedBitmapPainter(R.drawable.mmd_circle_divider_right)
    }

    @Composable
    private fun rememberNinePatchDrawablePainter(@DrawableRes resId: Int): Painter? {
        val appContext = LocalContext.current.applicationContext
        return remember(appContext, resId) {
            ContextCompat.getDrawable(appContext, resId)?.mutate()?.let { drawable ->
                AndroidDrawablePainter(drawable)
            }
        }
    }

    private class AndroidDrawablePainter(
        private val drawable: Drawable
    ) : Painter() {
        override val intrinsicSize: Size
            get() = if (drawable.intrinsicWidth >= 0 && drawable.intrinsicHeight >= 0) {
                Size(drawable.intrinsicWidth.toFloat(), drawable.intrinsicHeight.toFloat())
            } else {
                Size.Unspecified
            }

        override fun DrawScope.onDraw() {
            drawIntoCanvas { canvas ->
                drawable.setBounds(
                    0,
                    0,
                    size.width.roundToInt().coerceAtLeast(0),
                    size.height.roundToInt().coerceAtLeast(0)
                )
                drawable.draw(canvas.nativeCanvas)
            }
        }
    }

    @DrawableRes
    private fun resolveProberDifficultyBanner(levelIndex: Int): Int = when (levelIndex) {
        0 -> R.drawable.mmd_player_rtsong_diff_bsc
        1 -> R.drawable.mmd_player_rtsong_diff_adv
        2 -> R.drawable.mmd_player_rtsong_diff_exp
        3 -> R.drawable.mmd_player_rtsong_diff_mst
        else -> R.drawable.mmd_player_rtsong_diff_rem
    }

    @Composable
    private fun rememberCachedBitmapPainter(@DrawableRes resId: Int): Painter? {
        val appContext = LocalContext.current.applicationContext
        return remember(appContext, resId) {
            staticBitmapPainters.getOrPut(resId) {
                val bitmap = BitmapFactory.decodeResource(appContext.resources, resId)
                    ?: return@remember null
                BitmapPainter(bitmap.asImageBitmap())
            }
        }
    }

    private class GlidePainterHolder(
        private val appContext: Context,
        private val model: String,
        private val sizePx: Int
    ) : RememberObserver {
        var painter by mutableStateOf<Painter?>(null)
            private set
        private var target: CustomTarget<Bitmap>? = null
        private var started = false

        fun startIfNeeded() {
            if (started) return
            started = true
            val newTarget = object : CustomTarget<Bitmap>(sizePx, sizePx) {
                override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                    painter = BitmapPainter(resource.asImageBitmap())
                }

                override fun onLoadCleared(placeholder: Drawable?) {
                    painter = null
                }
            }
            target = newTarget
            // 在 remember 创建时即发起请求，使 Glide 内存缓存命中时能在首帧直接绘制无空白闪烁。
            GlideApp.with(appContext).asBitmap().load(model).disallowHardwareConfig().into(newTarget)
        }

        override fun onRemembered() {
            startIfNeeded()
        }

        override fun onForgotten() {
            clear()
        }

        override fun onAbandoned() {
            clear()
        }

        private fun clear() {
            started = false
            painter = null
            target?.let {
                GlideApp.with(appContext).clear(it)
                target = null
            }
        }
    }

    @Composable
    private fun rememberGlidePainter(model: String, targetSizeDp: Int? = null): Painter? {
        val appContext = LocalContext.current.applicationContext
        // 列表缩略图按显示尺寸解码，避免为每个条目加载原始大图。
        val sizePx = targetSizeDp?.let { (it * LocalDensity.current.density).roundToInt() }
            ?: Target.SIZE_ORIGINAL
        val holder = remember(appContext, model, sizePx) {
            GlidePainterHolder(appContext, model, sizePx).also { it.startIfNeeded() }
        }
        return holder.painter
    }

    @DrawableRes
    private fun resolveVersionLogo(logoKey: String): Int = when (logoKey) {
        "maimai" -> R.drawable.maimai
        "maimai_plus" -> R.drawable.maimai_plus
        "maimai_green" -> R.drawable.maimai_green
        "maimai_green_plus" -> R.drawable.maimai_green_plus
        "maimai_orange" -> R.drawable.maimai_orange
        "maimai_orange_plus" -> R.drawable.maimai_orange_plus
        "maimai_pink" -> R.drawable.maimai_pink
        "maimai_pink_plus" -> R.drawable.maimai_pink_plus
        "maimai_murasaki" -> R.drawable.maimai_murasaki
        "maimai_murasaki_plus" -> R.drawable.maimai_murasaki_plus
        "maimai_milk" -> R.drawable.maimai_milk
        "maimai_milk_plus" -> R.drawable.maimai_milk_plus
        "maimai_finale" -> R.drawable.maimai_finale
        "maimaidx" -> R.drawable.maimaidx
        "maimaidx_plus" -> R.drawable.maimaidx_plus
        "maimaidx_splash" -> R.drawable.maimaidx_splash
        "maimaidx_splash_plus" -> R.drawable.maimaidx_splash_plus
        "maimaidx_universe" -> R.drawable.maimaidx_universe
        "maimaidx_universe_plus" -> R.drawable.maimaidx_universe_plus
        "maimaidx_festival" -> R.drawable.maimaidx_festival
        "maimaidx_festival_plus" -> R.drawable.maimaidx_festival_plus
        "maimaidx_buddies" -> R.drawable.maimaidx_buddies
        "maimaidx_buddies_plus" -> R.drawable.maimaidx_buddies_plus
        "maimaidx_prism" -> R.drawable.maimaidx_prism
        "maimaidx_prism_plus" -> R.drawable.maimaidx_prism_plus
        "maimaidx_circle" -> R.drawable.maimaidx_circle
        "maimaidx_circle_plus" -> R.drawable.maimaidx_circle_plus
        "maimaidx_magical" -> R.drawable.maimaidx_magical
        "maimaidx_cn" -> R.drawable.maimaidx_cn
        "maimaidx_2021" -> R.drawable.maimaidx_2021
        "maimaidx_2022" -> R.drawable.maimaidx_2022
        "maimaidx_2023" -> R.drawable.maimaidx_2023
        "maimaidx_2024" -> R.drawable.maimaidx_2024
        "maimaidx_2025" -> R.drawable.maimaidx_2025
        "maimaidx_2026" -> R.drawable.maimaidx_2026
        "maimaidx_2027" -> R.drawable.maimaidx_2027
        else -> 0
    }

    @DrawableRes
    private fun resolveRankIcon(rate: String): Int = when (rate) {
        "d" -> R.drawable.mmd_player_rtsong_d
        "c" -> R.drawable.mmd_player_rtsong_c
        "b" -> R.drawable.mmd_player_rtsong_b
        "bb" -> R.drawable.mmd_player_rtsong_bb
        "bbb" -> R.drawable.mmd_player_rtsong_bbb
        "a" -> R.drawable.mmd_player_rtsong_a
        "aa" -> R.drawable.mmd_player_rtsong_aa
        "aaa" -> R.drawable.mmd_player_rtsong_aaa
        "s" -> R.drawable.mmd_player_rtsong_s
        "sp" -> R.drawable.mmd_player_rtsong_sp
        "ss" -> R.drawable.mmd_player_rtsong_ss
        "ssp" -> R.drawable.mmd_player_rtsong_ssp
        "sss" -> R.drawable.mmd_player_rtsong_sss
        "sssp" -> R.drawable.mmd_player_rtsong_sssp
        else -> R.drawable.mmd_player_rtsong_d
    }

    @DrawableRes
    private fun resolveFcIcon(fc: String): Int = when (fc) {
        "fc" -> R.drawable.mmd_player_rtsong_fc
        "fcp" -> R.drawable.mmd_player_rtsong_fcp
        "ap" -> R.drawable.mmd_player_rtsong_ap
        "app" -> R.drawable.mmd_player_rtsong_app
        else -> R.drawable.mmd_player_rtsong_stub
    }

    @DrawableRes
    private fun resolveFsIcon(fs: String): Int = when (fs) {
        "fs" -> R.drawable.mmd_player_rtsong_fs
        "fsp" -> R.drawable.mmd_player_rtsong_fsp
        "fsd" -> R.drawable.mmd_player_rtsong_fsd
        "fsdp" -> R.drawable.mmd_player_rtsong_fsdp
        else -> R.drawable.mmd_player_rtsong_stub
    }

    @DrawableRes
    private fun resolveDxStarIcon(stars: Int): Int = when (stars) {
        1 -> R.drawable.music_icon_dxstar_detail_1
        2 -> R.drawable.music_icon_dxstar_detail_2
        3 -> R.drawable.music_icon_dxstar_detail_3
        4 -> R.drawable.music_icon_dxstar_detail_4
        5 -> R.drawable.music_icon_dxstar_detail_5
        else -> 0
    }
}

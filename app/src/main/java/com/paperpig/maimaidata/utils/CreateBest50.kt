package com.paperpig.maimaidata.utils

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.bumptech.glide.request.FutureTarget
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.db.entity.RecordEntity
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.glide.GlideApp
import com.paperpig.maimaidata.network.MaimaiDataClient
import com.paperpig.maimaidata.shared.prober.ProberRules
import com.paperpig.maimaidata.widgets.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import java.util.Locale
import java.util.concurrent.ExecutionException
import kotlin.math.roundToInt

object CreateBest50 {
    private const val ITEM_WIDTH = 200
    private const val ITEM_HEIGHT = 250
    private const val ITEM_PADDING = 10
    private const val VERSION_PADDING = 50
    private const val HEADER_HEIGHT = 250
    private const val CONTAINER_WIDTH = ITEM_WIDTH * 10 + ITEM_PADDING * 10 + VERSION_PADDING
    private const val CONTAINER_HEIGHT = (ITEM_HEIGHT + ITEM_PADDING) * 5 + HEADER_HEIGHT
    private const val JACKET_WIDTH = 156
    private const val JACKET_HEIGHT = 144
    private const val JACKET_TOP = 24
    private const val JACKET_BOTTOM = JACKET_TOP + JACKET_HEIGHT

    /** 在后台生成供预览和保存共用的 B50 原图。 */
    suspend fun createBest50Bitmap(
        context: Context,
        dataList: List<SongWithChartsEntity>,
        old: List<RecordEntity>,
        new: List<RecordEntity>,
        preferredNickname: String?,
        onCardRendered: (Int) -> Unit
    ): Bitmap {
        // 取消导出时中断等待中的曲绘请求，让绘制流程及时退出。
        val exportContext = currentCoroutineContext()
        return runInterruptible(Dispatchers.IO) {
            val nickname = ProberRules.resolveExportNickname(
                globalNickname = Settings.getNickname(),
                preferredSourceNickname = preferredNickname,
                divingFishNickname = SpUtil.getDivingFishNickname(),
                divingFishUsername = SpUtil.getUserName()
            )
            renderBest50(context, dataList, old, new, nickname) { rendered ->
                exportContext.ensureActive()
                onCardRendered(rendered)
            }
        }
    }

    @JvmOverloads
    internal fun renderBest50(
        context: Context,
        dataList: List<SongWithChartsEntity>,
        old: List<RecordEntity>,
        new: List<RecordEntity>,
        nickname: String,
        onCardRendered: ((Int) -> Unit)? = null
    ): Bitmap {
        val bitmap = createBitmap(CONTAINER_WIDTH, CONTAINER_HEIGHT)
        val canvas = Canvas(bitmap)
        val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val songs = dataList.associateBy { it.songData.id }
        val glide = GlideApp.with(context.applicationContext)
        val jackets = mutableMapOf<String, FutureTarget<Bitmap>>()
        val placeholder by lazy {
            drawableToBitmap(context, R.drawable.mmd_song_jacket_placeholder, JACKET_WIDTH, JACKET_HEIGHT)
        }
        val boards = mutableMapOf<Int, Bitmap>()
        val badges = mutableMapOf<Int, Bitmap>()
        val roundedTypeface = ResourcesCompat.getFont(context, R.font.rounded_mplus_1c_bold)
            ?: Typeface.DEFAULT_BOLD
        var renderedCount = 0
        fun drawGroup(records: List<RecordEntity>, columns: Int, offsetX: Int) {
            for ((index, record) in records.withIndex()) {
                canvas.save()
                canvas.translate(
                    (offsetX + index % columns * (ITEM_WIDTH + ITEM_PADDING)).toFloat(),
                    (HEADER_HEIGHT + index / columns * (ITEM_HEIGHT + ITEM_PADDING)).toFloat()
                )
                val frameResource = record.getRatingBoard()
                val board = boards.getOrPut(frameResource) {
                    BitmapFactory.decodeResource(
                        context.resources, frameResource, BitmapFactory.Options().apply { inScaled = false }
                    )
                }
                val coverUrl = songs[record.songId]?.songData?.imageUrl
                val jacket = jackets[coverUrl]?.let(::awaitJacket) ?: placeholder
                drawSongItem(context, canvas, record, jacket, board, badges, roundedTypeface, imagePaint)
                canvas.restore()
                renderedCount++
                onCardRendered?.invoke(renderedCount)
            }
        }
        try {
            // 先把不同曲绘交给 Glide 并发加载，同一首歌的多个谱面可共用曲绘。
            val urls = (old.asSequence() + new.asSequence())
                .mapNotNull { songs[it.songId]?.songData?.imageUrl }
                .filter { it.isNotBlank() }
                .distinct()
            for (url in urls) {
                jackets[url] = glide.asBitmap().override(JACKET_WIDTH, JACKET_HEIGHT).centerCrop()
                    .disallowHardwareConfig().load(MaimaiDataClient.IMAGE_BASE_URL + url).submit()
            }

            val background = BitmapFactory.decodeResource(
                context.resources, R.drawable.mmd_player_best50, BitmapFactory.Options().apply { inScaled = false }
            )
            canvas.drawBitmap(background, null, Rect(0, 0, CONTAINER_WIDTH, CONTAINER_HEIGHT), imagePaint)

            drawGroup(old, columns = 7, offsetX = 0)
            drawGroup(new, columns = 3, offsetX = (ITEM_WIDTH + ITEM_PADDING) * 7 + VERSION_PADDING)
            drawHeader(context, canvas, nickname, old.sumOf { it.ra }, new.sumOf { it.ra }, roundedTypeface, imagePaint)
            return bitmap
        } finally {
            // 绘制结束或取消后统一释放请求；绘制期间直接使用 Glide 持有的位图。
            jackets.values.forEach { glide.clear(it) }
        }
    }

    @SuppressLint("DiscouragedApi")
    private fun drawHeader(
        context: Context,
        canvas: Canvas,
        nickname: String,
        oldRating: Int,
        newRating: Int,
        roundedTypeface: Typeface,
        imagePaint: Paint
    ) {
        val rating = oldRating + newRating
        canvas.drawBitmap(getRatingPlate(context, rating), 432f, 49f, imagePaint)
        val namePlateLeft = 432f
        val namePlateTop = 110f
        val namePlateWidth = 302
        val namePlateHeight = 46
        canvas.drawBitmap(
            drawableToBitmap(context, R.drawable.mmd_player_name_box, namePlateWidth, namePlateHeight),
            namePlateLeft, namePlateTop, imagePaint
        )
        canvas.drawBitmap(
            drawableToBitmap(context, R.drawable.mmd_player_rating_box, 302, 41), 432f, 165f, imagePaint
        )

        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = roundedTypeface
            textAlign = Paint.Align.LEFT
            textSize = 30f
            letterSpacing = 0.08f
            color = 0xFF282344.toInt()
        }
        val singleLineName = nickname.replace('\n', ' ').replace('\r', ' ').trim()
        val nameInset = 16f
        val nameWidth = namePlateWidth - 2f * nameInset
        val measuredNameWidth = namePaint.measureText(singleLineName)
        if (measuredNameWidth > nameWidth) {
            namePaint.textSize = (namePaint.textSize * nameWidth / measuredNameWidth).coerceAtLeast(22f)
        }
        val displayName = TextUtils.ellipsize(singleLineName, namePaint, nameWidth, TextUtils.TruncateAt.END).toString()
        val nameBounds = Rect()
        namePaint.getTextBounds(displayName, 0, displayName.length, nameBounds)
        canvas.drawText(
            displayName,
            namePlateLeft + nameInset,
            namePlateTop + namePlateHeight / 2f - nameBounds.exactCenterY(),
            namePaint
        )
        for ((index, digit) in rating.coerceAtLeast(0).toString().reversed().withIndex()) {
            val digitResource = when (digit) {
                '0' -> R.drawable.mmd_player_num_drating_0
                '1' -> R.drawable.mmd_player_num_drating_1
                '2' -> R.drawable.mmd_player_num_drating_2
                '3' -> R.drawable.mmd_player_num_drating_3
                '4' -> R.drawable.mmd_player_num_drating_4
                '5' -> R.drawable.mmd_player_num_drating_5
                '6' -> R.drawable.mmd_player_num_drating_6
                '7' -> R.drawable.mmd_player_num_drating_7
                '8' -> R.drawable.mmd_player_num_drating_8
                '9' -> R.drawable.mmd_player_num_drating_9
                else -> continue
            }
            canvas.drawBitmap(
                drawableToBitmap(context, digitResource, 28, 34), 598 - 21f * index, 58f, imagePaint
            )
        }

        val ratingText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD
            textSize = 14f
            color = ContextCompat.getColor(context, R.color.black)
        }
        canvas.drawText("旧版本：$oldRating   现行版本：$newRating", 480f, 190f, ratingText)
    }

    private fun drawSongItem(
        context: Context,
        canvas: Canvas,
        record: RecordEntity,
        jacket: Bitmap,
        board: Bitmap,
        badges: MutableMap<Int, Bitmap>,
        cardTypeface: Typeface,
        imagePaint: Paint
    ) {
        // The PNG already contains the three score rows. Keep its aspect ratio in the card.
        val scale = minOf(ITEM_WIDTH.toFloat() / board.width, ITEM_HEIGHT.toFloat() / board.height)
        val boardWidth = board.width * scale
        val boardHeight = board.height * scale
        val boardLeft = (ITEM_WIDTH - boardWidth) / 2f
        val boardTop = (ITEM_HEIGHT - boardHeight) / 2f
        val boardBounds = RectF(boardLeft, boardTop, boardLeft + boardWidth, boardTop + boardHeight)
        canvas.drawBitmap(board, null, boardBounds, imagePaint)

        val jacketLeft = (ITEM_WIDTH - JACKET_WIDTH) / 2
        val jacketBounds = Rect(jacketLeft, JACKET_TOP, jacketLeft + JACKET_WIDTH, JACKET_BOTTOM)
        canvas.drawBitmap(jacket, null, jacketBounds, imagePaint)

        drawIcon(context, canvas, record.getTypeIcon(), 3f, 0f, 96f, 27f)
        drawIcon(context, canvas, record.getRatingDiff(), 114f, 30f, 64f, 18f)
        drawCoverBadges(context, canvas, record, jacketBounds, badges, imagePaint)

        val textColor = ContextCompat.getColor(context, R.color.white)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cardTypeface
            textSize = 15f
            color = textColor
        }
        val title = record.title.replace('\n', ' ').replace('\r', ' ')
        val textWidth = ITEM_WIDTH - 52f
        val shortTitle = TextUtils.ellipsize(title, textPaint, textWidth, TextUtils.TruncateAt.END)
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(shortTitle.toString(), ITEM_WIDTH / 2f, 189f, textPaint)

        textPaint.typeface = ResourcesCompat.getFont(context, R.font.oxanium_bold) ?: cardTypeface
        textPaint.color = 0xFFFFDE65.toInt()
        textPaint.fontFeatureSettings = "tnum"
        val score = context.getString(R.string.maimaidx_achievement_desc, record.achievements)
        val rankResource = record.getRankIcon()
        val rank = badges.getOrPut(rankResource) { loadRankBadge(context, rankResource) }
        val rankGap = 7f
        val measuredScoreWidth = textPaint.measureText(score)
        val scoreWidth = measuredScoreWidth.coerceAtMost(textWidth - rankGap - rank.width)
        if (measuredScoreWidth > scoreWidth) textPaint.textScaleX = scoreWidth / measuredScoreWidth

        val scoreLeft = (ITEM_WIDTH - scoreWidth - rankGap - rank.width) / 2f
        val scoreCenterY = 203f
        val scoreBounds = Rect()
        textPaint.getTextBounds(score, 0, score.length, scoreBounds)
        textPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(score, scoreLeft, scoreCenterY - scoreBounds.exactCenterY(), textPaint)

        val rankLeft = (scoreLeft + scoreWidth + rankGap).roundToInt()
        val rankTop = (scoreCenterY - rank.height / 2f).roundToInt()
        canvas.drawBitmap(
            rank, null, Rect(rankLeft, rankTop, rankLeft + rank.width, rankTop + rank.height), imagePaint
        )

        textPaint.textScaleX = 1f
        textPaint.typeface = cardTypeface
        textPaint.color = textColor
        textPaint.textSize = 13f
        textPaint.textAlign = Paint.Align.CENTER
        val details = String.format(Locale.ROOT, "Lv %.1f   Rt %d", record.ds, record.ra)
        canvas.drawText(details, ITEM_WIDTH / 2f, 226f, textPaint)
    }

    private fun drawCoverBadges(
        context: Context,
        canvas: Canvas,
        record: RecordEntity,
        jacketBounds: Rect,
        badges: MutableMap<Int, Bitmap>,
        imagePaint: Paint
    ) {
        val resources = listOf(record.getFcIcon(), record.getFsIcon())
            .filter { it != R.drawable.mmd_player_rtsong_stub }
        if (resources.isEmpty()) return

        val badgeHeight = 28
        val slotRadius = 16f
        val slotGap = 3f
        val slotInset = 3f
        val slotFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xD9122034.toInt() }
        val slotOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x8C62748D.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val centerY = jacketBounds.bottom - slotInset - slotRadius
        val rightCenter = jacketBounds.right - slotInset - slotRadius
        for ((index, resource) in resources.withIndex()) {
            val centerX = rightCenter - (resources.lastIndex - index) * (2 * slotRadius + slotGap)
            canvas.drawCircle(centerX, centerY, slotRadius, slotFill)
            canvas.drawCircle(centerX, centerY, slotRadius, slotOutline)

            val badge = badges.getOrPut(resource) {
                // Size the visible badge body consistently across FC and FS variants.
                val trimmed = loadTrimmedBadge(context, resource, minimumAlpha = 128, padding = 1)
                val width = (trimmed.width.toFloat() / trimmed.height * badgeHeight).roundToInt()
                trimmed.scale(width, badgeHeight, true)
            }
            val left = (centerX - badge.width / 2f).roundToInt()
            val top = (centerY - badge.height / 2f).roundToInt()
            canvas.drawBitmap(
                badge, null, Rect(left, top, left + badge.width, top + badge.height), imagePaint
            )
        }
    }

    private fun loadRankBadge(context: Context, resource: Int): Bitmap {
        val trimmed = loadTrimmedBadge(context, resource)
        val height = 16
        val width = (trimmed.width.toFloat() / trimmed.height * height).roundToInt()
        val oversampled = trimmed.scale(width * 2, height * 2, true)
        return sharpenRankBadge(oversampled.scale(width, height, true))
    }

    private fun loadTrimmedBadge(
        context: Context,
        resource: Int,
        minimumAlpha: Int = 4,
        padding: Int = 0
    ): Bitmap {
        val bitmap = BitmapFactory.decodeResource(
            context.resources, resource, BitmapFactory.Options().apply { inScaled = false }
        )
        // Ignore the nearly transparent pixels around the sprite when measuring its visible bounds.
        val bounds = Rect()
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                if (pixels[y * bitmap.width + x] ushr 24 >= minimumAlpha) {
                    bounds.union(x, y, x + 1, y + 1)
                }
            }
        }
        if (bounds.isEmpty) return bitmap
        bounds.inset(-padding, -padding)
        bounds.intersect(0, 0, bitmap.width, bitmap.height)
        return Bitmap.createBitmap(bitmap, bounds.left, bounds.top, bounds.width(), bounds.height())
    }

    private fun sharpenRankBadge(bitmap: Bitmap): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val luminance = IntArray(pixels.size) { index ->
            val color = pixels[index]
            (3 * Color.red(color) + 6 * Color.green(color) + Color.blue(color)) / 10
        }
        val sharpened = pixels.copyOf()
        for (y in 1 until height - 1) {
            for (x in 1 until width - 1) {
                val index = y * width + x
                val center = pixels[index]
                // Keep the transparent edge and the shadow in the original sprite intact.
                if (Color.alpha(center) < 224 ||
                    Color.alpha(pixels[index - 1]) < 224 || Color.alpha(pixels[index + 1]) < 224 ||
                    Color.alpha(pixels[index - width]) < 224 || Color.alpha(pixels[index + width]) < 224
                ) continue

                val average = (
                    luminance[index - 1] + luminance[index + 1] +
                        luminance[index - width] + luminance[index + width]
                    ) / 4
                val boost = ((luminance[index] - average) * 3 / 4).coerceIn(-24, 24)
                sharpened[index] = Color.argb(
                    Color.alpha(center),
                    (Color.red(center) + boost).coerceIn(0, 255),
                    (Color.green(center) + boost).coerceIn(0, 255),
                    (Color.blue(center) + boost).coerceIn(0, 255)
                )
            }
        }
        return Bitmap.createBitmap(sharpened, width, height, Bitmap.Config.ARGB_8888)
    }

    /** 获取已提交的曲绘，下载失败时交给调用方绘制占位图。 */
    private fun awaitJacket(request: FutureTarget<Bitmap>): Bitmap? {
        return try {
            request.get()
        } catch (_: ExecutionException) {
            null
        }
    }

    private fun drawIcon(
        context: Context, canvas: Canvas, resource: Int, left: Float, top: Float, width: Float, height: Float
    ) {
        val drawable = ContextCompat.getDrawable(context, resource) ?: return
        val scale = minOf(width / drawable.intrinsicWidth, height / drawable.intrinsicHeight)
        val iconWidth = (drawable.intrinsicWidth * scale).roundToInt()
        val iconHeight = (drawable.intrinsicHeight * scale).roundToInt()
        val x = left.roundToInt()
        val y = (top + (height - iconHeight) / 2).roundToInt()
        drawable.setBounds(x, y, x + iconWidth, y + iconHeight)
        drawable.draw(canvas)
    }

    private fun drawableToBitmap(context: Context, resource: Int, width: Int, height: Int): Bitmap =
        BitmapFactory.decodeResource(context.resources, resource).scale(width, height, true)

    private fun getRatingPlate(context: Context, rating: Int): Bitmap {
        val resource = when (rating) {
            in 0..999 -> R.drawable.mmd_rating_plate_normal
            in 1000..1999 -> R.drawable.mmd_rating_plate_blue
            in 2000..3999 -> R.drawable.mmd_rating_plate_green
            in 4000..6999 -> R.drawable.mmd_rating_plate_orange
            in 7000..9999 -> R.drawable.mmd_rating_plate_red
            in 10000..11999 -> R.drawable.mmd_rating_plate_purple
            in 12000..12999 -> R.drawable.mmd_rating_plate_bronze
            in 13000..13999 -> R.drawable.mmd_rating_plate_silver
            in 14000..14499 -> R.drawable.mmd_rating_plate_gold
            in 14500..14999 -> R.drawable.mmd_rating_plate_platinum
            else -> R.drawable.mmd_rating_plate_rainbow
        }
        return drawableToBitmap(context, resource, 203, 52)
    }
}

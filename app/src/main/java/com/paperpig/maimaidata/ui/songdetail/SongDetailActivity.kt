package com.paperpig.maimaidata.ui.songdetail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.media.MediaPlayer
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import com.paperpig.maimaidata.MaimaiDataApplication
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.db.entity.RecordEntity
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.glide.GlideApp
import com.paperpig.maimaidata.model.ChartNotesRank
import com.paperpig.maimaidata.model.DifficultyType
import com.paperpig.maimaidata.model.FriendChartKey
import com.paperpig.maimaidata.model.FriendRanking
import com.paperpig.maimaidata.network.MaimaiDataClient
import com.paperpig.maimaidata.network.lxns.LxnsClient
import com.paperpig.maimaidata.repository.AliasRepository
import com.paperpig.maimaidata.repository.ChartRepository
import com.paperpig.maimaidata.repository.ChartStatsRepository
import com.paperpig.maimaidata.repository.RecordRepository
import com.paperpig.maimaidata.shared.imageviewer.CoverImageResolver
import com.paperpig.maimaidata.shared.imageviewer.SharedCoverViewerOverlay
import com.paperpig.maimaidata.shared.songdetail.NoteRankScope
import com.paperpig.maimaidata.shared.songdetail.SongDetailCalculator
import com.paperpig.maimaidata.shared.songdetail.SongDetailData
import com.paperpig.maimaidata.shared.songdetail.SongDetailScreen
import com.paperpig.maimaidata.shared.songdetail.SongDetailShareContent
import com.paperpig.maimaidata.shared.songdetail.TtsPlaybackState
import com.paperpig.maimaidata.shared.ui.LocalMaimaiImageRenderer
import com.paperpig.maimaidata.ui.compose.AndroidMaimaiImageRenderer
import com.paperpig.maimaidata.utils.FriendStore
import com.paperpig.maimaidata.utils.PermissionHelper
import com.paperpig.maimaidata.utils.PictureUtils
import com.paperpig.maimaidata.utils.SpUtil
import com.paperpig.maimaidata.utils.TtsManager
import com.paperpig.maimaidata.utils.enableAppEdgeToEdge
import com.paperpig.maimaidata.widgets.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

class SongDetailActivity : AppCompatActivity() {

    private lateinit var data: SongWithChartsEntity

    private var songDetailData by mutableStateOf<SongDetailData?>(null)
    private var aliases by mutableStateOf<List<String>>(emptyList())
    private var isFavorite by mutableStateOf(false)
    private var noteRankScope by mutableStateOf(NoteRankScope.ALL)
    private var ttsState by mutableStateOf(TtsPlaybackState.IDLE)
    private var ttsReadingPopupText by mutableStateOf<String?>(null)
    private var shareRequest by mutableStateOf<ShareCaptureRequest?>(null)
    private var isSharing by mutableStateOf(false)

    private var coverViewerMounted by mutableStateOf(false)
    private var coverViewerOpen by mutableStateOf(false)
    private var jacketBoundsInRoot by mutableStateOf<Rect?>(null)
    private var coverViewerPainter by mutableStateOf<Painter?>(null)
    private var coverViewerShowActions by mutableStateOf(false)
    private var coverViewerLoadedBitmap: Bitmap? = null
    private var coverViewerHighResLoaded = false
    private var coverViewerFileName: String? = null
    private var lastCoverActionClickTime = 0L
    private val coverTargets = mutableListOf<CustomTarget<Bitmap>>()
    private lateinit var permissionHelper: PermissionHelper

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            permissionHelper.onRequestPermissionsResult(result)
        }

    private var loadedRecords: List<RecordEntity> = emptyList()
    private val fitDiffByChartIndex = mutableMapOf<Int, Double?>()
    private val allRankByChartIndex = mutableMapOf<Int, ChartNotesRank?>()
    private val sameLevelRankByChartIndex = mutableMapOf<Int, ChartNotesRank?>()
    private val friendRankingsByChartIndex = mutableMapOf<Int, List<FriendRanking>>()

    private var friendRankingJob: Job? = null
    private var ttsJob: Job? = null
    private var shareJob: Job? = null

    private data class ShareCaptureRequest(
        val selectedPageIndex: Int,
        val titleExpanded: Boolean,
        val jacketPainter: Painter?,
        val recorded: CompletableDeferred<Result<Unit>> = CompletableDeferred()
    )

    // 异步准备音频，并统一处理解码或播放失败。
    private val mediaPlayer = MediaPlayer().apply {
        setOnPreparedListener {
            it.start()
            ttsState = TtsPlaybackState.PLAYING
        }
        setOnCompletionListener { ttsState = TtsPlaybackState.IDLE }
        setOnErrorListener { player, what, extra ->
            Log.e("TTS", "Audio playback failed: $what, $extra")
            player.reset()
            showTtsError()
            true
        }
    }

    companion object {
        const val EXTRA_DATA_KEY = "data"
        private const val EXTRA_CHART_INDEX = "chart_index"
        private const val STATE_NOTE_RANK_SCOPE = "note_rank_scope"
        private const val COVER_ACTION_DEBOUNCE_MS = 500L
        private const val SHARE_CAPTURE_TIMEOUT_MS = 5000L

        fun actionStart(
            context: Context,
            songWithChartsEntity: SongWithChartsEntity,
            chartIndex: Int? = null
        ) {
            val intent = Intent(context, SongDetailActivity::class.java).apply {
                putExtra(EXTRA_DATA_KEY, songWithChartsEntity)
                if (chartIndex != null) putExtra(EXTRA_CHART_INDEX, chartIndex)
            }
            context.startActivity(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableAppEdgeToEdge(
            lightNavigationBar = true,
            lightStatusBar = true
        )
        permissionHelper = PermissionHelper.with(this)

        data = intent.getParcelableExtra<SongWithChartsEntity>(EXTRA_DATA_KEY)!!
        savedInstanceState?.getString(STATE_NOTE_RANK_SCOPE)?.let { scopeName ->
            runCatching { NoteRankScope.valueOf(scopeName) }
                .getOrNull()
                ?.let { noteRankScope = it }
        }

        val initialChartIndex = if (savedInstanceState == null) {
            intent.getIntExtra(EXTRA_CHART_INDEX, -1)
        } else {
            -1
        }
        val initialPageIndex = SongDetailCalculator.pageIndexForChart(
            chartCount = data.charts.size,
            chartIndex = initialChartIndex
        )

        val songId = data.songData.id.toString()
        isFavorite = SpUtil.isFavorite(songId)
        rebuildSongDetailData()

        val defaultMaxValues = MaimaiDataApplication.instance.maxNotesStats?.let {
            listOf(it.total, it.tap, it.hold, it.slide, it.touch, it.break_)
        } ?: emptyList()

        setContent {
            val currentSong = songDetailData
            if (currentSong != null) {
                BackHandler(enabled = coverViewerOpen) {
                    closeCoverViewer()
                }
                LaunchedEffect(coverViewerOpen) {
                    enableAppEdgeToEdge(
                        lightNavigationBar = !coverViewerOpen,
                        lightStatusBar = !coverViewerOpen
                    )
                }

                CompositionLocalProvider(LocalMaimaiImageRenderer provides AndroidMaimaiImageRenderer) {
                    val activeShare = shareRequest
                    Layout(
                        content = {
                            if (activeShare != null) {
                                OffscreenShareCaptureHost(
                                    song = currentSong,
                                    aliases = aliases,
                                    defaultMaxValues = defaultMaxValues,
                                    noteRankScope = noteRankScope,
                                    request = activeShare,
                                    onBitmapCaptured = { bitmap ->
                                        handleCapturedShareBitmap(bitmap)
                                    },
                                    onCaptureFailed = { error ->
                                        handleShareFailure(error)
                                    }
                                )
                            }

                            SongDetailScreen(
                                song = currentSong,
                                aliases = aliases,
                                coverBaseUrl = MaimaiDataClient.IMAGE_BASE_URL,
                                defaultMaxValues = defaultMaxValues,
                                isFavorite = isFavorite,
                                ttsState = ttsState,
                                ttsReadingPopupText = ttsReadingPopupText,
                                initialPageIndex = initialPageIndex,
                                noteRankScope = noteRankScope,
                                isSharing = isSharing,
                                hideJacketForTransition = coverViewerMounted,
                                onJacketBoundsChanged = { bounds ->
                                    jacketBoundsInRoot = bounds
                                },
                                onNavigateBack = { finish() },
                                onToggleFavorite = {
                                    val next = !isFavorite
                                    SpUtil.setFavorite(songId, next)
                                    isFavorite = next
                                },
                                onShareClick = { selectedPageIndex, titleExpanded, jacketPainter ->
                                    requestShareCapture(selectedPageIndex, titleExpanded, jacketPainter)
                                },
                                onCoverClick = { jacketPainter ->
                                    openCoverViewer(currentSong, jacketPainter)
                                },
                                onTtsClick = {
                                    if (ttsState == TtsPlaybackState.IDLE) {
                                        playTTS(currentSong.reading)
                                    } else {
                                        stopTts()
                                    }
                                },
                                onDismissTtsPopup = { ttsReadingPopupText = null },
                                onSelectNoteRankScope = { scope -> noteRankScope = scope },
                                onNoRecordTipsClick = {
                                    Toast.makeText(
                                        this@SongDetailActivity,
                                        R.string.no_record_tips,
                                        Toast.LENGTH_LONG
                                    ).show()
                                },
                                onCopyText = { text -> copyTextToClipboard(text) }
                            )

                            if (coverViewerMounted) {
                                SharedCoverViewerOverlay(
                                    isOpen = coverViewerOpen,
                                    sourceBoundsInRoot = jacketBoundsInRoot,
                                    imagePainter = coverViewerPainter,
                                    showActionButtons = coverViewerShowActions,
                                    onSaveClick = { handleSaveCoverClick() },
                                    onShareClick = { handleShareCoverClick() },
                                    onDismissRequest = { closeCoverViewer() },
                                    onClosed = { onCoverViewerClosed() }
                                )
                            }
                        }
                    ) { measurables, constraints ->
                        val exactConstraints = Constraints.fixed(constraints.maxWidth, constraints.maxHeight)
                        val placeables = measurables.map { it.measure(exactConstraints) }
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeables.forEach { it.placeRelative(0, 0) }
                        }
                    }
                }
            }
        }

        observeSongData()
    }

    override fun onResume() {
        super.onResume()
        refreshFriendRankings()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_NOTE_RANK_SCOPE, noteRankScope.name)
    }

    // 离开详情页时停止语音，防止后台请求完成后突然播放。
    override fun onStop() {
        stopTts()
        super.onStop()
    }

    // 释放原生播放器，避免多次打开详情页积累音频资源。
    override fun onDestroy() {
        friendRankingJob?.cancel()
        shareJob?.cancel()
        shareRequest = null
        isSharing = false
        clearCoverViewerTargets()
        coverViewerPainter = null
        coverViewerLoadedBitmap = null
        ttsReadingPopupText = null
        mediaPlayer.release()
        super.onDestroy()
    }

    private fun observeSongData() {
        val db = AppDataBase.getInstance()
        val songId = data.songData.id

        if (Settings.getEnableShowAlias()) {
            AliasRepository.getInstance(db.aliasDao())
                .getAliasListBySongId(songId)
                .observe(this) { list ->
                    aliases = list.map { it.alias }
                }
        }

        RecordRepository.getInstance(db.recordDao())
            .getRecordsBySongId(songId)
            .observe(this) { records ->
                loadedRecords = records
                rebuildSongDetailData()
            }

        val statsRepo = ChartStatsRepository.getInstance(db.chartStatsDao())
        val chartRepo = ChartRepository.getInstance(db.chartDao())
        data.charts.forEachIndexed { index, chart ->
            statsRepo.getChartStatsBySongIdAndDifficultyIndex(songId, index)
                .observe(this) { stats ->
                    fitDiffByChartIndex[index] = stats?.fitDiff
                    rebuildSongDetailData()
                }

            chartRepo.getChartNotesRank(chart, level = null)
                .observe(this) { rank ->
                    allRankByChartIndex[index] = rank
                    rebuildSongDetailData()
                }

            val isUtage = chart.difficultyType == DifficultyType.UTAGE ||
                chart.difficultyType == DifficultyType.UTAGE_PLAYER2
            if (!isUtage && chart.level.isNotBlank()) {
                chartRepo.getChartNotesRank(chart, level = chart.level)
                    .observe(this) { rank ->
                        sameLevelRankByChartIndex[index] = rank
                        rebuildSongDetailData()
                    }
            }
        }
    }

    private fun rebuildSongDetailData() {
        songDetailData = data.toSongDetailData(
            records = loadedRecords,
            fitDiffByChartIndex = fitDiffByChartIndex,
            allRankByChartIndex = allRankByChartIndex,
            sameLevelRankByChartIndex = sameLevelRankByChartIndex,
            friendRankingsByChartIndex = friendRankingsByChartIndex
        )
    }

    private fun refreshFriendRankings() {
        friendRankingJob?.cancel()
        friendRankingsByChartIndex.clear()
        rebuildSongDetailData()
        friendRankingJob = lifecycleScope.launch {
            val loaded = mutableMapOf<Int, List<FriendRanking>>()
            for (index in data.charts.indices) {
                val chart = data.charts[index]
                val key = FriendChartKey.fromCatalog(data.songData.id, chart.difficultyType)
                    ?: continue
                val ranks = try {
                    withContext(Dispatchers.IO) { FriendStore.getInstance().getChartRankings(key) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // A friend cache error must not prevent local song details.
                    emptyList()
                }
                if (ranks.isNotEmpty()) {
                    loaded[index] = ranks
                }
            }
            friendRankingsByChartIndex.clear()
            friendRankingsByChartIndex.putAll(loaded)
            rebuildSongDetailData()
        }
    }

    private fun requestShareCapture(
        selectedPageIndex: Int,
        titleExpanded: Boolean,
        jacketPainter: Painter?
    ) {
        if (isSharing) return
        isSharing = true
        shareRequest = ShareCaptureRequest(
            selectedPageIndex = selectedPageIndex,
            titleExpanded = titleExpanded,
            jacketPainter = jacketPainter
        )
    }

    private fun handleCapturedShareBitmap(rawBitmap: Bitmap) {
        shareRequest = null
        shareJob = lifecycleScope.launch {
            var shareBitmap: Bitmap? = null
            try {
                shareBitmap = if (rawBitmap.config == Bitmap.Config.HARDWARE) {
                    rawBitmap.copy(Bitmap.Config.ARGB_8888, false)
                } else {
                    rawBitmap
                }
                val file = PictureUtils.saveCacheBitmap(
                    this@SongDetailActivity,
                    shareBitmap,
                    "song_${data.songData.id}_"
                ) ?: error("Could not cache song detail image")
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && !isFinishing) {
                    PictureUtils.shareImage(this@SongDetailActivity, file)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleShareFailure(e)
            } finally {
                if (shareBitmap != null && shareBitmap !== rawBitmap) {
                    shareBitmap.recycle()
                }
                shareRequest = null
                isSharing = false
            }
        }
    }

    private fun handleShareFailure(error: Throwable) {
        shareRequest = null
        isSharing = false
        Log.e("SongDetail", "Failed to share song details", error)
        Toast.makeText(
            this@SongDetailActivity,
            R.string.image_generation_error,
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun openCoverViewer(song: SongDetailData, thumbnailPainter: Painter?) {
        clearCoverViewerTargets()
        coverViewerHighResLoaded = false
        coverViewerLoadedBitmap = null
        coverViewerShowActions = false
        coverViewerPainter = thumbnailPainter

        val spec = CoverImageResolver.resolveCoverSpec(
            rawId = song.id.toString(),
            thumbnailUrl = MaimaiDataClient.IMAGE_BASE_URL + song.imageUrl,
            divingFishCoverBaseUrl = MaimaiDataClient.DIVING_FISH_COVER_URL,
            lxnsCoverBaseUrl = LxnsClient.COVER_URL
        )
        coverViewerFileName = spec.fileName
        coverViewerMounted = true
        coverViewerOpen = true

        loadHighResCover(spec.largeCoverUrl, spec.fallbackCoverUrl)
    }

    private fun closeCoverViewer() {
        coverViewerOpen = false
    }

    private fun onCoverViewerClosed() {
        clearCoverViewerTargets()
        coverViewerMounted = false
        coverViewerPainter = null
        coverViewerLoadedBitmap = null
        coverViewerShowActions = false
        coverViewerHighResLoaded = false
    }

    private fun clearCoverViewerTargets() {
        val glide = GlideApp.with(applicationContext)
        coverTargets.forEach { glide.clear(it) }
        coverTargets.clear()
    }

    private fun loadHighResCover(largeCoverUrl: String, fallbackCoverUrl: String?) {
        val largeTarget = object : CustomTarget<Bitmap>() {
            override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                if (!coverViewerMounted) return
                coverViewerHighResLoaded = true
                coverViewerLoadedBitmap = resource
                coverViewerPainter = BitmapPainter(resource.asImageBitmap())
                coverViewerShowActions = true
            }

            override fun onLoadFailed(errorDrawable: Drawable?) {
                if (!coverViewerMounted) return
                if (fallbackCoverUrl != null) {
                    loadFallbackHighResCover(fallbackCoverUrl)
                } else {
                    showCoverError()
                }
            }

            override fun onLoadCleared(placeholder: Drawable?) {
                coverViewerLoadedBitmap = null
            }
        }
        coverTargets.add(largeTarget)
        GlideApp.with(applicationContext)
            .asBitmap()
            .load(largeCoverUrl)
            .disallowHardwareConfig()
            .into(largeTarget)
    }

    private fun loadFallbackHighResCover(fallbackCoverUrl: String) {
        val fallbackTarget = object : CustomTarget<Bitmap>() {
            override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                if (!coverViewerMounted) return
                coverViewerHighResLoaded = true
                coverViewerLoadedBitmap = resource
                coverViewerPainter = BitmapPainter(resource.asImageBitmap())
                coverViewerShowActions = true
            }

            override fun onLoadFailed(errorDrawable: Drawable?) {
                if (!coverViewerMounted) return
                showCoverError()
            }

            override fun onLoadCleared(placeholder: Drawable?) {
                coverViewerLoadedBitmap = null
            }
        }
        coverTargets.add(fallbackTarget)
        GlideApp.with(applicationContext)
            .asBitmap()
            .load(fallbackCoverUrl)
            .disallowHardwareConfig()
            .into(fallbackTarget)
    }

    private fun showCoverError() {
        if (!isFinishing && !isDestroyed) {
            Toast.makeText(
                this@SongDetailActivity,
                R.string.download_cover_error,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun isCoverActionDebounced(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - lastCoverActionClickTime < COVER_ACTION_DEBOUNCE_MS) return true
        lastCoverActionClickTime = now
        return false
    }

    private fun handleSaveCoverClick() {
        if (isCoverActionDebounced()) return
        val sourceBitmap = coverViewerLoadedBitmap ?: return
        val fileName = coverViewerFileName ?: return
        permissionHelper.registerLauncher(requestPermissionLauncher)
            .checkStoragePermission(object : PermissionHelper.PermissionCallback {
                override fun onAllGranted() {
                    lifecycleScope.launch {
                        val bitmap = Bitmap.createScaledBitmap(sourceBitmap, 400, 400, true)
                        PictureUtils.savePicture(
                            this@SongDetailActivity,
                            bitmap,
                            PictureUtils.coverPath,
                            fileName
                        )
                    }
                }

                override fun onDenied(deniedPermissions: List<String>) {
                    Toast.makeText(
                        this@SongDetailActivity,
                        getString(R.string.storage_permission_denied),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            })
    }

    private fun handleShareCoverClick() {
        if (isCoverActionDebounced()) return
        val sourceBitmap = coverViewerLoadedBitmap ?: return
        lifecycleScope.launch {
            val file = PictureUtils.saveCacheBitmap(
                this@SongDetailActivity,
                Bitmap.createScaledBitmap(sourceBitmap, 400, 400, true)
            ) ?: return@launch
            val uri = FileProvider.getUriForFile(
                this@SongDetailActivity,
                "${packageName}.fileprovider",
                file
            )
            PictureUtils.shareImage(this@SongDetailActivity, uri)
        }
    }

    @Composable
    private fun OffscreenShareCaptureHost(
        song: SongDetailData,
        aliases: List<String>,
        defaultMaxValues: List<Int>,
        noteRankScope: NoteRankScope,
        request: ShareCaptureRequest,
        onBitmapCaptured: (Bitmap) -> Unit,
        onCaptureFailed: (Throwable) -> Unit
    ) {
        val graphicsLayer = rememberGraphicsLayer()

        LaunchedEffect(request) {
            try {
                withTimeout(SHARE_CAPTURE_TIMEOUT_MS) {
                    request.recorded.await()
                }.getOrThrow()
                withFrameNanos { }
                val captured = graphicsLayer.toImageBitmap().asAndroidBitmap()
                onBitmapCaptured(captured)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onCaptureFailed(e)
            }
        }

        Layout(
            modifier = Modifier.zIndex(-1f),
            content = {
                SongDetailShareContent(
                    song = song,
                    aliases = aliases,
                    coverBaseUrl = MaimaiDataClient.IMAGE_BASE_URL,
                    defaultMaxValues = defaultMaxValues,
                    selectedPageIndex = request.selectedPageIndex,
                    titleExpanded = request.titleExpanded,
                    noteRankScope = noteRankScope,
                    jacketPainter = request.jacketPainter,
                    modifier = Modifier.drawWithContent {
                        val width = size.width.toInt()
                        val height = size.height.toInt()
                        val scaleFactor = SongDetailCalculator.computeShareScale(width, height)
                        if (scaleFactor <= 0f) {
                            request.recorded.complete(
                                Result.failure(IllegalStateException("Invalid share capture bounds: ${width}x$height"))
                            )
                            return@drawWithContent
                        }
                        val outWidth = (width * scaleFactor).toInt().coerceAtLeast(1)
                        val outHeight = (height * scaleFactor).toInt().coerceAtLeast(1)
                        try {
                            graphicsLayer.record(size = IntSize(outWidth, outHeight)) {
                                scale(
                                    scaleX = scaleFactor,
                                    scaleY = scaleFactor,
                                    pivot = Offset.Zero
                                ) {
                                    this@drawWithContent.drawContent()
                                }
                            }
                            request.recorded.complete(Result.success(Unit))
                        } catch (e: Throwable) {
                            request.recorded.complete(Result.failure(e))
                        }
                    }
                )
            }
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val unboundedHeight = Constraints(
                minWidth = width,
                maxWidth = width,
                minHeight = 0,
                maxHeight = Constraints.Infinity
            )
            val placeable = measurables[0].measure(unboundedHeight)
            layout(width, constraints.maxHeight) {
                placeable.placeRelative(0, 0)
            }
        }
    }

    private fun copyTextToClipboard(textToCopy: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("Copied Text", textToCopy))
            Toast.makeText(this, "已复制：$textToCopy", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "无法访问剪贴板", Toast.LENGTH_SHORT).show()
        }
    }

    // 仅播放最近一次点击的曲名，避免较慢的旧请求覆盖新请求。
    private fun playTTS(content: String) {
        if (content.isBlank()) return
        ttsReadingPopupText = content
        ttsJob?.cancel()
        mediaPlayer.reset()
        ttsState = TtsPlaybackState.LOADING
        ttsJob = lifecycleScope.launch {
            try {
                val transTTSFilePath = TtsManager.transTTS(content)
                mediaPlayer.setDataSource(transTTSFilePath)
                mediaPlayer.prepareAsync()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("TTS", "Failed to play song title", e)
                mediaPlayer.reset()
                showTtsError()
            }
        }
    }

    // 提示网络或音频异常，允许用户重新点击播放。
    private fun showTtsError() {
        ttsState = TtsPlaybackState.IDLE
        Toast.makeText(this, R.string.tts_play_failed, Toast.LENGTH_SHORT).show()
    }

    // 取消合成和播放，统一清理按钮动效。
    private fun stopTts() {
        ttsJob?.cancel()
        mediaPlayer.reset()
        ttsReadingPopupText = null
        ttsState = TtsPlaybackState.IDLE
    }
}

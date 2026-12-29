package com.paperpig.maimaidata.ui.songdetail

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.Animatable
import android.graphics.drawable.ColorDrawable
import android.media.MediaPlayer
import android.os.Bundle
import android.text.TextUtils
import android.util.Log
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import androidx.core.view.isVisible
import androidx.core.view.marginBottom
import androidx.core.view.marginTop
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentPagerAdapter
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.lifecycleScope
import androidx.viewpager.widget.ViewPager
import com.google.android.flexbox.FlexboxLayout
import com.google.android.material.appbar.AppBarLayout
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.ActivitySongDetailBinding
import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.db.entity.RecordEntity
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.glide.GlideApp
import com.paperpig.maimaidata.model.NoteRankScope
import com.paperpig.maimaidata.network.MaimaiDataClient
import com.paperpig.maimaidata.repository.AliasRepository
import com.paperpig.maimaidata.repository.RecordRepository
import com.paperpig.maimaidata.ui.BaseActivity
import com.paperpig.maimaidata.utils.Constants
import com.paperpig.maimaidata.utils.PictureUtils
import com.paperpig.maimaidata.utils.SpUtil
import com.paperpig.maimaidata.utils.TtsManager
import com.paperpig.maimaidata.utils.applyTopSystemBarsPadding
import com.paperpig.maimaidata.utils.setCopyOnLongClick
import com.paperpig.maimaidata.utils.setShrinkOnTouch
import com.paperpig.maimaidata.utils.toDp
import com.paperpig.maimaidata.widgets.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.sqrt


class SongDetailActivity : BaseActivity<ActivitySongDetailBinding>() {

    override val lightStatusBar = true

    private lateinit var data: SongWithChartsEntity
    private var pendingChartPage: Int? = null
    private var shareJob: Job? = null
    private val _noteRankScope = MutableLiveData(NoteRankScope.ALL)
    val noteRankScope: LiveData<NoteRankScope> = _noteRankScope

    // 异步准备音频，并统一处理解码或播放失败。
    private val mediaPlayer = MediaPlayer().apply {
        setOnPreparedListener {
            it.start()
            updateTtsState(TtsState.PLAYING)
        }
        setOnCompletionListener { updateTtsState(TtsState.IDLE) }
        setOnErrorListener { player, what, extra ->
            Log.e("TTS", "Audio playback failed: $what, $extra")
            player.reset()
            showTtsError()
            true
        }
    }
    private var ttsJob: Job? = null
    private var ttsAnimator: ObjectAnimator? = null
    private var ttsState = TtsState.IDLE
    private var ttsReadingPopup: PopupWindow? = null

    // 区分语音准备和实际播放，以便按钮显示对应反馈。
    private enum class TtsState { IDLE, LOADING, PLAYING }

    companion object {
        const val EXTRA_DATA_KEY = "data"
        private const val EXTRA_CHART_INDEX = "chart_index"
        private const val STATE_TITLE_EXPANDED = "song_title_expanded"
        private const val STATE_NOTE_RANK_SCOPE = "note_rank_scope"
        private const val COLLAPSED_TITLE_LINES = 2
        private const val MAX_SHARE_IMAGE_EDGE = 8192
        private const val MAX_SHARE_IMAGE_PIXELS = 8_000_000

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

    override fun onBeforeSetContentView() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS)
        window.requestFeature(Window.FEATURE_CONTENT_TRANSITIONS)
    }

    override fun inflateBinding() = ActivitySongDetailBinding.inflate(layoutInflater)

    override fun onApplyCustomEdgeToEdgeInsets() {
        // 由固定的根布局留出状态栏空间，并裁剪滑动中的页头和谱面。
        binding.root.applyTopSystemBarsPadding(includeHorizontal = false)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        with(binding) {
            setSupportActionBar(toolbar)
            supportActionBar?.apply {
                setDisplayHomeAsUpEnabled(true)
                setDisplayShowHomeEnabled(true)
            }

            data = intent.getParcelableExtra<SongWithChartsEntity>(EXTRA_DATA_KEY)!!
            if (savedInstanceState == null) {
                val chartIndex = intent.getIntExtra(EXTRA_CHART_INDEX, -1)
                if (chartIndex in data.charts.indices) {
                    pendingChartPage = data.charts.lastIndex - chartIndex
                }
            } else {
                savedInstanceState.getString(STATE_NOTE_RANK_SCOPE)?.let { scopeName ->
                    runCatching { NoteRankScope.valueOf(scopeName) }
                        .getOrNull()
                        ?.let { _noteRankScope.value = it }
                }
            }
            val songData = data.songData

            val genreColor = ContextCompat.getColor(this@SongDetailActivity, songData.bgColor)
            val headerColor = ColorUtils.blendARGB(Color.WHITE, genreColor, 0.13f)
            root.setBackgroundColor(headerColor)
            appbarLayout.setBackgroundColor(headerColor)
            toolbar.setBackgroundColor(headerColor)
            val expandedToolbarTitle = getString(R.string.song_detail_title)
            supportActionBar?.title = expandedToolbarTitle
            appbarLayout.addOnOffsetChangedListener(AppBarLayout.OnOffsetChangedListener { appBar, offset ->
                val collapseRange = appBar.totalScrollRange
                val collapsed = collapseRange > 0 && -offset >= collapseRange * 0.8f
                val title = if (collapsed) songData.title else expandedToolbarTitle
                if (toolbar.title != title) {
                    supportActionBar?.title = title
                }
            })
            songJacket.clipToOutline = true
            GlideApp.with(this@SongDetailActivity)
                .load(MaimaiDataClient.IMAGE_BASE_URL + songData.imageUrl)
                .disallowHardwareConfig()
                .placeholder(R.drawable.mmd_song_jacket_placeholder)
                .error(R.drawable.mmd_song_jacket_placeholder)
                .into(songJacket)

            //显示歌曲信息
            setupSongTitle(songData.title, savedInstanceState?.getBoolean(STATE_TITLE_EXPANDED) == true)

            songIdText.apply {
                text = songData.id.toString()

                setShrinkOnTouch()
                setCopyOnLongClick(songData.id.toString())
            }

            songArtist.text = songData.artist
            songBpm.text = songData.bpm.toString()
            songGenre.text = songData.genre
            songType.apply {
                val isDx = songData.type == Constants.CHART_TYPE_DX
                setImageResource(if (isDx) R.drawable.ic_deluxe else R.drawable.ic_standard)
                contentDescription = getString(
                    if (isDx) R.string.song_detail_dx_chart else R.string.song_detail_standard_chart
                )
            }
            setVersionImage(songAddVersion, songData.version)
            setCnVersionImage(songAddCnVersion, songData.from)
            songVersions.isVisible = songAddVersion.isVisible || songAddCnVersion.isVisible

            // 同一按钮负责播放和取消，加载期间也能立即停止。
            ttsPlayButton.setOnClickListener {
                if (ttsState == TtsState.IDLE) {
                    playTTS(songData.reading)
                } else {
                    stopTts()
                }
            }


            if (Settings.getEnableShowAlias()) {
                AliasRepository.getInstance(AppDataBase.getInstance().aliasDao())
                    .getAliasListBySongId(songData.id).observe(this@SongDetailActivity) { aliases ->
                        aliasSection.isVisible = aliases.isNotEmpty()
                        songAliases.removeAllViews()
                        aliases.forEach { item ->
                            val chip = TextView(this@SongDetailActivity).apply {
                                text = item.alias
                                textSize = 13f
                                setTextColor(ContextCompat.getColor(context, R.color.song_detail_text))
                                setBackgroundResource(R.drawable.song_detail_alias)
                                layoutParams = FlexboxLayout.LayoutParams(
                                    ViewGroup.LayoutParams.WRAP_CONTENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT
                                ).apply {
                                    marginEnd = 6.toDp().toInt()
                                    bottomMargin = 4.toDp().toInt()
                                }
                                setShrinkOnTouch()
                                setCopyOnLongClick(item.alias)
                            }
                            songAliases.addView(chip)
                        }
                    }
            }

            //打开歌曲大图
            songJacket.setOnClickListener {
                val options: ActivityOptions = ActivityOptions
                    .makeSceneTransitionAnimation(
                        this@SongDetailActivity,
                        binding.songJacket,
                        "shared_image"
                    )
                PinchImageActivity.actionStart(
                    this@SongDetailActivity,
                    MaimaiDataClient.IMAGE_BASE_URL + songData.imageUrl,
                    songData.id.toString(),
                    options.toBundle()
                )
            }

            val songId = songData.id.toString()
            updateFavoriteState(SpUtil.isFavorite(songId))
            favButton.setOnClickListener {
                val favorite = !SpUtil.isFavorite(songId)
                SpUtil.setFavorite(songId, favorite)
                updateFavoriteState(favorite)
            }

            viewPager.addOnPageChangeListener(object : ViewPager.SimpleOnPageChangeListener() {
                override fun onPageScrollStateChanged(state: Int) {
                    shareButton.isEnabled = state == ViewPager.SCROLL_STATE_IDLE &&
                        (viewPager.adapter?.count ?: 0) > 0
                }
            })
            shareButton.setOnClickListener { shareSongDetails(headerColor) }

            //获取成绩数据
            RecordRepository.getInstance(AppDataBase.getInstance().recordDao())
                .getRecordsBySongId(songData.id).observe(this@SongDetailActivity) {
                    setupFragments(it)
                }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_TITLE_EXPANDED, binding.songTitle.maxLines > COLLAPSED_TITLE_LINES)
        outState.putString(
            STATE_NOTE_RANK_SCOPE,
            (_noteRankScope.value ?: NoteRankScope.ALL).name
        )
    }

    fun setNoteRankScope(scope: NoteRankScope) {
        if (_noteRankScope.value != scope) {
            _noteRankScope.value = scope
        }
    }

    private fun setupSongTitle(title: String, expanded: Boolean) = with(binding) {
        songTitle.apply {
            text = title
            setShrinkOnTouch()
            setCopyOnLongClick(title)
            setOnClickListener { setSongTitleExpanded(maxLines == COLLAPSED_TITLE_LINES) }
            addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                post {
                    val titleLayout = layout ?: return@post
                    val lastLine = titleLayout.lineCount - 1
                    val canToggle = maxLines > COLLAPSED_TITLE_LINES ||
                        (lastLine >= 0 && titleLayout.getEllipsisCount(lastLine) > 0)
                    isClickable = canToggle
                    songTitleToggle.isVisible = canToggle
                }
            }
        }
        songTitleToggle.setOnClickListener { songTitle.performClick() }
        setSongTitleExpanded(expanded)
    }

    private fun setSongTitleExpanded(expanded: Boolean) = with(binding) {
        songTitle.maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_TITLE_LINES
        songTitle.ellipsize = if (expanded) null else TextUtils.TruncateAt.END
        songTitleToggle.setText(
            if (expanded) R.string.song_detail_collapse_title else R.string.song_detail_expand_title
        )
    }

    private fun updateFavoriteState(favorite: Boolean) {
        binding.favButton.apply {
            isSelected = favorite
            contentDescription = getString(
                if (favorite) R.string.song_detail_favorite_remove else R.string.song_detail_favorite_add
            )
        }
    }

    private fun setupFragments(recordList: List<RecordEntity>) {
        val list = ArrayList<Fragment>()
        val song = data.songData

        (1..data.charts.size).forEach { i ->
            val position = data.charts.size - i
            // Buddy 的合计成绩属于整首歌，切换 1P/2P 时复用同一条记录。
            list.add(SongLevelFragment.newInstance(data, position, recordList.find {
                it.songId == song.id && (song.buddy != null || it.levelIndex == position)
            }))
        }

        val pager = binding.viewPager
        val selectedPage = pendingChartPage ?: pager.currentItem.takeIf { pager.adapter != null }
        pager.adapter = LevelDataFragmentAdapter(supportFragmentManager, -1, list)
        binding.tabLayout.setupWithViewPager(pager)
        if (selectedPage != null && selectedPage in list.indices) {
            pager.setCurrentItem(selectedPage, false)
        }
        pendingChartPage = null
        binding.shareButton.isEnabled = list.isNotEmpty()
    }

    private fun shareSongDetails(@ColorInt headerColor: Int) {
        if (shareJob?.isActive == true) return
        shareJob = lifecycleScope.launch {
            try {
                val bitmap = captureSongDetails(headerColor)
                val file = try {
                    PictureUtils.saveCacheBitmap(
                        this@SongDetailActivity, bitmap, "song_${data.songData.id}_"
                    ) ?: error("Could not cache song detail image")
                } finally {
                    bitmap.recycle()
                }
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && !isFinishing) {
                    PictureUtils.shareImage(this@SongDetailActivity, file)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("SongDetail", "Failed to share song details", e)
                Toast.makeText(
                    this@SongDetailActivity, R.string.image_generation_error, Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun captureSongDetails(@ColorInt headerColor: Int): Bitmap = with(binding) {
        val adapter = viewPager.adapter as? LevelDataFragmentAdapter
        val fragment = checkNotNull(adapter?.primaryFragment)
        val chartContent = fragment.requireView().requireViewById<ViewGroup>(R.id.chart_content)
        val toolbarSpace = songHeaderToolbarSpace.height
        val headerHeight = songHeader.height - toolbarSpace
        val chartTop = headerHeight + tabLayout.height
        val width = root.width
        // 将卡片内的好友区转换到整页坐标，分享图可跳过榜单并保留卡片边框。
        val rankingBounds = Rect(0, chartContent.height, width, chartContent.height)
        val rankingPanel = chartContent.findViewById<View>(R.id.friend_ranking_panel)
        if (rankingPanel != null && rankingPanel.isVisible && rankingPanel.height > 0) {
            rankingBounds.set(0, 0, rankingPanel.width, rankingPanel.height)
            chartContent.offsetDescendantRectToMyCoords(rankingPanel, rankingBounds)
            rankingBounds.top -= rankingPanel.marginTop
            rankingBounds.bottom += rankingPanel.marginBottom
        }
        val rankingHeight = rankingBounds.height()
        val height = chartTop + chartContent.height - rankingHeight
        check(width > 0 && headerHeight > 0 && tabLayout.height > 0 && chartContent.height > 0)

        // 保留常见屏幕的原始分辨率，限制大屏或超长内容的位图内存和边长。
        val scale = minOf(
            1f,
            MAX_SHARE_IMAGE_EDGE.toFloat() / maxOf(width, height),
            sqrt(MAX_SHARE_IMAGE_PIXELS / (width.toDouble() * height)).toFloat()
        )
        val bitmap = Bitmap.createBitmap(
            (width * scale).toInt().coerceAtLeast(1),
            (height * scale).toInt().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        Canvas(bitmap).apply {
            scale(scale, scale)
            drawColor(ContextCompat.getColor(this@SongDetailActivity, R.color.song_detail_canvas))
            // 复用页面上的布局，截取完整曲目信息与当前谱面内容，保留既有滚动位置。
            withClip(0, 0, width, headerHeight) {
                drawColor(headerColor)
                translate(0f, -toolbarSpace.toFloat())
                songHeader.draw(this)
            }
            withClip(0, headerHeight, width, chartTop) {
                translate(-tabLayout.scrollX.toFloat(), headerHeight.toFloat())
                tabLayout.draw(this)
            }
            withTranslation(y = chartTop.toFloat()) {
                withClip(0, 0, width, rankingBounds.top) {
                    chartContent.draw(this)
                }
                if (rankingHeight > 0) {
                    withTranslation(y = -rankingHeight.toFloat()) {
                        withClip(0, rankingBounds.bottom, width, chartContent.height) {
                            chartContent.draw(this)
                        }
                    }
                }
            }
        }
        bitmap
    }

    // 仅播放最近一次点击的曲名，避免较慢的旧请求覆盖新请求。
    private fun playTTS(content: String) {
        if (content.isBlank()) return
        showTtsReadingPopup(content)
        ttsJob?.cancel()
        mediaPlayer.reset()
        updateTtsState(TtsState.LOADING)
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
        updateTtsState(TtsState.IDLE)
        Toast.makeText(this, R.string.tts_play_failed, Toast.LENGTH_SHORT).show()
    }

    // 仅对图标执行加载和声波动画，保持按钮底座稳定，减少视觉干扰。
    private fun updateTtsState(state: TtsState) {
        ttsState = state
        ttsAnimator?.cancel()
        ttsAnimator = null
        (binding.ttsPlayButton.drawable as? Animatable)?.stop()
        binding.ttsPlayButton.apply {
            val icon = when (state) {
                TtsState.IDLE -> R.drawable.mmd_ic_tts_play
                TtsState.LOADING -> R.drawable.mmd_ic_tts_loading
                TtsState.PLAYING -> R.drawable.mmd_ic_tts_playing
            }
            setImageResource(icon)
            contentDescription = getString(when (state) {
                TtsState.IDLE -> R.string.play_title
                TtsState.LOADING -> R.string.tts_loading
                TtsState.PLAYING -> R.string.tts_stop
            })
            ttsAnimator = when (state) {
                TtsState.IDLE -> null
                TtsState.LOADING -> ObjectAnimator.ofInt(drawable, "level", 0, 10000).apply {
                    duration = 1000
                    interpolator = LinearInterpolator()
                    repeatCount = ValueAnimator.INFINITE
                }
                TtsState.PLAYING -> null
            }
            ttsAnimator?.start()
            (drawable as? Animatable)?.start()
        }
    }

    // 使用悬浮气泡展示实际朗读文本，避免改动详情页原有布局高度。
    private fun showTtsReadingPopup(content: String) {
        dismissTtsReadingPopup()
        val popupView = layoutInflater.inflate(R.layout.popup_tts_reading, null) as TextView
        popupView.text = getString(R.string.tts_reading_content, content)
        popupView.setCopyOnLongClick(content)

        val popup = PopupWindow(
            popupView,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            false
        ).apply {
            isOutsideTouchable = true
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            elevation = 6.toDp()
            setOnDismissListener {
                if (ttsReadingPopup === this) {
                    ttsReadingPopup = null
                }
            }
        }
        popupView.setOnClickListener { popup.dismiss() }
        ttsReadingPopup = popup

        binding.songJacket.post {
            if (!isFinishing && !isDestroyed && binding.songJacket.isAttachedToWindow && ttsReadingPopup === popup) {
                popup.showAsDropDown(binding.songJacket, 0, 6.toDp().toInt())
            }
        }
    }

    private fun dismissTtsReadingPopup() {
        ttsReadingPopup?.dismiss()
        ttsReadingPopup = null
    }

    // 取消合成和播放，统一清理按钮动效。
    private fun stopTts() {
        ttsJob?.cancel()
        mediaPlayer.reset()
        dismissTtsReadingPopup()
        updateTtsState(TtsState.IDLE)
    }

    // 离开详情页时停止语音，防止后台请求完成后突然播放。
    override fun onStop() {
        stopTts()
        super.onStop()
    }

    // 释放原生播放器，避免多次打开详情页积累音频资源。
    override fun onDestroy() {
        dismissTtsReadingPopup()
        mediaPlayer.release()
        super.onDestroy()
    }


    class LevelDataFragmentAdapter(
        fragmentManager: FragmentManager,
        behavior: Int,
        private val list: List<Fragment>
    ) :
        FragmentPagerAdapter(fragmentManager, behavior) {

        var primaryFragment: Fragment? = null
            private set

        override fun setPrimaryItem(container: ViewGroup, position: Int, item: Any) {
            super.setPrimaryItem(container, position, item)
            primaryFragment = item as Fragment
        }

        override fun getItem(position: Int): Fragment {
            return list[position]
        }

        override fun getCount(): Int {
            return list.size
        }

        override fun getPageTitle(position: Int): CharSequence {
            return when (count) {
                //1个难度显示标签为宴会場
                1 -> arrayOf("宴会場")[position]
                //2个难度显示便签为宴会場1p和2p
                2 -> arrayOf("1p", "2p")[position]
                4 -> arrayOf("MAS", "EXP", "ADV", "BAS")[position]
                else -> arrayOf("Re:MAS", "MAS", "EXP", "ADV", "BAS")[position]
            }
        }

    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            android.R.id.home ->
                finish()
        }
        return true
    }

    private fun setVersionImage(view: ImageView, addVersion: String) {

        @DrawableRes var versionDrawable = 0
        with(addVersion) {
            when {
                startsWith("100") -> versionDrawable = R.drawable.maimai
                startsWith("110") -> versionDrawable = R.drawable.maimai_plus
                startsWith("120") -> versionDrawable = R.drawable.maimai_green
                startsWith("130") -> versionDrawable = R.drawable.maimai_green_plus
                startsWith("140") -> versionDrawable = R.drawable.maimai_orange
                startsWith("150") -> versionDrawable = R.drawable.maimai_orange_plus
                startsWith("160") -> versionDrawable = R.drawable.maimai_pink
                startsWith("170") -> versionDrawable = R.drawable.maimai_pink_plus
                startsWith("180") -> versionDrawable = R.drawable.maimai_murasaki
                startsWith("185") -> versionDrawable = R.drawable.maimai_murasaki_plus
                startsWith("190") -> versionDrawable = R.drawable.maimai_milk
                startsWith("195") -> versionDrawable = R.drawable.maimai_milk_plus
                startsWith("199") -> versionDrawable = R.drawable.maimai_finale
                startsWith("200") -> versionDrawable = R.drawable.maimaidx
                startsWith("205") -> versionDrawable = R.drawable.maimaidx_plus
                startsWith("210") -> versionDrawable = R.drawable.maimaidx_splash
                startsWith("215") -> versionDrawable = R.drawable.maimaidx_splash_plus
                startsWith("220") -> versionDrawable = R.drawable.maimaidx_universe
                startsWith("225") -> versionDrawable = R.drawable.maimaidx_universe_plus
                startsWith("230") -> versionDrawable = R.drawable.maimaidx_festival
                startsWith("235") -> versionDrawable = R.drawable.maimaidx_festival_plus
                startsWith("240") -> versionDrawable = R.drawable.maimaidx_buddies
                startsWith("245") -> versionDrawable = R.drawable.maimaidx_buddies_plus
                startsWith("250") -> versionDrawable = R.drawable.maimaidx_prism
                startsWith("255") -> versionDrawable = R.drawable.maimaidx_prism_plus
                startsWith("260") -> versionDrawable = R.drawable.maimaidx_circle
                // 为 CiRCLE PLUS 收录曲目显示对应的日文版本标识。
                startsWith("265") -> versionDrawable = R.drawable.maimaidx_circle_plus
                // 为 MAGiCAL 收录曲目显示对应的日文版本标识。
                startsWith("270") -> versionDrawable = R.drawable.maimaidx_magical
            }
        }
        setVersionLogo(view, versionDrawable)
        view.contentDescription = getString(R.string.song_detail_jp_version)
    }

    private fun setCnVersionImage(view: ImageView, addVersion: String) {

        @DrawableRes var versionDrawable = 0
        with(addVersion) {
            when {
                equals("舞萌DX") -> versionDrawable = R.drawable.maimaidx_cn
                equals("舞萌DX 2021") -> versionDrawable = R.drawable.maimaidx_2021
                equals("舞萌DX 2022") -> versionDrawable = R.drawable.maimaidx_2022
                equals("舞萌DX 2023") -> versionDrawable = R.drawable.maimaidx_2023
                equals("舞萌DX 2024") -> versionDrawable = R.drawable.maimaidx_2024
                equals("舞萌DX 2025") -> versionDrawable = R.drawable.maimaidx_2025
                equals("舞萌DX 2026") -> versionDrawable = R.drawable.maimaidx_2026
                equals("舞萌DX 2027") -> versionDrawable = R.drawable.maimaidx_2027
            }
        }
        setVersionLogo(view, versionDrawable)
        view.contentDescription = getString(R.string.song_detail_cn_version, addVersion)
    }

    private fun setVersionLogo(view: ImageView, @DrawableRes versionDrawable: Int) {
        view.isVisible = versionDrawable != 0
        view.setImageResource(versionDrawable)
        val logo = view.drawable ?: return

        val maxHeight = resources.getDimensionPixelSize(R.dimen.song_detail_version_logo_max_height)
        val maxWidth = resources.getDimensionPixelSize(R.dimen.song_detail_version_logo_max_width)
        view.updateLayoutParams {
            height = if (logo.intrinsicWidth > 0 && logo.intrinsicHeight > 0) {
                val heightAtMaxWidth = maxWidth.toFloat() * logo.intrinsicHeight / logo.intrinsicWidth
                heightAtMaxWidth.toInt().coerceIn(1, maxHeight)
            } else {
                maxHeight
            }
        }
    }
}

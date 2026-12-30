package com.paperpig.maimaidata.ui

import android.content.Context
import android.os.Bundle
import android.text.format.Formatter
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.TooltipCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.forEach
import androidx.core.view.isVisible
import androidx.core.view.marginBottom
import androidx.core.view.marginLeft
import androidx.core.view.marginRight
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.FragmentTransaction
import androidx.interpolator.view.animation.FastOutLinearInInterpolator
import androidx.interpolator.view.animation.LinearOutSlowInInterpolator
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.paperpig.maimaidata.BuildConfig
import com.paperpig.maimaidata.MaimaiDataApplication
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.ActivityMainBinding
import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.model.AppUpdateModel
import com.paperpig.maimaidata.network.MaimaiDataRequests
import com.paperpig.maimaidata.repository.ChartRepository
import com.paperpig.maimaidata.repository.ChartStatsRepository
import com.paperpig.maimaidata.repository.SongDataRepository
import com.paperpig.maimaidata.ui.about.AppUpdateDialog
import com.paperpig.maimaidata.ui.rating.RatingFragment
import com.paperpig.maimaidata.ui.songlist.SongListFragment
import com.paperpig.maimaidata.utils.JsonConvertToDb
import com.paperpig.maimaidata.utils.SpUtil
import com.paperpig.maimaidata.utils.toDp
import io.reactivex.disposables.Disposable
import kotlinx.coroutines.launch

class MainActivity : BaseActivity<ActivityMainBinding>() {

    private lateinit var ratingFragment: RatingFragment
    private lateinit var songListFragment: SongListFragment
    private var updateDisposable: Disposable? = null
    private var checkChartStatusDisposable: Disposable? = null
    private var isUpdateChecked = false
    private var updateDialog: AlertDialog? = null
    private var currentTabId: Int = R.id.navDXSongList
    private var isBottomBarVisible = true
    private var isImeVisible = false
    private var systemBottomInsetPx = 0
    private var accumulatedScrollDy = 0
    private val scrollThresholdPx by lazy {
        (12f * resources.displayMetrics.density).toInt()
    }

    private val tabBackCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (currentTabId != R.id.navDXSongList) {
                binding.mainBottomNaviView.selectedItemId = R.id.navDXSongList
            }
        }
    }

    override fun inflateBinding() = ActivityMainBinding.inflate(layoutInflater)

    override fun topInsetTargetView(): View = binding.toolbarLayout.toolbar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setSupportActionBar(binding.toolbarLayout.toolbar)

        checkChartStatus()

        queryMaxNotes()

        // 首次布局或行高变化后，按下载大小的实际行高对齐单行标题。
        binding.songDataUpdateStatus.songDataUpdateSize.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) centerSongDataUpdateLabel()
        }

        // 首页切换或重建后，继续显示应用级曲库更新的当前进度。
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                SongDataRepository.updateProgress.collect { renderSongDataUpdateProgress(it) }
            }
        }

        if (savedInstanceState != null) {
            currentTabId = savedInstanceState.getInt("CURRENT_TAB_ID", R.id.navDXSongList)
            supportActionBar?.title = savedInstanceState.getString("TOOLBAR_TITLE")

            supportFragmentManager.getFragment(
                savedInstanceState, SongListFragment.TAG
            )?.apply {
                songListFragment = this as SongListFragment
            }

            supportFragmentManager.getFragment(
                savedInstanceState, RatingFragment.TAG
            )?.apply {
                ratingFragment = this as RatingFragment
            }
        } else {
            showFragment(R.id.navDXSongList, animate = false)
        }

        tabBackCallback.isEnabled = currentTabId != R.id.navDXSongList
        onBackPressedDispatcher.addCallback(this, tabBackCallback)

        setupBottomNavigation()
    }

    override fun onApplyCustomEdgeToEdgeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.mainContentContainer) { _, insets ->
            val navBars = insets.getInsets(
                WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val imeNowVisible = ime.bottom > 0
            val imeVisibilityChanged = isImeVisible != imeNowVisible

            // 横屏时让胶囊避开侧边刘海和系统导航区。
            binding.songDataUpdateStatus.root.apply {
                val left = navBars.left + 16.toDp().toInt()
                val right = navBars.right + 16.toDp().toInt()
                if (marginLeft != left || marginRight != right) {
                    updateLayoutParams<FrameLayout.LayoutParams> {
                        leftMargin = left
                        rightMargin = right
                    }
                }
            }

            if (systemBottomInsetPx != navBars.bottom) {
                systemBottomInsetPx = navBars.bottom
                dispatchBottomPaddingToFragments()
            }

            if (imeVisibilityChanged || imeNowVisible) {
                isImeVisible = imeNowVisible
                binding.fragmentContent.updatePadding(bottom = ime.bottom)
                binding.bottomNavContainer.visibility =
                    if (imeNowVisible) View.GONE else View.VISIBLE
                if (!imeNowVisible) {
                    binding.bottomNavContainer.translationY =
                        if (isBottomBarVisible) 0f else binding.bottomNavContainer.height.toFloat()
                }
            }
            positionSongDataUpdate()
            if (imeVisibilityChanged) renderSongDataUpdateProgress(SongDataRepository.updateProgress.value)
            insets
        }

        binding.bottomNavContainer.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if ((bottom - top) != (oldBottom - oldTop)) {
                dispatchBottomPaddingToFragments()
                positionSongDataUpdate()
            }
        }
    }

    fun getSystemBottomInsetPx(): Int = systemBottomInsetPx

    fun getBottomContentPaddingPx(): Int {
        val extraGap = (8f * resources.displayMetrics.density).toInt()
        val navHeight = binding.bottomNavContainer.height
        return if (navHeight > 0) {
            navHeight + extraGap
        } else {
            (56f * resources.displayMetrics.density).toInt() + systemBottomInsetPx
        }
    }

    private fun dispatchBottomPaddingToFragments() {
        val contentPadding = getBottomContentPaddingPx()
        if (::songListFragment.isInitialized && songListFragment.isAdded) {
            songListFragment.updateBottomPadding(contentPadding, systemBottomInsetPx)
        }
        if (::ratingFragment.isInitialized && ratingFragment.isAdded) {
            ratingFragment.updateBottomPadding(contentPadding)
        }
    }

    private fun setupBottomNavigation() {
        val navView = binding.mainBottomNaviView
        // 覆盖 Material3 BottomNavigationMenuView 默认 80dp 最小高度，保持紧凑纯图标栏
        navView.getChildAt(0)?.minimumHeight =
            (48f * resources.displayMetrics.density).toInt()

        // 禁用长按默认 Tooltip，避免弹出冗余黑色文字气泡
        navView.menu.forEach { menuItem ->
            navView.findViewById<View>(menuItem.itemId)?.let { itemView ->
                TooltipCompat.setTooltipText(itemView, null)
            }
        }

        navView.setOnItemSelectedListener { item ->
            if (item.itemId == currentTabId) {
                return@setOnItemSelectedListener true
            }
            navView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            hideCurrentKeyboard()
            animateNavIcon(item.itemId)
            showFragment(item.itemId, animate = true)
            true
        }

        navView.setOnItemReselectedListener { item ->
            navView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            animateNavIcon(item.itemId)
            when (item.itemId) {
                R.id.navDXSongList -> {
                    if (::songListFragment.isInitialized) {
                        songListFragment.onTabReselected()
                    }
                }

                R.id.navDxTarget -> {
                    if (::ratingFragment.isInitialized) {
                        ratingFragment.onTabReselected()
                    }
                }
            }
        }
    }

    private fun animateNavIcon(itemId: Int) {
        val itemView = binding.mainBottomNaviView.findViewById<View>(itemId) ?: return
        val iconView =
            itemView.findViewById<View>(com.google.android.material.R.id.navigation_bar_item_icon_view)
                ?: itemView
        iconView.animate().cancel()
        iconView.scaleX = 0.86f
        iconView.scaleY = 0.86f
        iconView.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(220L)
            .setInterpolator(OvershootInterpolator(2.0f))
            .start()
    }

    private fun hideCurrentKeyboard() {
        val focusView = currentFocus ?: binding.root
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(focusView.windowToken, 0)
        currentFocus?.clearFocus()
    }

    /**
     * 根据页面垂直滚动增量自动隐藏/显示底栏
     * @param dy 本次垂直滚动像素（> 0 表示页面内容向上走/用户向下浏览）
     * @param canScrollUp 内容是否还可以继续向上滚动（false 表示已触顶）
     */
    fun onContentScrolled(dy: Int, canScrollUp: Boolean) {
        if (isImeVisible) return
        if (!canScrollUp) {
            accumulatedScrollDy = 0
            setBottomBarVisible(true)
            return
        }
        if (dy == 0) return

        // 方向切换时清零累计值，防止来回晃动抖动
        if ((dy > 0 && accumulatedScrollDy < 0) || (dy < 0 && accumulatedScrollDy > 0)) {
            accumulatedScrollDy = 0
        }
        accumulatedScrollDy += dy

        if (accumulatedScrollDy > scrollThresholdPx && isBottomBarVisible) {
            accumulatedScrollDy = 0
            setBottomBarVisible(false)
        } else if (accumulatedScrollDy < -scrollThresholdPx && !isBottomBarVisible) {
            accumulatedScrollDy = 0
            setBottomBarVisible(true)
        }
    }

    fun setBottomBarVisible(visible: Boolean) {
        if (isBottomBarVisible == visible) return
        isBottomBarVisible = visible
        accumulatedScrollDy = 0

        val container = binding.bottomNavContainer
        container.animate().cancel()
        if (visible) {
            container.animate()
                .translationY(0f)
                .setDuration(220L)
                .setInterpolator(LinearOutSlowInInterpolator())
                .setUpdateListener { positionSongDataUpdate() }
                .start()
        } else {
            val hideAction = {
                val targetY = container.height.toFloat()
                if (targetY > 0f) {
                    container.animate()
                        .translationY(targetY)
                        .setDuration(180L)
                        .setInterpolator(FastOutLinearInInterpolator())
                        .setUpdateListener { positionSongDataUpdate() }
                        .start()
                }
            }
            if (container.height > 0) {
                hideAction()
            } else {
                container.post(hideAction)
            }
        }
    }


    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("CURRENT_TAB_ID", currentTabId)
        outState.putString("TOOLBAR_TITLE", supportActionBar?.title.toString())
        if (::songListFragment.isInitialized) supportFragmentManager.putFragment(
            outState, SongListFragment.TAG, songListFragment
        )
        if (::ratingFragment.isInitialized) supportFragmentManager.putFragment(
            outState, RatingFragment.TAG, ratingFragment
        )
    }

    override fun onResume() {
        super.onResume()
        if (!isUpdateChecked) {
            updateDisposable?.dispose()
            checkUpdate()
        }
    }

    // 页面销毁时取消检查和弹窗；已经开始的曲库更新由应用级任务继续执行。
    override fun onDestroy() {
        updateDisposable?.dispose()
        checkChartStatusDisposable?.dispose()
        updateDialog?.dismiss()
        super.onDestroy()
    }

    /** 自动检查时跳过指定的应用版本，同时保留曲库更新入口。 */
    private fun checkUpdate() {
        updateDisposable = MaimaiDataRequests.fetchUpdateInfo().subscribe({ update ->
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) || isFinishing) return@subscribe
            isUpdateChecked = true
            val version = update.version.orEmpty().trim()
            if (update.hasAppUpdate(BuildConfig.VERSION_NAME) && !SpUtil.isAppVersionIgnored(version)) {
                updateDialog = AppUpdateDialog.show(this, update).apply {
                    // 用户选择忽略后，当前启动也可以继续检查曲库更新。
                    setOnDismissListener {
                        if (SpUtil.isAppVersionIgnored(version) && !isFinishing &&
                            lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                        ) {
                            showDataUpdateDialog(update)
                        }
                    }
                }
            } else {
                showDataUpdateDialog(update)
            }
        }, {
            it.printStackTrace()
        })
    }

    /** 让用户确认下载新版曲库，确认后即可继续使用应用。 */
    private fun showDataUpdateDialog(update: AppUpdateModel) {
        val url = update.dataUrl5?.takeIf { it.isNotBlank() } ?: return
        val version = update.dataVersion5?.takeIf { it.isNotBlank() } ?: return
        val installedVersion = SpUtil.getDataVersion()
        if (installedVersion >= version) return

        updateDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.maimai_data_data_update_title)
            .setMessage(getString(R.string.maimai_data_data_update_info, installedVersion, version))
            .setPositiveButton(R.string.maimai_data_update_download) { _, _ ->
                val appContext = applicationContext
                SongDataRepository.updateInBackground(appContext, url, version) { success ->
                    val message = if (success) R.string.maimai_data_data_update_success
                    else R.string.maimai_data_download_error
                    Toast.makeText(appContext, message, Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    /** 让胶囊跟随底栏移动，底栏收起后仍留在系统导航区上方。 */
    private fun positionSongDataUpdate() = with(binding) {
        val capsule = songDataUpdateStatus.root
        val bottomArea = maxOf(bottomNavContainer.height, systemBottomInsetPx)
        val bottomMargin = bottomArea + 12.toDp().toInt()
        if (capsule.marginBottom != bottomMargin) {
            capsule.updateLayoutParams<FrameLayout.LayoutParams> { this.bottomMargin = bottomMargin }
        }
        capsule.translationY = bottomNavContainer.translationY
            .coerceIn(0f, (bottomArea - systemBottomInsetPx).toFloat())
    }

    /** 在底部胶囊里展示更新阶段和下载进度，键盘打开时暂时收起。 */
    private fun renderSongDataUpdateProgress(progress: SongDataRepository.UpdateProgress?) {
        with(binding.songDataUpdateStatus) {
            root.isVisible = progress != null && !isImeVisible
            if (progress == null || isImeVisible) return

            val download = progress as? SongDataRepository.UpdateProgress.Downloading
            val percent = download?.percent
            val indeterminate = percent == null
            if (songDataUpdateIndicator.isIndeterminate != indeterminate) {
                // Material 进度指示器需要先隐藏，才能切回不定进度模式。
                songDataUpdateIndicator.visibility = View.INVISIBLE
                songDataUpdateIndicator.isIndeterminate = indeterminate
                songDataUpdateIndicator.visibility = View.VISIBLE
            }
            if (percent != null && songDataUpdateIndicator.progress != percent) {
                songDataUpdateIndicator.setProgressCompat(percent, true)
            }

            val status = if (download == null) getString(R.string.maimai_data_update_applying)
            else getString(R.string.maimai_data_update_downloading)
            // 将文件大小放在状态下方，百分比继续单独显示在右侧。
            val size = download?.let {
                val downloaded = Formatter.formatShortFileSize(this@MainActivity, it.downloadedBytes)
                val total = it.totalBytes?.let { bytes -> Formatter.formatShortFileSize(this@MainActivity, bytes) }
                if (total != null) getString(R.string.maimai_data_update_file_size, downloaded, total)
                else getString(R.string.maimai_data_update_downloaded_size, downloaded)
            }
            val value = percent?.let { getString(R.string.maimai_data_update_percent, it) }
            if (songDataUpdateLabel.text != status) songDataUpdateLabel.text = status
            // 保留下载大小的文字高度，避免切换到曲库入库状态时胶囊缩矮。
            if (size != null && songDataUpdateSize.text != size) songDataUpdateSize.text = size
            songDataUpdateSize.visibility = if (size == null) View.INVISIBLE else View.VISIBLE
            centerSongDataUpdateLabel()
            if (songDataUpdateValue.text != value.orEmpty()) songDataUpdateValue.text = value
            songDataUpdateValue.isVisible = value != null
            val description = listOfNotNull(status, size, value).joinToString("，")
            if (root.contentDescription != description) root.contentDescription = description
        }
    }

    /** 下载大小隐藏时，让标题居中对齐整块文字区域。 */
    private fun centerSongDataUpdateLabel() = with(binding.songDataUpdateStatus) {
        songDataUpdateLabel.translationY = if (songDataUpdateSize.isVisible) {
            0f
        } else {
            songDataUpdateSize.height / 2f
        }
    }

    /**
     * 查询最大notes数量
     */
    private fun queryMaxNotes() {
        ChartRepository.getInstance(AppDataBase.getInstance().chartDao()).getMaxNotes()
            .observe(this) {
                MaimaiDataApplication.instance.maxNotesStats = it
            }
    }

    /**
     * 检查水鱼谱面数据
     */
    private fun checkChartStatus() {
        //每五天更新数据
        val lastUpdateTime = SpUtil.getLastUpdateChartStats()
        val currentTime = System.currentTimeMillis()
        val fiveDaysMillis = 5 * 24 * 60 * 60 * 1000L
        if ((currentTime - lastUpdateTime) >= fiveDaysMillis) {
            checkChartStatusDisposable = MaimaiDataRequests.getChartStatus().subscribe(
                { t ->
                    lifecycleScope.launch {
                        val convertChatStats = JsonConvertToDb.convertChatStats(t)
                        val result = ChartStatsRepository.getInstance(
                            AppDataBase.getInstance().chartStatsDao()
                        ).replaceAllChartStats(convertChatStats)
                        if (result) {
                            SpUtil.saveLastUpdateChartStats(currentTime)
                        }
                    }
                }, {
                    it.printStackTrace()
                    Toast.makeText(this, "谱面状态数据下载失败", Toast.LENGTH_LONG).show()
                })
        }
    }

    private fun showFragment(tabId: Int, animate: Boolean = true) {
        currentTabId = tabId
        tabBackCallback.isEnabled = tabId != R.id.navDXSongList
        setBottomBarVisible(true)
        invalidateMenu()
        val ft = supportFragmentManager.beginTransaction()
        if (animate) {
            ft.setCustomAnimations(R.anim.nav_fade_in, R.anim.nav_fade_out)
        }
        hideAllFragment(ft)
        when (tabId) {

            R.id.navDxTarget -> {
                supportActionBar?.setTitle(R.string.dx_rating_correlation)
                if (!::ratingFragment.isInitialized) {
                    ratingFragment = RatingFragment.newInstance()
                    ft.add(R.id.fragment_content, ratingFragment, RatingFragment.TAG)
                } else {
                    ft.show(ratingFragment)
                }
            }

            R.id.navDXSongList -> {
                supportActionBar?.setTitle(R.string.dx_song_list)
                if (!::songListFragment.isInitialized) {
                    songListFragment = SongListFragment.newInstance()
                    ft.add(R.id.fragment_content, songListFragment, SongListFragment.TAG)
                } else {
                    ft.show(songListFragment)
                }

            }
        }
        ft.commit()
    }

    private fun hideAllFragment(ft: FragmentTransaction) {
        ft.apply {
            if (::ratingFragment.isInitialized) {
                hide(ratingFragment)
            }
            if (::songListFragment.isInitialized) {
                hide(songListFragment)
            }
        }
    }
}

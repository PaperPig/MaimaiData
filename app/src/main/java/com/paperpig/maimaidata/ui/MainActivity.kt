package com.paperpig.maimaidata.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.widget.TooltipCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.forEach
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
import com.paperpig.maimaidata.BuildConfig
import com.paperpig.maimaidata.MaimaiDataApplication
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.ActivityMainBinding
import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.network.MaimaiDataRequests
import com.paperpig.maimaidata.repository.ChartRepository
import com.paperpig.maimaidata.repository.ChartStatsRepository
import com.paperpig.maimaidata.repository.SongDataRepository
import com.paperpig.maimaidata.shared.update.AppUpdateChecker
import com.paperpig.maimaidata.shared.update.AppUpdateInfo
import com.paperpig.maimaidata.shared.update.MainUpdateOverlay
import com.paperpig.maimaidata.shared.update.SongDataUpdateInfo
import com.paperpig.maimaidata.shared.update.SongDataUpdateProgress
import com.paperpig.maimaidata.shared.update.StartupUpdatePrompt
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
    private var pendingAppUpdate by mutableStateOf<AppUpdateInfo?>(null)
    private var followUpDataUpdate: SongDataUpdateInfo? = null
    private var pendingDataUpdate by mutableStateOf<SongDataUpdateInfo?>(null)
    private var songDataUpdateProgress by mutableStateOf<SongDataUpdateProgress?>(null)
    private var currentTabId: Int = R.id.navDXSongList
    private var isBottomBarVisible = true
    private var isImeVisible by mutableStateOf(false)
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

        binding.songDataUpdateOverlay.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                MainUpdateOverlay(
                    progress = songDataUpdateProgress,
                    isImeVisible = isImeVisible,
                    pendingAppUpdate = pendingAppUpdate,
                    pendingDataUpdate = pendingDataUpdate,
                    onDownloadAppUpdate = ::openUpdateUrl,
                    onIgnoreAppUpdate = ::handleIgnoreAppUpdate,
                    onDismissAppUpdate = {
                        pendingAppUpdate = null
                        followUpDataUpdate = null
                    },
                    onConfirmDataUpdate = ::startSongDataUpdate,
                    onDismissDataUpdate = { pendingDataUpdate = null }
                )
            }
        }

        // 首页切换或重建后，继续显示应用级曲库更新的当前进度。
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                SongDataRepository.updateProgress.collect { songDataUpdateProgress = it }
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
            binding.songDataUpdateOverlay.apply {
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
        pendingAppUpdate = null
        followUpDataUpdate = null
        pendingDataUpdate = null
        super.onDestroy()
    }

    /** 自动检查时跳过指定的应用版本，同时保留曲库更新入口。 */
    private fun checkUpdate() {
        updateDisposable = MaimaiDataRequests.fetchUpdateInfo().subscribe({ update ->
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) || isFinishing) return@subscribe
            isUpdateChecked = true
            when (
                val prompt = AppUpdateChecker.resolveStartupPrompt(
                    installedAppVersion = BuildConfig.VERSION_NAME,
                    latestAppVersion = update.version,
                    latestAppUrl = update.url,
                    appReleaseNotes = update.info,
                    isAppVersionIgnored = SpUtil::isAppVersionIgnored,
                    installedDataVersion = SpUtil.getDataVersion(),
                    latestDataVersion = update.dataVersion5,
                    latestDataUrl = update.dataUrl5
                )
            ) {
                is StartupUpdatePrompt.AppUpdate -> {
                    pendingAppUpdate = prompt.appUpdate
                    followUpDataUpdate = prompt.followUpDataUpdate
                }

                is StartupUpdatePrompt.DataUpdate -> {
                    followUpDataUpdate = null
                    pendingDataUpdate = prompt.dataUpdate
                }

                StartupUpdatePrompt.None -> {
                    followUpDataUpdate = null
                }
            }
        }, {
            it.printStackTrace()
        })
    }

    private fun openUpdateUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url.trim())))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.open_browser_failed, Toast.LENGTH_SHORT).show()
        }
    }

    /** 用户选择忽略当前应用版本后，继续提示待处理的曲库更新。 */
    private fun handleIgnoreAppUpdate(version: String) {
        SpUtil.ignoreAppVersion(version)
        val nextDataUpdate = followUpDataUpdate
        followUpDataUpdate = null
        if (nextDataUpdate != null && !isFinishing &&
            lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            pendingDataUpdate = nextDataUpdate
        }
    }

    /** 让用户确认下载新版曲库，确认后即可继续使用应用。 */
    private fun startSongDataUpdate(dataUpdate: SongDataUpdateInfo) {
        val appContext = applicationContext
        SongDataRepository.updateInBackground(
            appContext,
            dataUpdate.downloadUrl,
            dataUpdate.latestVersion
        ) { success ->
            val message = if (success) R.string.maimai_data_data_update_success
            else R.string.maimai_data_download_error
            Toast.makeText(appContext, message, Toast.LENGTH_SHORT).show()
        }
    }

    /** 让胶囊跟随底栏移动，底栏收起后仍留在系统导航区上方；预留 4dp 给 Compose 阴影防裁剪。 */
    private fun positionSongDataUpdate() = with(binding) {
        val capsule = songDataUpdateOverlay
        val bottomArea = maxOf(bottomNavContainer.height, systemBottomInsetPx)
        val bottomMargin = bottomArea + 8.toDp().toInt()
        if (capsule.marginBottom != bottomMargin) {
            capsule.updateLayoutParams<FrameLayout.LayoutParams> { this.bottomMargin = bottomMargin }
        }
        capsule.translationY = bottomNavContainer.translationY
            .coerceIn(0f, (bottomArea - systemBottomInsetPx).toFloat())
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

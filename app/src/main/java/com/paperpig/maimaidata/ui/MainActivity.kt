package com.paperpig.maimaidata.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import android.view.HapticFeedbackConstants
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LiveData
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.map
import androidx.lifecycle.repeatOnLifecycle
import com.paperpig.maimaidata.BuildConfig
import com.paperpig.maimaidata.MaimaiDataApplication
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.crawler.CrawlerCaller
import com.paperpig.maimaidata.crawler.WechatCrawlerListener
import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.model.SongListEntry
import com.paperpig.maimaidata.model.toSharedModel
import com.paperpig.maimaidata.network.MaimaiDataRequests
import com.paperpig.maimaidata.network.server.HttpServerService
import com.paperpig.maimaidata.network.vpn.core.LocalVpnService
import com.paperpig.maimaidata.repository.ChartRepository
import com.paperpig.maimaidata.repository.ChartStatsRepository
import com.paperpig.maimaidata.repository.PlayerProfileRepository
import com.paperpig.maimaidata.repository.SongDataRepository
import com.paperpig.maimaidata.repository.SongWithChartRepository
import com.paperpig.maimaidata.shared.account.LxnsAccountMessage
import com.paperpig.maimaidata.shared.account.LxnsAccountRules
import com.paperpig.maimaidata.shared.account.LxnsBindCoordinator
import com.paperpig.maimaidata.shared.account.LxnsBindSavedState
import com.paperpig.maimaidata.shared.main.MainBackAction
import com.paperpig.maimaidata.shared.main.MainBottomBarScrollController
import com.paperpig.maimaidata.shared.main.MainShellRules
import com.paperpig.maimaidata.shared.main.MainShellScreen
import com.paperpig.maimaidata.shared.main.MainTab
import com.paperpig.maimaidata.shared.profile.PlayerProfile as SharedPlayerProfile
import com.paperpig.maimaidata.shared.proxy.ProxyStartValidation
import com.paperpig.maimaidata.shared.proxy.SharedProberUploadTarget
import com.paperpig.maimaidata.shared.proxy.WechatProxyCoordinator
import com.paperpig.maimaidata.shared.proxy.WechatProxyPreferencesStore
import com.paperpig.maimaidata.shared.proxy.WechatProxyRules
import com.paperpig.maimaidata.shared.rating.RatingAccountsSummary
import com.paperpig.maimaidata.shared.rating.RatingTabScreen
import com.paperpig.maimaidata.shared.songlist.SongListItem
import com.paperpig.maimaidata.shared.songlist.SongListRules
import com.paperpig.maimaidata.shared.songlist.SongListScreen
import com.paperpig.maimaidata.shared.songlist.SongListState
import com.paperpig.maimaidata.shared.songlist.SongSearchCatalog
import com.paperpig.maimaidata.shared.songlist.SongSearchRequest
import com.paperpig.maimaidata.shared.songlist.SongSearchRules
import com.paperpig.maimaidata.shared.songlist.SongSearchState
import com.paperpig.maimaidata.shared.songlist.SongSortOption
import com.paperpig.maimaidata.shared.ui.LocalMaimaiImageRenderer
import com.paperpig.maimaidata.shared.update.AppUpdateChecker
import com.paperpig.maimaidata.shared.update.AppUpdateInfo
import com.paperpig.maimaidata.shared.update.SongDataUpdateInfo
import com.paperpig.maimaidata.shared.update.SongDataUpdateProgress
import com.paperpig.maimaidata.shared.update.StartupUpdatePrompt
import com.paperpig.maimaidata.ui.about.SettingsActivity
import com.paperpig.maimaidata.ui.checklist.LevelCheckActivity
import com.paperpig.maimaidata.ui.checklist.VersionCheckActivity
import com.paperpig.maimaidata.ui.compose.AndroidMaimaiDxBackground
import com.paperpig.maimaidata.ui.compose.AndroidMaimaiImageRenderer
import com.paperpig.maimaidata.ui.finaletodx.FinaleToDxActivity
import com.paperpig.maimaidata.ui.maimaidxprober.AndroidLxnsAccountClient
import com.paperpig.maimaidata.ui.maimaidxprober.AndroidLxnsAccountStore
import com.paperpig.maimaidata.ui.maimaidxprober.FriendManageActivity
import com.paperpig.maimaidata.ui.maimaidxprober.LoginActivity
import com.paperpig.maimaidata.ui.maimaidxprober.ProberActivity
import com.paperpig.maimaidata.ui.rating.BreakDistributionActivity
import com.paperpig.maimaidata.ui.rating.RatingCalculatorActivity
import com.paperpig.maimaidata.ui.songdetail.SongDetailActivity
import com.paperpig.maimaidata.ui.songlist.toSongListItem
import com.paperpig.maimaidata.utils.FriendStore
import com.paperpig.maimaidata.utils.JsonConvertToDb
import com.paperpig.maimaidata.utils.SpUtil
import com.paperpig.maimaidata.utils.enableAppEdgeToEdge
import com.paperpig.maimaidata.widgets.ProberUploadTarget
import com.paperpig.maimaidata.widgets.Settings
import io.reactivex.disposables.Disposable
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.random.Random

// 对齐 Android ViewPropertyAnimator 默认 AccelerateDecelerateInterpolator
private val AccelerateDecelerateEasing = Easing { fraction ->
    ((cos((fraction + 1.0) * PI) / 2.0) + 0.5).toFloat()
}

class MainActivity : AppCompatActivity(), WechatCrawlerListener,
    LocalVpnService.onStatusChangedListener {

    private val songRepository by lazy {
        SongWithChartRepository.getInstance(AppDataBase.getInstance().songWithChartDao())
    }
    private val profileRepository by lazy { PlayerProfileRepository.getInstance() }
    private val httpServiceIntent by lazy {
        Intent(this, HttpServerService::class.java)
    }

    private lateinit var bottomBarScrollController: MainBottomBarScrollController
    private lateinit var lxnsBindCoordinator: LxnsBindCoordinator
    private lateinit var wechatProxyCoordinator: WechatProxyCoordinator
    private lateinit var songListState: SongListState
    private lateinit var searchState: SongSearchState

    private var selectedTab by mutableStateOf(MainTab.SONG_LIST)
    private var isBottomBarVisible by mutableStateOf(true)
    private var isImeVisible = false
    private var ratingBottomPaddingPx by mutableIntStateOf(0)
    private var ratingScrollToTopTick by mutableIntStateOf(0)

    private var entriesById: Map<Int, SongListEntry> = emptyMap()
    private var baseSongItems: List<SongListItem> = emptyList()
    private var activeSongQuery: LiveData<List<SongListEntry>>? = null
    private var hasExplicitSearchSort by mutableStateOf(false)
    private var prioritizeNewSongs by mutableStateOf(false)
    private var lastToggleTime = 0L
    private var prioritizePulseTick by mutableIntStateOf(0)
    private var switchLayoutPulseTick by mutableIntStateOf(0)
    private var fadeRefreshTick by mutableIntStateOf(0)
    private var fadeRefreshScrollToTop = false

    private var currentPlayerProfile by mutableStateOf<SharedPlayerProfile?>(null)
    private var accountsSummary by mutableStateOf(RatingAccountsSummary())

    private var updateDisposable: Disposable? = null
    private var checkChartStatusDisposable: Disposable? = null
    private var isUpdateChecked = false
    private var pendingAppUpdate by mutableStateOf<AppUpdateInfo?>(null)
    private var followUpDataUpdate: SongDataUpdateInfo? = null
    private var pendingDataUpdate by mutableStateOf<SongDataUpdateInfo?>(null)
    private var songDataUpdateProgress by mutableStateOf<SongDataUpdateProgress?>(null)

    private val vpnActivityResultLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            startProxyServices()
        } else {
            wechatProxyCoordinator.showVpnAuthFailedDialog()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableAppEdgeToEdge(
            lightNavigationBar = true,
            lightStatusBar = false
        )

        val scrollThresholdPx = (12f * resources.displayMetrics.density).toInt()
        bottomBarScrollController = MainBottomBarScrollController(scrollThresholdPx)
        songListState = SongListState(SpUtil.isSongListCompact())
        searchState = SongSearchState(SpUtil.getSearchHistory())
        prioritizeNewSongs = SpUtil.isPrioritizeNewSongs()

        val savedLxnsState = restoreState(savedInstanceState)
        lxnsBindCoordinator = LxnsBindCoordinator(
            store = AndroidLxnsAccountStore(),
            client = AndroidLxnsAccountClient(),
            initialSavedState = savedLxnsState
        )
        wechatProxyCoordinator = WechatProxyCoordinator(
            preferencesStore = AndroidWechatProxyPreferencesStore(),
            isSupported = true
        )

        checkChartStatus()
        queryMaxNotes()
        setupSongDataObservation()

        profileRepository.getProfileLiveData().observe(this) { profile ->
            currentPlayerProfile = profile?.toSharedModel()
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                SongDataRepository.updateProgress.collect { songDataUpdateProgress = it }
            }
        }

        CrawlerCaller.setOnWechatCrawlerListener(this)
        LocalVpnService.addOnStatusChangedListener(this)

        setContent {
            val bindState by lxnsBindCoordinator.uiState.collectAsState()
            val proxyState by wechatProxyCoordinator.uiState.collectAsState()
            val songListAlpha = remember { Animatable(1f) }
            var handledFadeTick by remember { mutableIntStateOf(fadeRefreshTick) }
            LaunchedEffect(fadeRefreshTick) {
                if (fadeRefreshTick > handledFadeTick) {
                    handledFadeTick = fadeRefreshTick
                    val shouldScroll = fadeRefreshScrollToTop
                    songListAlpha.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 120, easing = AccelerateDecelerateEasing)
                    )
                    applySongList(scrollToTop = shouldScroll)
                    withFrameNanos { }
                    songListAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 160, easing = AccelerateDecelerateEasing)
                    )
                }
            }
            val backAction = MainShellRules.resolveBackAction(
                selectedTab = selectedTab,
                isSearchVisible = searchState.visible
            )

            BackHandler(enabled = backAction != MainBackAction.EXIT) {
                when (backAction) {
                    MainBackAction.CLOSE_SEARCH -> {
                        setSearchPanelVisible(false)
                        hideCurrentKeyboard()
                    }

                    MainBackAction.SWITCH_TO_SONG_LIST -> {
                        selectTab(MainTab.SONG_LIST)
                    }

                    MainBackAction.EXIT -> Unit
                }
            }

            CompositionLocalProvider(LocalMaimaiImageRenderer provides AndroidMaimaiImageRenderer) {
                MainShellScreen(
                    selectedTab = selectedTab,
                    isBottomBarVisible = isBottomBarVisible,
                    hasExplicitSearchSort = hasExplicitSearchSort,
                    prioritizeNewSongs = prioritizeNewSongs,
                    isCompactSongList = songListState.compact,
                    prioritizePulseTick = prioritizePulseTick,
                    switchLayoutPulseTick = switchLayoutPulseTick,
                    songDataUpdateProgress = songDataUpdateProgress,
                    pendingAppUpdate = pendingAppUpdate,
                    pendingDataUpdate = pendingDataUpdate,
                    onSelectTab = ::selectTab,
                    onReselectTab = ::onTabReselected,
                    onTabHapticFeedback = {
                        window.decorView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    },
                    onTogglePrioritizeNewSongs = ::togglePrioritizeNewSongs,
                    onToggleSongListLayout = ::toggleLayoutMode,
                    onToggleSearchPanel = {
                        setSearchPanelVisible(!searchState.visible)
                        hideCurrentKeyboard()
                    },
                    onOpenSettings = {
                        startActivity(Intent(this, SettingsActivity::class.java))
                    },
                    onDownloadAppUpdate = ::openUpdateUrl,
                    onIgnoreAppUpdate = ::handleIgnoreAppUpdate,
                    onDismissAppUpdate = {
                        pendingAppUpdate = null
                        followUpDataUpdate = null
                    },
                    onConfirmDataUpdate = ::startSongDataUpdate,
                    onDismissDataUpdate = { pendingDataUpdate = null },
                    onBottomInsetsChanged = { contentPaddingPx, systemBottomInsetPx ->
                        songListState.bottomPaddingPx = contentPaddingPx
                        searchState.bottomInsetPx = systemBottomInsetPx
                        ratingBottomPaddingPx = contentPaddingPx
                    },
                    onImeVisibilityChanged = { visible ->
                        isImeVisible = visible
                    },
                    songListContent = { listState ->
                        Box(modifier = Modifier.fillMaxSize()) {
                            AndroidMaimaiDxBackground(
                                active = selectedTab == MainTab.SONG_LIST,
                                modifier = Modifier.fillMaxSize()
                            )
                            SongListScreen(
                                state = songListState,
                                searchState = searchState,
                                listState = listState,
                                onSearch = ::performSearch,
                                onClearSearchHistory = ::clearSearchHistory,
                                onSongClick = ::openSongDetail,
                                onSongLongClick = ::copySongTitle,
                                onContentScrolled = { dy, canScrollUp ->
                                    if (selectedTab == MainTab.SONG_LIST && !searchState.visible) {
                                        handleContentScrolled(dy, canScrollUp)
                                    }
                                },
                                onScrolledToTopIdle = {
                                    if (selectedTab == MainTab.SONG_LIST && !searchState.visible) {
                                        updateBottomBarVisible(true)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { alpha = songListAlpha.value }
                            )
                        }
                    },
                    ratingContent = { scrollState ->
                        RatingTabScreen(
                            playerProfile = currentPlayerProfile,
                            accountsSummary = accountsSummary,
                            lxnsBindState = bindState,
                            proxyState = proxyState,
                            bottomPaddingPx = ratingBottomPaddingPx,
                            scrollToTopTick = ratingScrollToTopTick,
                            scrollState = scrollState,
                            onContentScrolled = { dy, canScrollUp ->
                                if (selectedTab == MainTab.RATING) {
                                    handleContentScrolled(dy, canScrollUp)
                                }
                            },
                            onDivingFishLoginClick = {
                                startActivity(Intent(this, LoginActivity::class.java))
                            },
                            onDivingFishQueryClick = {
                                startActivity(Intent(this, ProberActivity::class.java))
                            },
                            onLxnsBindClick = {
                                lxnsBindCoordinator.open()
                            },
                            onLxnsQueryClick = {
                                ProberActivity.actionStart(this, ProberActivity.SOURCE_LXNS)
                            },
                            onFriendsManageClick = {
                                startActivity(Intent(this, FriendManageActivity::class.java))
                            },
                            onVersionCheckClick = {
                                startActivity(Intent(this, VersionCheckActivity::class.java))
                            },
                            onLevelCheckClick = {
                                startActivity(Intent(this, LevelCheckActivity::class.java))
                            },
                            onFinaleToDxClick = {
                                startActivity(Intent(this, FinaleToDxActivity::class.java))
                            },
                            onRatingCalcClick = {
                                startActivity(Intent(this, RatingCalculatorActivity::class.java))
                            },
                            onBreakDistributionClick = {
                                startActivity(Intent(this, BreakDistributionActivity::class.java))
                            },
                            onLxnsTokenInputChange = lxnsBindCoordinator::onTokenInputChange,
                            onLxnsToggleTokenVisibility = lxnsBindCoordinator::toggleTokenVisibility,
                            onLxnsSubmitBind = {
                                lxnsBindCoordinator.submitBind(
                                    scope = lifecycleScope,
                                    onBound = ::refreshAccountStates,
                                    onMessage = ::showLxnsMessage
                                )
                            },
                            onLxnsUnbind = {
                                lxnsBindCoordinator.unbind(
                                    onUnbound = ::refreshAccountStates,
                                    onMessage = ::showLxnsMessage
                                )
                            },
                            onLxnsDismiss = lxnsBindCoordinator::dismiss,
                            onProxySelectTarget = wechatProxyCoordinator::selectUploadTarget,
                            onProxyToggleDifficultyExpanded = wechatProxyCoordinator::toggleDifficultyExpanded,
                            onProxyToggleDifficulty = wechatProxyCoordinator::toggleDifficulty,
                            onProxyToggleClick = ::onProxyToggleClicked,
                            onProxyOpenLogSheet = wechatProxyCoordinator::openLogSheet,
                            onProxyDismissLogSheet = wechatProxyCoordinator::dismissLogSheet,
                            onProxyOpenHelpDialog = wechatProxyCoordinator::openHelpDialog,
                            onProxyDismissHelpDialog = wechatProxyCoordinator::dismissHelpDialog,
                            onVpnOpenSettings = ::openVpnSettings,
                            onVpnDismissAuthFailedDialog = wechatProxyCoordinator::dismissVpnAuthFailedDialog
                        )
                    }
                )
            }
        }
    }

    private fun restoreState(savedInstanceState: Bundle?): LxnsBindSavedState? {
        if (savedInstanceState == null) return null

        val tabName = savedInstanceState.getString(KEY_SELECTED_TAB)
        selectedTab = MainTab.entries.firstOrNull { it.name == tabName } ?: MainTab.SONG_LIST

        searchState.visible = savedInstanceState.getBoolean(KEY_SEARCH_VISIBLE, false)
        searchState.query = savedInstanceState.getString(KEY_SEARCH_QUERY, "")
        searchState.selectedGenres = savedInstanceState.getStringArrayList(KEY_SEARCH_GENRES)
            ?.toSet().orEmpty()
        searchState.selectedVersions = savedInstanceState.getStringArrayList(KEY_SEARCH_VERSIONS)
            ?.toSet().orEmpty()
        searchState.useDsFilter = savedInstanceState.getBoolean(KEY_SEARCH_USE_DS, false)
        searchState.levelIndex = savedInstanceState.getInt(KEY_SEARCH_LEVEL_INDEX, 0)
        searchState.dsInt = savedInstanceState.getInt(KEY_SEARCH_DS_INT, SongSearchCatalog.DS_INT_MIN)
        searchState.dsDecimal = savedInstanceState.getInt(
            KEY_SEARCH_DS_DECIMAL,
            SongSearchCatalog.DS_DECIMAL_MIN
        )
        val sortName = savedInstanceState.getString(KEY_SEARCH_SORT_OPTION)
        searchState.sortOption = SongSortOption.entries.firstOrNull { it.name == sortName }
            ?: SongSortOption.ID
        searchState.ascending = savedInstanceState.getBoolean(KEY_SEARCH_ASCENDING, false)
        searchState.favoritesOnly = savedInstanceState.getBoolean(KEY_SEARCH_FAVORITES_ONLY, false)
        hasExplicitSearchSort = savedInstanceState.getBoolean(KEY_HAS_EXPLICIT_SEARCH_SORT, false)

        return if (savedInstanceState.containsKey(KEY_LXNS_BIND_VISIBLE)) {
            LxnsBindSavedState(
                isVisible = savedInstanceState.getBoolean(KEY_LXNS_BIND_VISIBLE, false),
                tokenInput = savedInstanceState.getString(KEY_LXNS_BIND_TOKEN, ""),
                isTokenVisible = savedInstanceState.getBoolean(KEY_LXNS_BIND_TOKEN_VISIBLE, false),
                errorType = savedInstanceState.getString(KEY_LXNS_BIND_ERROR_TYPE),
                errorMessage = savedInstanceState.getString(KEY_LXNS_BIND_ERROR_MESSAGE)
            )
        } else {
            null
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_SELECTED_TAB, selectedTab.name)

        if (::searchState.isInitialized) {
            outState.putBoolean(KEY_SEARCH_VISIBLE, searchState.visible)
            outState.putString(KEY_SEARCH_QUERY, searchState.query)
            outState.putStringArrayList(KEY_SEARCH_GENRES, ArrayList(searchState.selectedGenres))
            outState.putStringArrayList(KEY_SEARCH_VERSIONS, ArrayList(searchState.selectedVersions))
            outState.putBoolean(KEY_SEARCH_USE_DS, searchState.useDsFilter)
            outState.putInt(KEY_SEARCH_LEVEL_INDEX, searchState.levelIndex)
            outState.putInt(KEY_SEARCH_DS_INT, searchState.dsInt)
            outState.putInt(KEY_SEARCH_DS_DECIMAL, searchState.dsDecimal)
            outState.putString(KEY_SEARCH_SORT_OPTION, searchState.sortOption.name)
            outState.putBoolean(KEY_SEARCH_ASCENDING, searchState.ascending)
            outState.putBoolean(KEY_SEARCH_FAVORITES_ONLY, searchState.favoritesOnly)
            outState.putBoolean(KEY_HAS_EXPLICIT_SEARCH_SORT, hasExplicitSearchSort)
        }

        if (::lxnsBindCoordinator.isInitialized) {
            val saved = lxnsBindCoordinator.exportSavedState()
            outState.putBoolean(KEY_LXNS_BIND_VISIBLE, saved.isVisible)
            outState.putString(KEY_LXNS_BIND_TOKEN, saved.tokenInput)
            outState.putBoolean(KEY_LXNS_BIND_TOKEN_VISIBLE, saved.isTokenVisible)
            outState.putString(KEY_LXNS_BIND_ERROR_TYPE, saved.errorType)
            outState.putString(KEY_LXNS_BIND_ERROR_MESSAGE, saved.errorMessage)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshAccountStates()
        wechatProxyCoordinator.refreshPreferences()
        wechatProxyCoordinator.onProxyStatusChanged(LocalVpnService.IsRunning)
        if (!isUpdateChecked) {
            updateDisposable?.dispose()
            checkUpdate()
        }
    }

    override fun onDestroy() {
        updateDisposable?.dispose()
        checkChartStatusDisposable?.dispose()
        if (::lxnsBindCoordinator.isInitialized) {
            lxnsBindCoordinator.cancelActiveRequests()
        }
        CrawlerCaller.removeOnWechatCrawlerListener()
        LocalVpnService.removeOnStatusChangedListener(this)
        pendingAppUpdate = null
        followUpDataUpdate = null
        pendingDataUpdate = null
        super.onDestroy()
    }

    private fun selectTab(tab: MainTab) {
        if (selectedTab == tab) return
        hideCurrentKeyboard()
        selectedTab = tab
        if (tab == MainTab.SONG_LIST) {
            updateBottomBarVisible(!searchState.visible)
        } else {
            updateBottomBarVisible(true)
        }
    }

    private fun onTabReselected(tab: MainTab) {
        when (tab) {
            MainTab.SONG_LIST -> {
                if (searchState.visible) {
                    setSearchPanelVisible(false)
                    hideCurrentKeyboard()
                } else {
                    songListState.smoothScrollToTop()
                    updateBottomBarVisible(true)
                }
            }

            MainTab.RATING -> {
                ratingScrollToTopTick++
                updateBottomBarVisible(true)
            }
        }
    }

    private fun handleContentScrolled(dy: Int, canScrollUp: Boolean) {
        isBottomBarVisible = bottomBarScrollController.onContentScrolled(
            dy = dy,
            canScrollUp = canScrollUp,
            isImeVisible = isImeVisible
        )
    }

    private fun updateBottomBarVisible(visible: Boolean) {
        bottomBarScrollController.setVisible(visible)
        isBottomBarVisible = visible
    }

    private fun hideCurrentKeyboard() {
        val focusView = currentFocus ?: window.decorView
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(focusView.windowToken, 0)
        currentFocus?.clearFocus()
    }

    private fun canToggleToolbarAction(): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastToggleTime < 250L || songListState.isLayoutTransitionRunning) {
            return false
        }
        lastToggleTime = now
        songListState.interruptScroll()
        return true
    }

    private fun toggleLayoutMode() {
        if (!canToggleToolbarAction()) return
        val newMode = !songListState.compact
        songListState.compact = newMode
        SpUtil.setSongListCompact(newMode)
        switchLayoutPulseTick++
    }

    private fun togglePrioritizeNewSongs() {
        if (!canToggleToolbarAction()) return
        val nextState = !prioritizeNewSongs
        prioritizeNewSongs = nextState
        SpUtil.setPrioritizeNewSongs(nextState)
        fadeRefreshSongList(scrollToTop = true)
        updateBottomBarVisible(true)
        prioritizePulseTick++
        Toast.makeText(
            this,
            if (nextState) R.string.prioritize_new_songs_on else R.string.prioritize_new_songs_off,
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun fadeRefreshSongList(scrollToTop: Boolean) {
        fadeRefreshScrollToTop = scrollToTop
        fadeRefreshTick++
    }

    private fun setupSongDataObservation() {
        val hasActiveSearch = hasExplicitSearchSort ||
            searchState.query.isNotEmpty() ||
            searchState.selectedGenres.isNotEmpty() ||
            searchState.selectedVersions.isNotEmpty() ||
            searchState.useDsFilter ||
            searchState.levelIndex != 0 ||
            searchState.favoritesOnly
        if (hasActiveSearch) {
            observeSongQuery(createSearchQuery(searchState.toSearchRequest()), scrollToTop = false)
        } else {
            observeSongQuery(songRepository.getAllSongWithCharts().map { songs ->
                songs.map { SongListEntry(it) }
            })
        }
    }

    private fun createSearchQuery(request: SongSearchRequest): LiveData<List<SongListEntry>> {
        return songRepository.searchSongsWithCharts(
            request.searchText,
            request.genreList,
            request.versionList,
            request.selectLevel,
            request.sortOption,
            request.ascending,
            request.ds,
            request.isFavor,
            Settings.getEnableAliasSearch(),
            Settings.getEnableCharterSearch(),
            true
        )
    }

    private fun performSearch(request: SongSearchRequest) {
        if (request.searchText.isNotEmpty()) {
            SpUtil.saveSearchHistory(request.searchText)
        }
        setSearchPanelVisible(false)
        hideCurrentKeyboard()
        hasExplicitSearchSort = SongSearchRules.hasExplicitSearchSort(
            request.sortOption,
            request.ascending
        )
        observeSongQuery(createSearchQuery(request), scrollToTop = true)
    }

    private fun clearSearchHistory() {
        SpUtil.clearSearchHistory()
        searchState.history = emptyList()
    }

    private fun observeSongQuery(
        query: LiveData<List<SongListEntry>>,
        scrollToTop: Boolean = false
    ) {
        activeSongQuery?.removeObservers(this)
        activeSongQuery = query
        var scrollOnFirstResult = scrollToTop
        query.observe(this) { songs ->
            entriesById = songs.associateBy { it.song.songData.id }
            baseSongItems = songs.map { it.toSongListItem() }
            applySongList(scrollToTop = scrollOnFirstResult)
            scrollOnFirstResult = false
        }
    }

    private fun applySongList(scrollToTop: Boolean = false) {
        val displayList = SongListRules.arrange(
            items = baseSongItems,
            prioritizeNewSongs = prioritizeNewSongs,
            hasExplicitSearchSort = hasExplicitSearchSort
        )
        songListState.items = displayList
        if (scrollToTop && displayList.isNotEmpty()) {
            songListState.jumpToTop()
        }
    }

    private fun setSearchPanelVisible(visible: Boolean) {
        if (searchState.visible == visible) return
        if (visible) {
            searchState.history = SpUtil.getSearchHistory()
        }
        searchState.visible = visible
        updateBottomBarVisible(!visible)
    }

    private fun openSongDetail(item: SongListItem) {
        val entry = entriesById[item.id] ?: return
        SongDetailActivity.actionStart(this, entry.song, entry.matchedChartIndex)
    }

    private fun copySongTitle(item: SongListItem) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("copyText", item.title))
        Toast.makeText(this, R.string.copy_song_name_success, Toast.LENGTH_SHORT).show()
    }

    private fun refreshAccountStates() {
        val lxnsBound = SpUtil.hasLxnsBound()
        accountsSummary = RatingAccountsSummary(
            divingFishUserName = SpUtil.getUserName(),
            lxnsDisplayName = if (lxnsBound) {
                LxnsAccountRules.displayNameForBoundAccount(
                    SpUtil.getLxnsPlayerName(),
                    SpUtil.getLxnsFriendCode()
                )
            } else {
                null
            },
            lxnsRating = if (lxnsBound) SpUtil.getLxnsRating() else 0,
            friendCount = FriendStore.getInstance().count()
        )
    }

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

    private fun queryMaxNotes() {
        ChartRepository.getInstance(AppDataBase.getInstance().chartDao()).getMaxNotes()
            .observe(this) {
                MaimaiDataApplication.instance.maxNotesStats = it
            }
    }

    private fun checkChartStatus() {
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

    private fun onProxyToggleClicked() {
        if (!LocalVpnService.IsRunning) {
            val intent: Intent? = LocalVpnService.prepare(this)
            if (intent == null) {
                startProxyServices()
            } else {
                vpnActivityResultLauncher.launch(intent)
            }
        } else {
            LocalVpnService.IsRunning = false
            stopHttpService()
        }
    }

    private fun openVpnSettings() {
        wechatProxyCoordinator.dismissVpnAuthFailedDialog()
        try {
            startActivity(Intent(AndroidSettings.ACTION_VPN_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                this,
                R.string.vpn_open_settings_manually,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun startProxyServices() {
        val target = SharedProberUploadTarget.fromPrefValue(Settings.getProberUploadTarget().prefValue)
        when (
            WechatProxyRules.validateBeforeStart(
                target = target,
                hasDivingFishAccount = SpUtil.getUserName().isNotEmpty(),
                hasLxnsBound = SpUtil.hasLxnsBound()
            )
        ) {
            ProxyStartValidation.MISSING_BOTH -> {
                Toast.makeText(this, getString(R.string.vpn_please_login_both), Toast.LENGTH_SHORT).show()
                return
            }

            ProxyStartValidation.MISSING_DIVING_FISH -> {
                Toast.makeText(this, getString(R.string.vpn_please_login), Toast.LENGTH_SHORT).show()
                return
            }

            ProxyStartValidation.MISSING_LXNS -> {
                Toast.makeText(this, getString(R.string.vpn_please_bind_lxns), Toast.LENGTH_SHORT).show()
                lxnsBindCoordinator.open()
                return
            }

            ProxyStartValidation.READY -> Unit
        }
        startVPNService()
        startHttpService()
        createLinkUrl()
        getWechatApi()
    }

    private fun createLinkUrl() {
        val link = WechatProxyRules.generateProxyLink(Random::nextInt)
        val clipData = ClipData.newPlainText("copyText", link)
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clipData)
        Toast.makeText(this, "已复制链接，请在微信中粘贴并打开", Toast.LENGTH_SHORT).show()
    }

    private fun getWechatApi() {
        try {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                component = ComponentName("com.tencent.mm", "com.tencent.mm.ui.LauncherUI")
            }
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
        }
    }

    private fun startVPNService() {
        startService(Intent(this, LocalVpnService::class.java))
    }

    private fun startHttpService() {
        startService(httpServiceIntent)
    }

    private fun stopHttpService() {
        stopService(httpServiceIntent)
    }

    private fun currentTimestamp(): String {
        return SimpleDateFormat("HH:mm:ss", Locale.getDefault())
            .format(System.currentTimeMillis())
    }

    override fun onStatusChanged(status: String, isRunning: Boolean) {
        runOnUiThread {
            if (::wechatProxyCoordinator.isInitialized) {
                wechatProxyCoordinator.onProxyStatusChanged(isRunning)
            }
        }
    }

    override fun onLogReceived(logString: String) {
        wechatProxyCoordinator.onLogReceived(currentTimestamp(), logString)
    }

    override fun onMessageReceived(logString: String) {
        wechatProxyCoordinator.onMessageReceived(currentTimestamp(), logString)
    }

    override fun onStartAuth() {
        wechatProxyCoordinator.onStartAuth()
    }

    override fun onFinishUpdate() {
        wechatProxyCoordinator.onFinishUpdate()
        stopHttpService()
        refreshLxnsPlayerProfileIfNeeded()
    }

    override fun onError(e: Exception) {
        val message = e.message?.takeIf { it.isNotBlank() } ?: e.toString()
        wechatProxyCoordinator.onError(currentTimestamp(), message)
        stopHttpService()
    }

    private fun showLxnsMessage(message: LxnsAccountMessage) {
        if (isFinishing || isDestroyed) return
        val (text, duration) = when (message) {
            is LxnsAccountMessage.BindSuccess ->
                getString(R.string.lxns_bind_success, message.playerName, message.rating) to Toast.LENGTH_SHORT

            LxnsAccountMessage.BindPendingSync ->
                getString(R.string.lxns_bind_pending_success) to Toast.LENGTH_LONG

            LxnsAccountMessage.UnbindSuccess ->
                getString(R.string.lxns_unbind_success) to Toast.LENGTH_SHORT
        }
        Toast.makeText(this, text, duration).show()
    }

    private fun refreshLxnsPlayerProfileIfNeeded() {
        if (isFinishing || isDestroyed) return
        lxnsBindCoordinator.refreshBoundPlayerSilently(
            scope = lifecycleScope,
            includesLxnsTarget = Settings.getProberUploadTarget().includesLxns(),
            onUpdated = ::refreshAccountStates
        )
    }

    companion object {
        private const val KEY_SELECTED_TAB = "main_selected_tab"
        private const val KEY_SEARCH_VISIBLE = "main_search_visible"
        private const val KEY_SEARCH_QUERY = "main_search_query"
        private const val KEY_SEARCH_GENRES = "main_search_genres"
        private const val KEY_SEARCH_VERSIONS = "main_search_versions"
        private const val KEY_SEARCH_USE_DS = "main_search_use_ds"
        private const val KEY_SEARCH_LEVEL_INDEX = "main_search_level_index"
        private const val KEY_SEARCH_DS_INT = "main_search_ds_int"
        private const val KEY_SEARCH_DS_DECIMAL = "main_search_ds_decimal"
        private const val KEY_SEARCH_SORT_OPTION = "main_search_sort_option"
        private const val KEY_SEARCH_ASCENDING = "main_search_ascending"
        private const val KEY_SEARCH_FAVORITES_ONLY = "main_search_favorites_only"
        private const val KEY_HAS_EXPLICIT_SEARCH_SORT = "main_has_explicit_search_sort"
        private const val KEY_LXNS_BIND_VISIBLE = "lxns_bind_visible"
        private const val KEY_LXNS_BIND_TOKEN = "lxns_bind_token"
        private const val KEY_LXNS_BIND_TOKEN_VISIBLE = "lxns_bind_token_visible"
        private const val KEY_LXNS_BIND_ERROR_TYPE = "lxns_bind_error_type"
        private const val KEY_LXNS_BIND_ERROR_MESSAGE = "lxns_bind_error_message"
    }
}

private class AndroidWechatProxyPreferencesStore : WechatProxyPreferencesStore {
    override fun getUploadTarget(): SharedProberUploadTarget {
        return SharedProberUploadTarget.fromPrefValue(Settings.getProberUploadTarget().prefValue)
    }

    override fun setUploadTarget(target: SharedProberUploadTarget) {
        Settings.setProberUploadTarget(ProberUploadTarget.fromPrefValue(target.prefValue))
    }

    override fun getSelectedDifficulties(): Set<Int> {
        return Settings.getUpdateDifficulty()
    }

    override fun setSelectedDifficulties(difficulties: Set<Int>) {
        Settings.setUpdateDifficulty(difficulties)
    }
}

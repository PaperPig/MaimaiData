package com.paperpig.maimaidata.ui.songlist

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.MenuProvider
import androidx.lifecycle.LiveData
import androidx.lifecycle.map
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.FragmentSongListBinding
import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.model.SongListEntry
import com.paperpig.maimaidata.repository.SongWithChartRepository
import com.paperpig.maimaidata.shared.songlist.SongListItem
import com.paperpig.maimaidata.shared.songlist.SongListRules
import com.paperpig.maimaidata.shared.songlist.SongListScreen
import com.paperpig.maimaidata.shared.songlist.SongListState
import com.paperpig.maimaidata.shared.songlist.SongSearchRequest
import com.paperpig.maimaidata.shared.songlist.SongSearchRules
import com.paperpig.maimaidata.shared.songlist.SongSearchState
import com.paperpig.maimaidata.shared.ui.LocalMaimaiImageRenderer
import com.paperpig.maimaidata.ui.BaseFragment
import com.paperpig.maimaidata.ui.MainActivity
import com.paperpig.maimaidata.ui.compose.AndroidMaimaiImageRenderer
import com.paperpig.maimaidata.ui.songdetail.SongDetailActivity
import com.paperpig.maimaidata.utils.SpUtil
import com.paperpig.maimaidata.widgets.Settings


class SongListFragment : BaseFragment<FragmentSongListBinding>() {
    private lateinit var binding: FragmentSongListBinding
    private val songListState by lazy { SongListState(SpUtil.isSongListCompact()) }
    private val searchState by lazy { SongSearchState(SpUtil.getSearchHistory()) }
    private val songRepository by lazy {
        SongWithChartRepository.getInstance(AppDataBase.getInstance().songWithChartDao())
    }
    private var entriesById: Map<Int, SongListEntry> = emptyMap()

    private val searchBackCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            setSearchPanelVisible(false)
            hideKeyboard(view)
        }
    }

    companion object {

        @JvmStatic
        fun newInstance() = SongListFragment()

        const val TAG = "SongListFragment"
    }


    override fun getViewBinding(container: ViewGroup?): FragmentSongListBinding {
        binding = FragmentSongListBinding.inflate(layoutInflater, container, false)
        return binding
    }


    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.songListCompose.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                CompositionLocalProvider(LocalMaimaiImageRenderer provides AndroidMaimaiImageRenderer) {
                    SongListScreen(
                        state = songListState,
                        searchState = searchState,
                        onSearch = ::performSearch,
                        onClearSearchHistory = ::clearSearchHistory,
                        onSongClick = ::openSongDetail,
                        onSongLongClick = ::copySongTitle,
                        onContentScrolled = { dy, canScrollUp ->
                            if (!isHidden && !searchState.visible) {
                                (activity as? MainActivity)?.onContentScrolled(dy, canScrollUp)
                            }
                        },
                        onScrolledToTopIdle = {
                            if (!isHidden && !searchState.visible) {
                                (activity as? MainActivity)?.setBottomBarVisible(true)
                            }
                        }
                    )
                }
            }
        }

        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onPrepareMenu(menu: Menu) {
                val isHiddenFragment = isHidden
                menu.findItem(R.id.prioritize_new_songs)?.apply {
                    isVisible = !isHiddenFragment && !hasExplicitSearchSort
                    if (isPrioritizeNewSongsEnabled()) {
                        setIcon(R.drawable.ic_new_songs_priority_on)
                        setTitle(R.string.prioritize_new_songs_on)
                    } else {
                        setIcon(R.drawable.ic_new_songs_priority_off)
                        setTitle(R.string.prioritize_new_songs_off)
                    }
                }
                menu.findItem(R.id.search)?.isVisible = !isHiddenFragment
                menu.findItem(R.id.switch_layout)?.apply {
                    isVisible = !isHiddenFragment
                    if (songListState.compact) {
                        setIcon(R.drawable.ic_view_agenda)
                        setTitle(R.string.switch_to_normal_layout)
                    } else {
                        setIcon(R.drawable.ic_view_compact)
                        setTitle(R.string.switch_to_compact_layout)
                    }
                }
            }

            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                menuInflater.inflate(R.menu.main_menu, menu)
            }

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                when (menuItem.itemId) {
                    R.id.prioritize_new_songs -> {
                        togglePrioritizeNewSongs()
                        return true
                    }

                    R.id.search -> {
                        setSearchPanelVisible(!searchState.visible)
                        hideKeyboard(view)
                        return true
                    }

                    R.id.switch_layout -> {
                        toggleLayoutMode()
                        return true
                    }
                }
                return false
            }

        }, viewLifecycleOwner)

        searchBackCallback.isEnabled = !isHidden && searchState.visible
        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            searchBackCallback
        )
        (activity as? MainActivity)?.let {
            updateBottomPadding(it.getBottomContentPaddingPx(), it.getSystemBottomInsetPx())
        }
        setupSongSearch()
    }

    private var lastToggleTime = 0L

    private fun canToggleToolbarAction(): Boolean {
        val now = System.currentTimeMillis()
        // 智能防抖：若正在播放切换动画或 250ms 内快速连击，则忽略，避免动画踩踏
        if (now - lastToggleTime < 250L || songListState.isLayoutTransitionRunning) {
            return false
        }
        lastToggleTime = now
        // 停止当前滚动，锁定坐标基准，防止惯性滚动中切换导致视觉穿帮
        songListState.interruptScroll()
        return true
    }

    private fun animateToolbarItem(itemId: Int) {
        binding.root.postOnAnimation {
            activity?.findViewById<View>(itemId)?.apply {
                animate().cancel()
                alpha = 0.35f
                animate()
                    .alpha(1f)
                    .setDuration(180L)
                    .start()
            }
        }
    }

    private fun fadeRefreshSongList(scrollToTop: Boolean) {
        val recyclerView = binding.songListCompose
        recyclerView.animate().cancel()
        recyclerView.animate()
            .alpha(0f)
            .setDuration(120L)
            .withEndAction {
                if (!isAdded || !recyclerView.isAttachedToWindow) {
                    recyclerView.alpha = 1f
                    return@withEndAction
                }
                applySongList(scrollToTop = scrollToTop)
                recyclerView.animate()
                    .alpha(1f)
                    .setDuration(160L)
                    .start()
            }
            .start()
    }

    private fun toggleLayoutMode() {
        if (!canToggleToolbarAction()) return

        val newMode = !songListState.compact
        songListState.compact = newMode
        SpUtil.setSongListCompact(newMode)
        requireActivity().invalidateOptionsMenu()
        animateToolbarItem(R.id.switch_layout)
    }


    private var isPrioritizeNewSongs: Boolean? = null
    private var baseSongItems: List<SongListItem> = emptyList()
    private var activeSongQuery: LiveData<List<SongListEntry>>? = null
    private var hasExplicitSearchSort = false

    private fun isPrioritizeNewSongsEnabled(): Boolean {
        return isPrioritizeNewSongs
            ?: SpUtil.isPrioritizeNewSongs().also {
                isPrioritizeNewSongs = it
            }
    }

    private fun togglePrioritizeNewSongs() {
        if (!canToggleToolbarAction()) return

        val nextState = !isPrioritizeNewSongsEnabled()
        isPrioritizeNewSongs = nextState
        SpUtil.setPrioritizeNewSongs(nextState)
        fadeRefreshSongList(scrollToTop = true)
        (activity as? MainActivity)?.setBottomBarVisible(true)
        requireActivity().invalidateOptionsMenu()
        animateToolbarItem(R.id.prioritize_new_songs)
        android.widget.Toast.makeText(
            requireContext(),
            if (nextState) R.string.prioritize_new_songs_on else R.string.prioritize_new_songs_off,
            android.widget.Toast.LENGTH_SHORT
        ).show()
    }

    private fun updateSongList(
        songs: List<SongListEntry>,
        scrollToTop: Boolean = false
    ) {
        entriesById = songs.associateBy { it.song.songData.id }
        baseSongItems = songs.map { it.toSongListItem() }
        applySongList(scrollToTop = scrollToTop)
    }

    private fun applySongList(scrollToTop: Boolean = false) {
        val displayList = SongListRules.arrange(
            items = baseSongItems,
            prioritizeNewSongs = isPrioritizeNewSongsEnabled(),
            hasExplicitSearchSort = hasExplicitSearchSort
        )
        songListState.items = displayList
        if (scrollToTop && displayList.isNotEmpty()) {
            songListState.jumpToTop()
        }
    }

    private fun openSongDetail(item: SongListItem) {
        val entry = entriesById[item.id] ?: return
        SongDetailActivity.actionStart(requireContext(), entry.song, entry.matchedChartIndex)
    }

    private fun copySongTitle(item: SongListItem) {
        val context = context ?: return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("copyText", item.title))
        android.widget.Toast.makeText(context, R.string.copy_song_name_success, android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun setupSongSearch() {
        observeSongQuery(activeSongQuery ?: songRepository.getAllSongWithCharts().map { songs ->
            songs.map { SongListEntry(it) }
        })
    }

    private fun performSearch(request: SongSearchRequest) {
        if (request.searchText.isNotEmpty()) {
            // 先落盘但不立即更新 searchState.history，避免面板收起动画期间发生高度跳动。
            SpUtil.saveSearchHistory(request.searchText)
        }
        setSearchPanelVisible(false)
        hideKeyboard(view)
        hasExplicitSearchSort = SongSearchRules.hasExplicitSearchSort(
            request.sortOption,
            request.ascending
        )
        requireActivity().invalidateOptionsMenu()
        val query = songRepository.searchSongsWithCharts(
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
        observeSongQuery(query, scrollToTop = true)
    }

    private fun clearSearchHistory() {
        SpUtil.clearSearchHistory()
        searchState.history = emptyList()
    }

    private fun observeSongQuery(
        query: LiveData<List<SongListEntry>>,
        scrollToTop: Boolean = false
    ) {
        val owner = viewLifecycleOwner
        activeSongQuery?.removeObservers(owner)
        activeSongQuery = query
        var scrollOnFirstResult = scrollToTop
        query.observe(owner) { songs ->
            updateSongList(songs, scrollToTop = scrollOnFirstResult)
            scrollOnFirstResult = false
        }
    }

    private fun setSearchPanelVisible(visible: Boolean) {
        if (searchState.visible == visible) return
        if (visible) {
            searchState.history = SpUtil.getSearchHistory()
        }
        searchState.visible = visible
        binding.root.requestFocus()
        searchBackCallback.isEnabled = !isHidden && visible
        (activity as? MainActivity)?.setBottomBarVisible(!visible)
    }

    fun updateBottomPadding(contentPaddingBottom: Int, systemBottomInset: Int) {
        if (!isAdded) return
        songListState.bottomPaddingPx = contentPaddingBottom
        searchState.bottomInsetPx = systemBottomInset
    }

    /**
     * 再次点击底栏当前 Tab：优先收起搜索面板，否则平滑滚动回列表顶部
     */
    fun onTabReselected() {
        if (!isAdded) return
        if (searchState.visible) {
            setSearchPanelVisible(false)
            hideKeyboard(view)
            return
        }
        songListState.smoothScrollToTop()
        (activity as? MainActivity)?.setBottomBarVisible(true)
    }


    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        searchBackCallback.isEnabled = !hidden && searchState.visible
        requireActivity().invalidateOptionsMenu()
        if (hidden) {
            binding.maimaiBgView.pauseAnimation()
        } else {
            binding.maimaiBgView.resumeAnimation()
            (activity as? MainActivity)?.setBottomBarVisible(!searchState.visible)
        }
    }

    override fun onResume() {
        super.onResume()
        if (!isHidden) {
            binding.maimaiBgView.resumeAnimation()
        }
    }

    override fun onPause() {
        super.onPause()
        binding.maimaiBgView.pauseAnimation()
    }

}

package com.paperpig.maimaidata.shared.songlist

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** 宿主与曲库搜索面板共享的状态。 */
@Stable
class SongSearchState(initialHistory: List<String> = emptyList()) {
    var visible by mutableStateOf(false)
    var query by mutableStateOf("")
    var history by mutableStateOf(initialHistory)
    var useDsFilter by mutableStateOf(false)
    var levelIndex by mutableIntStateOf(0)
    var dsInt by mutableIntStateOf(SongSearchCatalog.DS_INT_MIN)
    var dsDecimal by mutableIntStateOf(SongSearchCatalog.DS_DECIMAL_MIN)
    var sortOption by mutableStateOf(SongSortOption.ID)
    var ascending by mutableStateOf(false)
    var selectedGenres by mutableStateOf<Set<String>>(emptySet())
    var selectedVersions by mutableStateOf<Set<String>>(emptySet())
    var favoritesOnly by mutableStateOf(false)
    var bottomInsetPx by mutableIntStateOf(0)

    val selectedLevel: String
        get() = SongSearchCatalog.levelAt(levelIndex)

    val selectedDs: Double
        get() = SongSearchRules.computeConstant(dsInt, dsDecimal)

    fun toggleGenre(value: String) {
        selectedGenres = if (value in selectedGenres) {
            selectedGenres - value
        } else {
            selectedGenres + value
        }
    }

    fun toggleVersion(value: String) {
        selectedVersions = if (value in selectedVersions) {
            selectedVersions - value
        } else {
            selectedVersions + value
        }
    }

    /** 重置全部搜索条件与排序，保留面板展开状态与搜索历史。 */
    fun reset() {
        query = ""
        useDsFilter = false
        levelIndex = 0
        dsInt = SongSearchCatalog.DS_INT_MIN
        dsDecimal = SongSearchCatalog.DS_DECIMAL_MIN
        sortOption = SongSortOption.ID
        ascending = false
        selectedGenres = emptySet()
        selectedVersions = emptySet()
        favoritesOnly = false
    }

    /** 按目录固定顺序生成查询请求。 */
    fun toSearchRequest(): SongSearchRequest = SongSearchRequest(
        searchText = query,
        genreList = SongSearchCatalog.GENRES.mapNotNull { option ->
            option.value.takeIf { it in selectedGenres }
        },
        versionList = SongSearchCatalog.VERSIONS.mapNotNull { option ->
            option.value.takeIf { it in selectedVersions }
        },
        selectLevel = if (useDsFilter) null else selectedLevel,
        sortOption = sortOption,
        ascending = ascending,
        ds = if (useDsFilter) selectedDs else null,
        isFavor = favoritesOnly
    )
}

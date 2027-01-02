package com.paperpig.maimaidata.repository

import androidx.lifecycle.LiveData
import androidx.lifecycle.map
import com.paperpig.maimaidata.db.dao.SongWithChartsDao
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.model.SongData
import com.paperpig.maimaidata.model.SongListEntry
import com.paperpig.maimaidata.shared.songlist.SongSearchRules
import com.paperpig.maimaidata.shared.songlist.SongSortCandidate
import com.paperpig.maimaidata.shared.songlist.SongSortChart
import com.paperpig.maimaidata.shared.songlist.SongSortOption
import com.paperpig.maimaidata.ui.songlist.toDifficultyType
import com.paperpig.maimaidata.ui.songlist.toSongSearchDifficulty
import com.paperpig.maimaidata.utils.JsonConvertToDb
import com.paperpig.maimaidata.utils.SpUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SongWithChartRepository private constructor(private val songChartDao: SongWithChartsDao) {
    companion object {
        @Volatile
        private var instance: SongWithChartRepository? = null
        fun getInstance(songChartDao: SongWithChartsDao): SongWithChartRepository {
            if (instance == null) {
                instance = SongWithChartRepository(songChartDao)
            }
            return instance!!
        }
    }

    /**
     * 更新本地歌曲谱面数据库信息
     */
    suspend fun updateDatabase(list: List<SongData>) {
        withContext(Dispatchers.IO) {
            val convertToChartEntities = JsonConvertToDb.convertSongData(list)
            songChartDao.replaceAllSongsAndCharts(
                convertToChartEntities.songs,
                convertToChartEntities.charts,
                convertToChartEntities.aliases
            )
        }
    }

    /**
     * 获取所有歌曲和对应谱面信息
     */
    fun getAllSongWithCharts(
        includeUtage: Boolean = false,
        ascending: Boolean = false
    ): LiveData<List<SongWithChartsEntity>> {
        return songChartDao.getAllSongsWithCharts(includeUtage, ascending)
    }


    /**
     * 根据搜索文本、歌曲类型、版本、难度等级、流派和 定数 值搜索歌曲及其谱面信息。
     *
     * @param searchText 搜索文本，用于匹配歌曲名称。
     * @param genreList 歌曲流派列表，用于筛选特定流派的歌曲。如果为空，则不按流派筛选。
     * @param versionList 版本列表，用于筛选特定版本的歌曲。如果为空，则不按版本筛选。
     * @param selectLevel 可选的难度等级，用于筛选特定难度等级的谱面。可以为 null，表示不按难度等级筛选。
     * @param sortField 歌曲搜索的排序字段。
     * @param ascending 是否从小到大排序。
     * @param ds 可选的定数值，用于筛选特定定数值的谱面。可以为 null，表示不按ds值筛选。
     * @param isFavor 是否搜索收藏的歌曲，设置为true时，使用sp文件中收藏歌曲的id进行查询
     * @param isMatchAlias 是否匹配别名搜索，用于匹配歌曲别名
     * @return 包含匹配歌曲和初始谱面位置的搜索结果。
     */
    fun searchSongsWithCharts(
        searchText: String,
        genreList: List<String>,
        versionList: List<String>,
        selectLevel: String?,
        sortOption: SongSortOption,
        ascending: Boolean,
        ds: Double?,
        isFavor: Boolean,
        isMatchAlias: Boolean,
        isMatchCharter: Boolean,
        isMatchSongId: Boolean
    ): LiveData<List<SongListEntry>> {
        val initialResult = songChartDao.searchSongsWithCharts(
            searchText = searchText,
            isGenreListEmpty = genreList.isEmpty(),
            genreList = genreList,
            isVersionListEmpty = versionList.isEmpty(),
            versionList = expandFromList(versionList),
            selectLevel = selectLevel,
            sortDifficulty = sortOption.difficulty?.toDifficultyType(),
            ds = ds,
            isSearchFavor = isFavor,
            favIdList = SpUtil.getFavIds(),
            isMatchAlias = isMatchAlias,
            isMatchCharter = isMatchCharter,
            isMatchSongId = isMatchSongId
        )
        return initialResult.map { results ->
            val candidates = results.map { result ->
                SongSortCandidate(
                    payload = result.song,
                    songId = result.song.songData.id,
                    bpm = result.song.songData.bpm,
                    charts = result.song.charts.map { chart ->
                        SongSortChart(
                            id = chart.id,
                            level = chart.level,
                            ds = chart.ds,
                            difficulty = chart.difficultyType.toSongSearchDifficulty(),
                            notesTotal = chart.notesTotal,
                            notesTap = chart.notesTap,
                            notesHold = chart.notesHold,
                            notesSlide = chart.notesSlide,
                            notesTouch = chart.notesTouch,
                            notesBreak = chart.notesBreak
                        )
                    },
                    charterChartIds = result.charterChartIds
                )
            }
            SongSearchRules.sortMatches(
                candidates = candidates,
                sortOption = sortOption,
                ascending = ascending,
                selectLevel = selectLevel,
                ds = ds
            ).map { match ->
                SongListEntry(match.payload, match.matchedChartIndex)
            }
        }
    }


    private fun expandFromList(versionList: List<String>): List<String> =
        SongSearchRules.expandVersions(versionList)
}


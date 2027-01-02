package com.paperpig.maimaidata.db.dao

import androidx.annotation.WorkerThread
import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import com.paperpig.maimaidata.db.entity.AliasEntity
import com.paperpig.maimaidata.db.entity.ChartEntity
import com.paperpig.maimaidata.db.entity.SongDataEntity
import com.paperpig.maimaidata.db.entity.SongSearchMatch
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.model.DifficultyType
import com.paperpig.maimaidata.model.FriendCatalogChart
import com.paperpig.maimaidata.utils.Constants

@Dao
interface SongWithChartsDao : ChartDao, SongDao, AliasDao {

    /** Single local database snapshot of existing chart keys used for friend score matching. */
    @Query("""
        SELECT song_data.id AS songId, song_data.type AS chartType, chart.difficulty_type AS difficultyType
        FROM song_data INNER JOIN chart ON chart.song_id = song_data.id
    """)
    fun getFriendChartCatalog(): List<FriendCatalogChart>


    /**
     * 批量替换所有歌曲、谱面和别名数据。
     * @param songDataList 歌曲列表
     * @param chartList 谱面列表
     * @param aliasList 别名列表
     */
    @Transaction
    fun replaceAllSongsAndCharts(
        songDataList: List<SongDataEntity>,
        chartList: List<ChartEntity>,
        aliasList: List<AliasEntity>
    ) {
        // 写入错误交给 Room 回滚整个替换事务。
        clearSongData()
        clearCharts()
        clearAlias()
        insertAllSongs(songDataList)
        insertAllCharts(chartList)
        insertAllAlias(aliasList)
    }


    /**
     * 获取所有歌曲及其关联的谱面信息。
     * @param includeUtage 是否包含宴曲目（`genre != UTAGE`）。
     * @param ascending 是否按升序排列（`id ASC`）。
     * @return 包含歌曲及其关联谱面的实体列表（通过 LiveData 返回，便于 UI 响应式刷新）。
     */
    @Query(
        """
        SELECT * FROM song_data
        WHERE (:includeUtage = 1 OR genre != '${Constants.GENRE_UTAGE}')
        ORDER BY 
            CASE WHEN :ascending = 1 THEN id END ASC,
            CASE WHEN :ascending = 0 THEN id END DESC
        """
    )
    fun getAllSongsWithCharts(
        includeUtage: Boolean = true,
        ascending: Boolean = false
    ): LiveData<List<SongWithChartsEntity>>


    /**
     * 根据指定的筛选条件搜索歌曲数据，并获取其关联的谱面信息。
     *
     * 支持的筛选条件包括：
     * - 歌曲标题、别名、谱师、id（模糊匹配）
     * - 歌曲流派
     * - 歌曲所属版本
     * - 谱面等级（可指定难度类型）
     * - 谱面定数（ds）
     * - 是否为收藏歌曲
     *
     * @param searchText 搜索关键字，会用于模糊匹配主标题和（可选）别名。
     * @param isGenreListEmpty 是否启用流派筛选。
     *        - 若为 true，则排除“宴”曲目（`genre != UTAGE`）。
     *        - 若为 false，则只保留在 genreList 中的流派。
     * @param genreList 流派列表，用于筛选（当 isGenreListEmpty 为 false 时生效）。
     * @param isVersionListEmpty 是否启用版本筛选。
     *        - 若为 true，不限制版本。
     *        - 若为 false，仅包含在 versionList 中的版本。
     * @param versionList 版本列表，用于筛选（当 isVersionListEmpty 为 false 时生效）。
     * @param sortDifficulty 按定数排序时使用的难度类型。为 null 时搜索可匹配任意难度。
     * @param selectLevel 筛选的谱面等级（如 "8+", "9" 等），为 null 表示不筛选。
     *        - 如果为 "ALL"，则匹配任意等级。
     *        - 否则仅匹配指定等级，并可通过 sortDifficulty 限定难度类型。
     * @param ds 筛选的定数（难度值），为 null 表示不筛选。
     * @param isSearchFavor 是否只搜索收藏的歌曲。
     *        - 若为 true，则只包含在 favIdList 中的歌曲。
     *        - 若为 false，则不限制。
     * @param favIdList 收藏歌曲的 ID 列表（只有当 isSearchFavor 为 true 时生效）。
     * @param isMatchAlias 是否启用别名匹配。
     *        - 若为 true，除了主标题外也会匹配 alias 表中的别名。
     *        - 若为 false，不匹配别名。
     * @param isMatchCharter 是否启用谱师匹配。
     *        - 若为 true，会匹配 chart 表中的 charter 谱师字段。
     *        - 若为 false，不匹配谱师字段。
     * @param isMatchSongId 是否启用歌曲 ID 匹配。
     *        - 若为 true，会匹配歌曲的唯一 ID。
     *        - 若为 false，不匹配歌曲 ID。
     *
     * @return 包含歌曲及其关联谱面的实体列表（通过 LiveData 返回，便于 UI 响应式刷新）。
     */
    @Transaction
    @Query(
        """
        SELECT song_data.*,
            CASE WHEN :isMatchCharter = 1 AND :searchText <> '' THEN (
                SELECT GROUP_CONCAT(c.id)
                FROM chart c
                WHERE c.song_id = song_data.id
                    AND c.charter LIKE '%' || :searchText || '%'
            ) END AS charterChartIds
        FROM song_data
        WHERE
            (
                -- 主标题或别名匹配
                title LIKE '%' || :searchText || '%'

                OR (
                    :isMatchAlias = 1 
                    AND EXISTS (
                        SELECT 1
                        FROM alias a 
                        WHERE 
                            a.song_id = song_data.id 
                            AND a.alias LIKE '%' || :searchText || '%'
                    )
                )

                OR (
                    :isMatchCharter = 1 
                    AND EXISTS (
                        SELECT 1
                        FROM chart 
                        WHERE 
                            chart.song_id = song_data.id 
                            AND chart.charter LIKE '%' || :searchText || '%'
                    )
                )

                OR (
                    :isMatchSongId = 1 
                    AND song_data.id = :searchText
                )
            )

            -- 流派匹配
            AND (
                (:isGenreListEmpty = 1 AND genre != '${Constants.GENRE_UTAGE}')
                OR (:isGenreListEmpty = 0 AND genre IN (:genreList))
            )

            -- 版本匹配
            AND (
                :isVersionListEmpty = 1 
                OR `from` IN (:versionList)
            )

            -- 等级匹配
            AND (
                :selectLevel IS NULL 
                OR EXISTS (
                    SELECT 1
                    FROM chart 
                    WHERE 
                        chart.song_id = song_data.id
                        AND (
                            :selectLevel = 'ALL'
                            OR (
                                chart.level = :selectLevel 
                                AND (
                                    :sortDifficulty IS NULL
                                    OR chart.difficulty_type = :sortDifficulty
                                )
                            )
                        )
                )
            )

            -- 定数匹配
            AND (
                :ds IS NULL 
                OR EXISTS (
                    SELECT 1
                    FROM chart 
                    WHERE 
                        chart.song_id = song_data.id 
                        AND chart.ds = :ds
                        AND (:sortDifficulty IS NULL OR chart.difficulty_type = :sortDifficulty)
                    )
            )

            -- 收藏歌曲匹配
            AND (
                (:isSearchFavor = 1 AND id IN (:favIdList))
                OR :isSearchFavor = 0
            );
        """
    )
    fun searchSongsWithCharts(
        searchText: String,
        isGenreListEmpty: Boolean,
        genreList: List<String>,
        isVersionListEmpty: Boolean,
        versionList: List<String>,
        sortDifficulty: DifficultyType?,
        selectLevel: String?,
        ds: Double?,
        isSearchFavor: Boolean,
        favIdList: List<String>,
        isMatchAlias: Boolean,
        isMatchCharter: Boolean,
        isMatchSongId: Boolean
    ): LiveData<List<SongSearchMatch>>

    @WorkerThread
    @Transaction
    @Query("SELECT * FROM song_data WHERE title = :title")
    fun findSongsWithChartsByTitleSync(title: String): List<SongWithChartsEntity>

    @WorkerThread
    @Transaction
    @Query("SELECT * FROM song_data")
    fun getAllSongsWithChartsSync(): List<SongWithChartsEntity>
}

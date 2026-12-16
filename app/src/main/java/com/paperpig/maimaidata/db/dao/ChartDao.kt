package com.paperpig.maimaidata.db.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.paperpig.maimaidata.db.entity.ChartEntity
import com.paperpig.maimaidata.model.ChartNotesRank
import com.paperpig.maimaidata.model.MaxNotesStats

@Dao
interface ChartDao {

    /**
     * 查询键型分布使用的音符最大值，排除宴谱和指定的长曲。
     */
    @Query(
        """
        SELECT 
            MAX(notes_tap) AS tap,
            MAX(notes_hold) AS hold,
            MAX(notes_slide) AS slide,
            MAX(notes_touch) AS touch,
            MAX(notes_break) AS break_,
            MAX(notes_total) AS total
        FROM chart
        WHERE difficulty_type NOT IN ('UTAGE', 'UTAGE_PLAYER2')
          AND song_id NOT IN (:longSongIds)
    """
    )
    fun getMaxNotes(longSongIds: List<Int>): LiveData<MaxNotesStats>


    /**
     * 查询当前谱面各类音符在普通谱面或宴谱独立池（可选按等级筛选）中的排名与进度条上限。
     * - 普通谱面：排名包含长曲、上限排除长曲，两者均排除宴谱。
     * - 宴谱：排名与上限均仅统计宴谱池（包含单人宴及 1P/2P 两侧独立谱面）。
     */
    @Query(
        """
        SELECT
            CASE WHEN :total > 0 AND COUNT(*) > 0 THEN COALESCE(SUM(CASE WHEN notes_total > :total THEN 1 ELSE 0 END), 0) + 1 ELSE 0 END AS totalRank,
            CASE WHEN :tap > 0 AND COUNT(*) > 0 THEN COALESCE(SUM(CASE WHEN notes_tap > :tap THEN 1 ELSE 0 END), 0) + 1 ELSE 0 END AS tapRank,
            CASE WHEN :hold > 0 AND COUNT(*) > 0 THEN COALESCE(SUM(CASE WHEN notes_hold > :hold THEN 1 ELSE 0 END), 0) + 1 ELSE 0 END AS holdRank,
            CASE WHEN :slide > 0 AND COUNT(*) > 0 THEN COALESCE(SUM(CASE WHEN notes_slide > :slide THEN 1 ELSE 0 END), 0) + 1 ELSE 0 END AS slideRank,
            CASE WHEN :touch > 0 AND COUNT(*) > 0 THEN COALESCE(SUM(CASE WHEN notes_touch > :touch THEN 1 ELSE 0 END), 0) + 1 ELSE 0 END AS touchRank,
            CASE WHEN :breakNotes > 0 AND COUNT(*) > 0 THEN COALESCE(SUM(CASE WHEN notes_break > :breakNotes THEN 1 ELSE 0 END), 0) + 1 ELSE 0 END AS breakRank,
            COALESCE(MAX(CASE WHEN :isUtage = 1 OR song_id NOT IN (:longSongIds) THEN notes_total END), MAX(notes_total), 0) AS totalMax,
            COALESCE(MAX(CASE WHEN :isUtage = 1 OR song_id NOT IN (:longSongIds) THEN notes_tap END), MAX(notes_tap), 0) AS tapMax,
            COALESCE(MAX(CASE WHEN :isUtage = 1 OR song_id NOT IN (:longSongIds) THEN notes_hold END), MAX(notes_hold), 0) AS holdMax,
            COALESCE(MAX(CASE WHEN :isUtage = 1 OR song_id NOT IN (:longSongIds) THEN notes_slide END), MAX(notes_slide), 0) AS slideMax,
            COALESCE(MAX(CASE WHEN :isUtage = 1 OR song_id NOT IN (:longSongIds) THEN notes_touch END), MAX(notes_touch), 0) AS touchMax,
            COALESCE(MAX(CASE WHEN :isUtage = 1 OR song_id NOT IN (:longSongIds) THEN notes_break END), MAX(notes_break), 0) AS breakMax
        FROM chart
        WHERE (
            (:isUtage = 1 AND difficulty_type IN ('UTAGE', 'UTAGE_PLAYER2'))
            OR (:isUtage = 0 AND difficulty_type NOT IN ('UTAGE', 'UTAGE_PLAYER2'))
        )
          AND (:level IS NULL OR level = :level)
        """
    )
    fun getChartNotesRank(
        total: Int,
        tap: Int,
        hold: Int,
        slide: Int,
        touch: Int,
        breakNotes: Int,
        isUtage: Boolean,
        level: String?,
        longSongIds: List<Int>
    ): LiveData<ChartNotesRank>


    @Insert
    fun insertAllCharts(chartList: List<ChartEntity>)


    @Query("DELETE FROM chart")
    fun clearCharts()
}
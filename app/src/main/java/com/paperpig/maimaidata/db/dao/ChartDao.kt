package com.paperpig.maimaidata.db.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.paperpig.maimaidata.db.entity.ChartEntity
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


    @Insert
    fun insertAllCharts(chartList: List<ChartEntity>)


    @Query("DELETE FROM chart")
    fun clearCharts()
}
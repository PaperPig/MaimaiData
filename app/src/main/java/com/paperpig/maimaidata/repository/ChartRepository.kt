package com.paperpig.maimaidata.repository

import androidx.lifecycle.LiveData
import com.paperpig.maimaidata.db.dao.ChartDao
import com.paperpig.maimaidata.db.entity.ChartEntity
import com.paperpig.maimaidata.model.ChartNotesRank
import com.paperpig.maimaidata.model.DifficultyType
import com.paperpig.maimaidata.model.MaxNotesStats

class ChartRepository private constructor(private val chartDao: ChartDao) {
    companion object {
        // 曲库没有长曲标记，使用游戏中已标记为长曲的歌曲 ID。
        private val LONG_SONG_IDS = listOf(
            11820, // Xaleid◆scopiX
            11821, // Ref:rain (for 7th Heaven)
        )

        @Volatile
        private var instance: ChartRepository? = null
        fun getInstance(chartDao: ChartDao): ChartRepository {
            if (instance == null) {
                instance = ChartRepository(chartDao)
            }
            return instance!!
        }
    }

    /**
     * 获取最大音符数据，用于展示图表
     */
    fun getMaxNotes(): LiveData<MaxNotesStats> {
        return chartDao.getMaxNotes(LONG_SONG_IDS)
    }

    /**
     * 获取当前谱面各类音符的排名信息
     */
    fun getChartNotesRank(chart: ChartEntity, level: String? = null): LiveData<ChartNotesRank> {
        val isUtage = chart.difficultyType == DifficultyType.UTAGE ||
            chart.difficultyType == DifficultyType.UTAGE_PLAYER2
        return chartDao.getChartNotesRank(
            total = chart.notesTotal,
            tap = chart.notesTap,
            hold = chart.notesHold,
            slide = chart.notesSlide,
            touch = chart.notesTouch,
            breakNotes = chart.notesBreak,
            isUtage = isUtage,
            level = level,
            longSongIds = LONG_SONG_IDS
        )
    }

}

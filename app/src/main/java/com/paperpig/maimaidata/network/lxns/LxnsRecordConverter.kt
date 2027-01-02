package com.paperpig.maimaidata.network.lxns

import com.paperpig.maimaidata.db.entity.RecordEntity
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.model.DifficultyType
import com.paperpig.maimaidata.shared.prober.LxnsRawScore
import com.paperpig.maimaidata.shared.prober.LxnsRecordMapper
import com.paperpig.maimaidata.shared.prober.ProberRecord
import com.paperpig.maimaidata.shared.prober.ProberSongMeta

/**
 * 将落雪查分器返回的成绩（LxnsScore）格式化并映射为本地数据库 RecordEntity。
 */
object LxnsRecordConverter {

    fun convert(
        lxnsScores: List<LxnsScore>,
        localSongs: List<SongWithChartsEntity>
    ): List<RecordEntity> {
        val rawScores = lxnsScores.map { score ->
            LxnsRawScore(
                id = score.id,
                songName = score.songName,
                level = score.level,
                levelIndex = score.levelIndex,
                achievements = score.achievements,
                fc = score.fc,
                fs = score.fs,
                dxScore = score.dxScore,
                dxRating = score.dxRating,
                rate = score.rate,
                type = score.type
            )
        }
        val songMetas = localSongs.map { it.toProberSongMeta() }
        return LxnsRecordMapper.convert(rawScores, songMetas).map { it.toRecordEntity() }
    }
}

internal fun SongWithChartsEntity.toProberSongMeta(): ProberSongMeta {
    val chartDs = mutableMapOf<Int, Double>()
    val chartLevel = mutableMapOf<Int, String>()
    var utageDs: Double? = null
    var utageLevel: String? = null
    charts.forEach { chart ->
        when (chart.difficultyType) {
            DifficultyType.BASIC -> {
                chartDs[0] = chart.ds
                chartLevel[0] = chart.level
            }

            DifficultyType.ADVANCED -> {
                chartDs[1] = chart.ds
                chartLevel[1] = chart.level
            }

            DifficultyType.EXPERT -> {
                chartDs[2] = chart.ds
                chartLevel[2] = chart.level
            }

            DifficultyType.MASTER -> {
                chartDs[3] = chart.ds
                chartLevel[3] = chart.level
            }

            DifficultyType.REMASTER -> {
                chartDs[4] = chart.ds
                chartLevel[4] = chart.level
            }

            DifficultyType.UTAGE -> {
                if (utageDs == null) {
                    utageDs = chart.ds
                    utageLevel = chart.level
                }
            }

            DifficultyType.UTAGE_PLAYER2,
            DifficultyType.UNKNOWN -> Unit
        }
    }
    if (utageDs == null) {
        charts.firstOrNull()?.let {
            utageDs = it.ds
            utageLevel = it.level
        }
    }
    return ProberSongMeta(
        songId = songData.id,
        title = songData.title,
        type = songData.type,
        genre = songData.genre,
        isNew = songData.isNew,
        imageUrl = songData.imageUrl,
        chartDsByLevelIndex = chartDs,
        chartLevelByLevelIndex = chartLevel,
        utageChartDs = utageDs,
        utageChartLevel = utageLevel
    )
}

internal fun RecordEntity.toProberRecord(): ProberRecord = ProberRecord(
    songId = songId,
    title = title,
    type = type,
    level = level,
    levelIndex = levelIndex,
    levelLabel = levelLabel,
    ds = ds,
    achievements = achievements,
    dxScore = dxScore,
    fc = fc,
    fs = fs,
    ra = ra,
    rate = rate
)

private fun ProberRecord.toRecordEntity(): RecordEntity = RecordEntity(
    achievements = achievements,
    ds = ds,
    dxScore = dxScore,
    fc = fc,
    fs = fs,
    level = level,
    levelIndex = levelIndex,
    levelLabel = levelLabel,
    ra = ra,
    rate = rate,
    songId = songId,
    title = title,
    type = type
)

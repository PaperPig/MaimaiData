package com.paperpig.maimaidata.ui.songdetail

import com.paperpig.maimaidata.db.entity.RecordEntity
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.model.ChartNotesRank
import com.paperpig.maimaidata.model.DifficultyType
import com.paperpig.maimaidata.model.FriendRanking
import com.paperpig.maimaidata.shared.songdetail.ChartNoteRankData
import com.paperpig.maimaidata.shared.songdetail.SongDetailCalculator
import com.paperpig.maimaidata.shared.songdetail.SongDetailChart
import com.paperpig.maimaidata.shared.songdetail.SongDetailData
import com.paperpig.maimaidata.shared.songdetail.SongDetailFriendRanking
import com.paperpig.maimaidata.shared.songdetail.SongDetailRecord

internal fun SongWithChartsEntity.toSongDetailData(
    records: List<RecordEntity> = emptyList(),
    fitDiffByChartIndex: Map<Int, Double?> = emptyMap(),
    allRankByChartIndex: Map<Int, ChartNotesRank?> = emptyMap(),
    sameLevelRankByChartIndex: Map<Int, ChartNotesRank?> = emptyMap(),
    friendRankingsByChartIndex: Map<Int, List<FriendRanking>> = emptyMap()
): SongDetailData {
    val song = songData
    val isBuddy = song.buddy != null
    return SongDetailData(
        id = song.id,
        title = song.title,
        artist = song.artist,
        bpm = song.bpm,
        genre = song.genre,
        type = song.type,
        jpVersionCode = song.version,
        cnVersion = song.from,
        imageUrl = song.imageUrl,
        reading = song.reading,
        isBuddy = isBuddy,
        charts = charts.mapIndexed { index, chart ->
            val matchedRecord = records.find {
                it.songId == song.id && (isBuddy || it.levelIndex == index)
            }
            val isUtage = chart.difficultyType == DifficultyType.UTAGE ||
                chart.difficultyType == DifficultyType.UTAGE_PLAYER2
            SongDetailChart(
                chartIndex = index,
                level = chart.level,
                ds = chart.ds,
                oldDs = chart.oldDs,
                charter = chart.charter,
                type = chart.type,
                isUtage = isUtage,
                notesTotal = chart.notesTotal,
                notesTap = chart.notesTap,
                notesHold = chart.notesHold,
                notesSlide = chart.notesSlide,
                notesTouch = chart.notesTouch,
                notesBreak = chart.notesBreak,
                fitDiff = fitDiffByChartIndex[index],
                record = matchedRecord?.toSongDetailRecord(),
                allScopeRank = allRankByChartIndex[index]?.toChartNoteRankData(),
                sameLevelRank = sameLevelRankByChartIndex[index]?.toChartNoteRankData(),
                friendRankings = friendRankingsByChartIndex[index]
                    .orEmpty()
                    .map { it.toSongDetailFriendRanking() }
            )
        }
    )
}

internal fun RecordEntity.toSongDetailRecord(): SongDetailRecord = SongDetailRecord(
    achievements = achievements,
    dxScore = dxScore,
    rate = rate,
    fc = fc,
    fs = fs
)

internal fun ChartNotesRank.toChartNoteRankData(): ChartNoteRankData = ChartNoteRankData(
    ranks = ranks(),
    maxValues = maxValues()
)

internal fun FriendRanking.toSongDetailFriendRanking(): SongDetailFriendRanking =
    SongDetailFriendRanking(
        rank = rank,
        displayName = friend.effectiveDisplayName,
        formattedAchievement = SongDetailCalculator.formatFriendAchievement(achievement)
    )

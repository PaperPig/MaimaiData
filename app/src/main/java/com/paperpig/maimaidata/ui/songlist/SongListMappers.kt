package com.paperpig.maimaidata.ui.songlist

import com.paperpig.maimaidata.model.DifficultyType
import com.paperpig.maimaidata.model.SongListEntry
import com.paperpig.maimaidata.network.MaimaiDataClient
import com.paperpig.maimaidata.shared.songlist.SongListItem
import com.paperpig.maimaidata.shared.songlist.SongListRules
import com.paperpig.maimaidata.shared.songlist.SongSearchDifficulty
import com.paperpig.maimaidata.utils.Constants

private const val NORMAL_LEVEL_COUNT = 4
private const val REMASTER_CHART_COUNT = 5

/** 把数据库中的曲目映射成共享列表页面使用的展示模型。 */
internal fun SongListEntry.toSongListItem(): SongListItem {
    val data = song.songData
    val charts = song.charts
    val isUtage = data.genre == Constants.GENRE_UTAGE
    val levelLabels = if (isUtage) {
        emptyList()
    } else {
        // 宗师谱面只在曲目包含 5 张谱面时展示。
        charts.mapIndexedNotNull { index, chart ->
            if (index < NORMAL_LEVEL_COUNT || (index == NORMAL_LEVEL_COUNT && charts.size == REMASTER_CHART_COUNT)) {
                SongListRules.formatDs(chart.ds)
            } else {
                null
            }
        }
    }
    return SongListItem(
        id = data.id,
        matchedChartIndex = matchedChartIndex,
        title = data.title,
        artist = data.artist,
        genre = data.genre,
        imageUrl = MaimaiDataClient.IMAGE_BASE_URL + data.imageUrl,
        isDx = data.type == Constants.CHART_TYPE_DX,
        isLatestUpdate = data.isLatestUpdate,
        isUtage = isUtage,
        levelLabels = levelLabels,
        utageLevel = if (isUtage) charts.firstOrNull()?.level.orEmpty() else "",
        utageKanji = data.kanji.orEmpty(),
        utageComment = data.comment.orEmpty(),
        hasBuddy = data.buddy != null
    )
}

internal fun DifficultyType.toSongSearchDifficulty(): SongSearchDifficulty = when (this) {
    DifficultyType.BASIC -> SongSearchDifficulty.BASIC
    DifficultyType.ADVANCED -> SongSearchDifficulty.ADVANCED
    DifficultyType.EXPERT -> SongSearchDifficulty.EXPERT
    DifficultyType.MASTER -> SongSearchDifficulty.MASTER
    DifficultyType.REMASTER -> SongSearchDifficulty.REMASTER
    DifficultyType.UTAGE -> SongSearchDifficulty.UTAGE
    DifficultyType.UTAGE_PLAYER2 -> SongSearchDifficulty.UTAGE_PLAYER2
    DifficultyType.UNKNOWN -> SongSearchDifficulty.UNKNOWN
}

internal fun SongSearchDifficulty.toDifficultyType(): DifficultyType = when (this) {
    SongSearchDifficulty.BASIC -> DifficultyType.BASIC
    SongSearchDifficulty.ADVANCED -> DifficultyType.ADVANCED
    SongSearchDifficulty.EXPERT -> DifficultyType.EXPERT
    SongSearchDifficulty.MASTER -> DifficultyType.MASTER
    SongSearchDifficulty.REMASTER -> DifficultyType.REMASTER
    SongSearchDifficulty.UTAGE -> DifficultyType.UTAGE
    SongSearchDifficulty.UTAGE_PLAYER2 -> DifficultyType.UTAGE_PLAYER2
    SongSearchDifficulty.UNKNOWN -> DifficultyType.UNKNOWN
}

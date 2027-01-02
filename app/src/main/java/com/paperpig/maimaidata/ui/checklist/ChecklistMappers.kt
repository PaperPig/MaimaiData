package com.paperpig.maimaidata.ui.checklist

import com.paperpig.maimaidata.db.entity.RecordEntity
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.model.DifficultyType
import com.paperpig.maimaidata.shared.checklist.ChecklistChart
import com.paperpig.maimaidata.shared.checklist.ChecklistRecord
import com.paperpig.maimaidata.shared.checklist.ChecklistSong

fun SongWithChartsEntity.toChecklistSong(): ChecklistSong = ChecklistSong(
    id = songData.id,
    title = songData.title,
    type = songData.type,
    from = songData.from,
    imageUrl = songData.imageUrl,
    charts = charts.mapIndexed { index, chart ->
        ChecklistChart(
            levelIndex = index,
            level = chart.level,
            ds = chart.ds,
            isMaster = chart.difficultyType == DifficultyType.MASTER
        )
    }
)

fun RecordEntity.toChecklistRecord(): ChecklistRecord = ChecklistRecord(
    songId = songId,
    levelIndex = levelIndex,
    level = level,
    achievements = achievements,
    rate = rate,
    fc = fc,
    fs = fs
)

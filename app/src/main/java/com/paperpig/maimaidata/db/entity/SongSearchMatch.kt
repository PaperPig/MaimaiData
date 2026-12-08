package com.paperpig.maimaidata.db.entity

import androidx.room.Embedded

data class SongSearchMatch(
    @Embedded val song: SongWithChartsEntity,
    val charterChartIds: String?
)

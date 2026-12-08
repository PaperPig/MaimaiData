package com.paperpig.maimaidata.model

import com.paperpig.maimaidata.db.entity.SongWithChartsEntity

data class SongListEntry(
    val song: SongWithChartsEntity,
    val matchedChartIndex: Int? = null
)

package com.paperpig.maimaidata.shared.songdetail

enum class NoteRankScope {
    ALL,
    SAME_LEVEL
}

enum class TtsPlaybackState {
    IDLE,
    LOADING,
    PLAYING
}

enum class DsChangeDirection {
    NONE,
    UP,
    DOWN,
    UNCHANGED
}

data class DsDisplay(
    val direction: DsChangeDirection,
    val currentText: String,
    val oldText: String?
)

data class DxScoreDisplay(
    val scoreText: String?,
    val maxScoreText: String?,
    val stars: Int
)

data class ChartNoteRankData(
    val ranks: List<Int>,
    val maxValues: List<Int>
)

data class ScopeBarData(
    val ranks: List<Int>,
    val maxValues: List<Int>,
    val ratios: List<Float>
)

data class SongDetailFriendRanking(
    val rank: Int,
    val displayName: String,
    val formattedAchievement: String
)

data class SongDetailRecord(
    val achievements: Double,
    val dxScore: Int,
    val rate: String,
    val fc: String,
    val fs: String
)

data class SongDetailChart(
    val chartIndex: Int,
    val level: String,
    val ds: Double,
    val oldDs: Double?,
    val charter: String,
    val type: String,
    val isUtage: Boolean,
    val notesTotal: Int,
    val notesTap: Int,
    val notesHold: Int,
    val notesSlide: Int,
    val notesTouch: Int,
    val notesBreak: Int,
    val fitDiff: Double?,
    val record: SongDetailRecord?,
    val allScopeRank: ChartNoteRankData?,
    val sameLevelRank: ChartNoteRankData?,
    val friendRankings: List<SongDetailFriendRanking>
) {
    val noteValues: List<Int>
        get() = listOf(notesTotal, notesTap, notesHold, notesSlide, notesTouch, notesBreak)

    val judgmentLossNoteValues: List<Int>
        get() = listOf(notesTap, notesHold, notesSlide, notesTouch, notesBreak)

    val canToggleLevelScope: Boolean
        get() = !isUtage && level.isNotBlank()

    val isDxChart: Boolean
        get() = type == "DX"
}

data class SongDetailData(
    val id: Int,
    val title: String,
    val artist: String,
    val bpm: Int,
    val genre: String,
    val type: String,
    val jpVersionCode: String,
    val cnVersion: String,
    val imageUrl: String,
    val reading: String,
    val isBuddy: Boolean,
    val charts: List<SongDetailChart>
) {
    val isDx: Boolean
        get() = type == "DX"
}

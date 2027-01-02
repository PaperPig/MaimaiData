package com.paperpig.maimaidata.shared.prober

enum class ProberSource {
    DIVING_FISH,
    LXNS
}

enum class ProberTab {
    OLD_VERSION,
    NEW_VERSION
}

data class ProberSongMeta(
    val songId: Int,
    val title: String,
    val type: String,
    val genre: String,
    val isNew: Boolean,
    val imageUrl: String,
    val chartDsByLevelIndex: Map<Int, Double> = emptyMap(),
    val chartLevelByLevelIndex: Map<Int, String> = emptyMap(),
    val utageChartDs: Double? = null,
    val utageChartLevel: String? = null
)

data class ProberRecord(
    val songId: Int,
    val title: String,
    val type: String,
    val level: String,
    val levelIndex: Int,
    val levelLabel: String,
    val ds: Double,
    val achievements: Double,
    val dxScore: Int,
    val fc: String,
    val fs: String,
    val ra: Int,
    val rate: String
) {
    val isAp: Boolean get() = fc == "ap" || fc == "app"
}

data class LxnsRawScore(
    val id: Int,
    val songName: String,
    val level: String,
    val levelIndex: Int,
    val achievements: Double,
    val fc: String?,
    val fs: String?,
    val dxScore: Int,
    val dxRating: Double,
    val rate: String,
    val type: String
)

data class ProberRecordCardItem(
    val songId: Int,
    val title: String,
    val coverUrl: String?,
    val levelDisplay: String,
    val achievementText: String,
    val ratingScopeText: String,
    val levelIndex: Int,
    val isDxChart: Boolean,
    val fc: String,
    val fs: String,
    val rate: String
)

data class ProberSummary(
    val filteredRecords: List<ProberRecord>,
    val oldVersionRecords: List<ProberRecord>,
    val newVersionRecords: List<ProberRecord>,
    val oldBest35: List<ProberRecord>,
    val newBest15: List<ProberRecord>,
    val oldBest35RatingSum: Int,
    val newBest15RatingSum: Int,
    val oldVersionCards: List<ProberRecordCardItem>,
    val newVersionCards: List<ProberRecordCardItem>,
    val unmatchedRecords: List<ProberRecord>,
    val alertRecords: List<ProberRecord>,
    val mismatchPreviewText: String?
)

enum class Best50ExportMode {
    PREVIEW,
    SAVE
}

enum class Best50ExportStage {
    RENDERING,
    PREPARING_PREVIEW,
    SAVING
}

data class Best50ExportProgressState(
    val mode: Best50ExportMode,
    val rendered: Int,
    val total: Int,
    val stage: Best50ExportStage,
    val cancelable: Boolean
)

data class ProberUiState(
    val source: ProberSource,
    val selectedTab: ProberTab = ProberTab.OLD_VERSION,
    val isLoading: Boolean = true,
    val oldBest35RatingSum: Int = 0,
    val newBest15RatingSum: Int = 0,
    val oldVersionCards: List<ProberRecordCardItem> = emptyList(),
    val newVersionCards: List<ProberRecordCardItem> = emptyList(),
    val mismatchPreview: String? = null,
    val exportProgress: Best50ExportProgressState? = null
)

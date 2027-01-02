package com.paperpig.maimaidata.shared.checklist

enum class CheckDisplayMode {
    RANK,
    COMBO,
    SYNC;

    fun next(): CheckDisplayMode = entries[(ordinal + 1) % entries.size]
}

data class ChecklistChart(
    val levelIndex: Int,
    val level: String,
    val ds: Double,
    val isMaster: Boolean
)

data class ChecklistSong(
    val id: Int,
    val title: String,
    val type: String,
    val from: String,
    val imageUrl: String,
    val charts: List<ChecklistChart>
) {
    val isDx: Boolean get() = type == "DX"
}

data class ChecklistRecord(
    val songId: Int,
    val levelIndex: Int,
    val level: String,
    val achievements: Double,
    val rate: String,
    val fc: String,
    val fs: String
) {
    val isSss: Boolean get() = achievements >= 100.0
    val isFc: Boolean get() = fc.isNotEmpty()
    val isAp: Boolean get() = fc == "ap" || fc == "app"
    val isFdx: Boolean get() = fs == "fsd" || fs == "fsdp"
}

data class VersionPlateSpec(
    val prefix: String,
    val assetVersion: String,
    val hasSss: Boolean = true
)

data class VersionSpec(
    val versionName: String,
    val logoKey: String,
    val plates: List<VersionPlateSpec>
)

data class PlateBadge(
    val assetKey: String,
    val contentDescription: String
)

enum class ChecklistMetricTarget {
    SSS,
    FC,
    AP,
    FDX
}

data class ChecklistMetric(
    val target: ChecklistMetricTarget,
    val completed: Int,
    val total: Int,
    val plates: List<PlateBadge> = emptyList(),
    val showNoPlateNotice: Boolean = false
)

data class ChecklistTileItem(
    val songId: Int,
    val title: String,
    val imageUrl: String,
    val levelIndex: Int,
    val showDxBadge: Boolean,
    val record: ChecklistRecord?
)

data class ChecklistGroup(
    val header: String,
    val items: List<ChecklistTileItem>
)

data class ChecklistProgressSummary(
    val sss: ChecklistMetric,
    val fc: ChecklistMetric,
    val ap: ChecklistMetric,
    val fdx: ChecklistMetric
)

data class ChecklistPageData(
    val progress: ChecklistProgressSummary,
    val groups: List<ChecklistGroup>
)

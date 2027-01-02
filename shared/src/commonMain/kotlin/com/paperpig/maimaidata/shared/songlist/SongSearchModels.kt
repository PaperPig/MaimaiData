package com.paperpig.maimaidata.shared.songlist

import androidx.compose.runtime.Immutable

/** 曲库搜索与排序使用的谱面难度枚举，独立于 Android Room 模型。 */
enum class SongSearchDifficulty {
    BASIC,
    ADVANCED,
    EXPERT,
    MASTER,
    REMASTER,
    UTAGE,
    UTAGE_PLAYER2,
    UNKNOWN
}

/** 曲库搜索支持的 11 个排序字段，顺序与原版下拉菜单一致。 */
enum class SongSortOption(val difficulty: SongSearchDifficulty? = null) {
    ID,
    EXPERT(SongSearchDifficulty.EXPERT),
    MASTER(SongSearchDifficulty.MASTER),
    REMASTER(SongSearchDifficulty.REMASTER),
    BPM,
    TOTAL,
    TAP,
    HOLD,
    SLIDE,
    TOUCH,
    BREAK
}

/** 搜索面板中的筛选选项，[label] 用于展示，[value] 用于查询参数。 */
@Immutable
data class SongSearchOption(
    val label: String,
    val value: String,
    val contentDescription: String = value
)

/** 曲库搜索面板的固定选项表与边界常量。 */
object SongSearchCatalog {
    const val ALL_LEVEL = "ALL"
    const val DS_INT_MIN = 1
    const val DS_INT_MAX = 15
    const val DS_DECIMAL_MIN = 0
    const val DS_DECIMAL_MAX = 9
    const val MAX_HISTORY_SIZE = 30

    val LEVELS: List<String> = listOf(
        "ALL",
        "1", "2", "3", "4", "5", "6",
        "7", "7+", "8", "8+", "9", "9+",
        "10", "10+", "11", "11+", "12", "12+",
        "13", "13+", "14", "14+", "15"
    )

    fun levelAt(index: Int): String = LEVELS.getOrElse(index) { ALL_LEVEL }

    val GENRES: List<SongSearchOption> = listOf(
        SongSearchOption("流行&动漫", "流行&动漫"),
        SongSearchOption("niconico & VOCALOID", "niconico & VOCALOID"),
        SongSearchOption("东方Project", "东方Project"),
        SongSearchOption("其他游戏", "其他游戏"),
        SongSearchOption("舞萌", "舞萌"),
        SongSearchOption("音击&中二节奏", "音击&中二节奏"),
        SongSearchOption("宴会場", "宴会場")
    )

    val VERSIONS: List<SongSearchOption> = listOf(
        SongSearchOption("maimai", "maimai"),
        SongSearchOption("GreeN", "GreeN"),
        SongSearchOption("ORANGE", "ORANGE"),
        SongSearchOption("PiNK", "PiNK"),
        SongSearchOption("MURASAKi", "MURASAKi"),
        SongSearchOption("MiLK", "MiLK"),
        SongSearchOption("FiNALE", "FiNALE"),
        SongSearchOption("DX", "舞萌DX", "舞萌DX"),
        SongSearchOption("DX2021", "舞萌DX 2021", "舞萌DX 2021"),
        SongSearchOption("DX2022", "舞萌DX 2022", "舞萌DX 2022"),
        SongSearchOption("DX2023", "舞萌DX 2023", "舞萌DX 2023"),
        SongSearchOption("DX2024", "舞萌DX 2024", "舞萌DX 2024"),
        SongSearchOption("DX2025", "舞萌DX 2025", "舞萌DX 2025"),
        SongSearchOption("DX2026", "舞萌DX 2026", "舞萌DX 2026"),
        SongSearchOption("DX2027", "舞萌DX 2027", "舞萌DX 2027")
    )
}

/** 用户点击「搜索」后发给宿主执行查询的完整请求。 */
@Immutable
data class SongSearchRequest(
    val searchText: String,
    val genreList: List<String>,
    val versionList: List<String>,
    val selectLevel: String?,
    val sortOption: SongSortOption,
    val ascending: Boolean,
    val ds: Double?,
    val isFavor: Boolean
)

/** 参与排序与默认定位谱面计算的谱面快照。 */
data class SongSortChart(
    val id: Long,
    val level: String,
    val ds: Double,
    val difficulty: SongSearchDifficulty,
    val notesTotal: Int,
    val notesTap: Int,
    val notesHold: Int,
    val notesSlide: Int,
    val notesTouch: Int,
    val notesBreak: Int
)

/** 参与排序计算的曲目候选记录。 */
data class SongSortCandidate<T>(
    val payload: T,
    val songId: Int,
    val bpm: Int,
    val charts: List<SongSortChart>,
    val charterChartIds: String?
)

/** 排序完成后的结果，附带详情页建议定位的谱面索引。 */
data class SortedSongMatch<T>(
    val payload: T,
    val matchedChartIndex: Int?
)

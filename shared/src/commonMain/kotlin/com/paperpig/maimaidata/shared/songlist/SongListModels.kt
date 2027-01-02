package com.paperpig.maimaidata.shared.songlist

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** 曲库列表单行所需的展示数据，由宿主从数据库实体映射而来。 */
@Immutable
data class SongListItem(
    val id: Int,
    val matchedChartIndex: Int?,
    val title: String,
    val artist: String,
    val genre: String,
    val imageUrl: String,
    val isDx: Boolean,
    val isLatestUpdate: Boolean,
    val isUtage: Boolean,
    /** BASIC 到 MASTER（以及可选的 RE:MASTER）的定数文本，宴会场歌曲为空。 */
    val levelLabels: List<String>,
    val utageLevel: String,
    val utageKanji: String,
    val utageComment: String,
    val hasBuddy: Boolean
) {
    val hasRemaster: Boolean
        get() = levelLabels.size >= 5
}

/** 歌曲分类对应的主色与描边色，与原 `SongDataEntity.bgColor/strokeColor` 一致。 */
enum class SongGenreStyle(val color: Color, val strokeColor: Color) {
    Pop(Color(0xFFFF9C24), Color(0xFFFFD21F)),
    Vocal(Color(0xFF12B4FF), Color(0xFF7ED6FF)),
    Touhou(Color(0xFFCA6FEB), Color(0xFFE8A7FF)),
    Variety(Color(0xFF6AE03F), Color(0xFFBAFBA3)),
    Maimai(Color(0xFFFF4646), Color(0xFFFFA7A7)),
    Utage(Color(0xFFDC39B8), Color(0xFFB12876)),
    Gekichuni(Color(0xFF319DF8), Color(0xFF99D1FF));

    companion object {
        fun fromGenre(genre: String): SongGenreStyle = when (genre) {
            "流行&动漫" -> Pop
            "niconico & VOCALOID" -> Vocal
            "东方Project" -> Touhou
            "其他游戏" -> Variety
            "舞萌" -> Maimai
            "宴会場" -> Utage
            else -> Gekichuni
        }
    }
}

object SongListColors {
    val Remaster = Color(0xFFCB5EEA)
    val LevelUtage = Color(0xFFB12876)
    val CommentBackground = Color(0xFF053264)
    val NewBadge = Color(0xFFF95792)
    val CompactCardStroke = Color(0xFFE6E8EC)
    val SearchChipNeutral = Color(0xFFF0F2F5)
    val SearchDivider = Color(0xFFE0E0E0)
}

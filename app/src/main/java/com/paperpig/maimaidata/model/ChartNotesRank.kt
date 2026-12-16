package com.paperpig.maimaidata.model

enum class NoteRankScope {
    ALL,
    SAME_LEVEL
}

data class ChartNotesRank(
    val totalRank: Int,
    val tapRank: Int,
    val holdRank: Int,
    val slideRank: Int,
    val touchRank: Int,
    val breakRank: Int,
    val totalMax: Int,
    val tapMax: Int,
    val holdMax: Int,
    val slideMax: Int,
    val touchMax: Int,
    val breakMax: Int
) {
    fun ranks(): List<Int> = listOf(totalRank, tapRank, holdRank, slideRank, touchRank, breakRank)
    fun maxValues(): List<Int> = listOf(totalMax, tapMax, holdMax, slideMax, touchMax, breakMax)
}

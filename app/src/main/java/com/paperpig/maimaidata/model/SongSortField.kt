package com.paperpig.maimaidata.model

import androidx.annotation.StringRes
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.db.entity.ChartEntity
import com.paperpig.maimaidata.db.entity.SongSearchMatch

enum class SongSortField(
    @StringRes val label: Int,
    val difficulty: DifficultyType? = null,
    private val noteCount: ((ChartEntity) -> Int)? = null
) {
    ID(R.string.search_sort_song_id),
    EXPERT(R.string.search_sort_expert, DifficultyType.EXPERT),
    MASTER(R.string.search_sort_master, DifficultyType.MASTER),
    REMASTER(R.string.search_sort_remaster, DifficultyType.REMASTER),
    BPM(R.string.search_sort_bpm),
    TOTAL(R.string.search_sort_total, noteCount = ChartEntity::notesTotal),
    TAP(R.string.search_sort_tap, noteCount = ChartEntity::notesTap),
    HOLD(R.string.search_sort_hold, noteCount = ChartEntity::notesHold),
    SLIDE(R.string.search_sort_slide, noteCount = ChartEntity::notesSlide),
    TOUCH(R.string.search_sort_touch, noteCount = ChartEntity::notesTouch),
    BREAK(R.string.search_sort_break, noteCount = ChartEntity::notesBreak);

    internal fun sort(
        results: List<SongSearchMatch>,
        ascending: Boolean,
        selectLevel: String?,
        ds: Double?
    ): List<SongListEntry> {
        val level = selectLevel?.takeUnless { it == "ALL" }
        val hasChartFilter = level != null || ds != null
        val keyedSongs = results.map { result ->
            val song = result.song
            val matchingCharts = if (hasChartFilter) {
                song.charts.filter { chart ->
                    (level == null || chart.level == level) &&
                        (ds == null || chart.ds == ds) &&
                        (difficulty == null || chart.difficultyType == difficulty)
                }
            } else {
                song.charts
            }
            val sortChart = chartForSort(matchingCharts)
            val key = when {
                this == ID -> song.songData.id.toDouble()
                this == BPM -> song.songData.bpm.takeIf { it > 0 }?.toDouble()
                difficulty != null -> sortChart?.ds
                else -> sortChart?.let { noteCount?.invoke(it)?.toDouble() }
            }
            val charterCharts = result.charterChartIds?.let { ids ->
                val matchedIds = ids.split(',').mapNotNull(String::toLongOrNull).toSet()
                matchingCharts.filter { it.id in matchedIds }
            }.orEmpty()
            val targetChart = when {
                charterCharts.isNotEmpty() -> chartForSort(charterCharts) ?: charterCharts.last()
                sortChart != null -> sortChart
                hasChartFilter -> matchingCharts.lastOrNull()
                else -> null
            }
            SongListEntry(song, targetChart?.let { song.charts.indexOf(it) }) to key
        }
        val valueOrder = if (ascending) {
            compareBy<Pair<SongListEntry, Double?>> { it.second }
        } else {
            compareByDescending<Pair<SongListEntry, Double?>> { it.second }
        }
        return keyedSongs.sortedWith(
            compareBy<Pair<SongListEntry, Double?>> { it.second == null }
                .then(valueOrder)
                .thenByDescending { it.first.song.songData.id }
        ).map { it.first }
    }

    private fun chartForSort(charts: List<ChartEntity>): ChartEntity? {
        if (difficulty != null) return charts.firstOrNull { it.difficultyType == difficulty }
        val count = noteCount ?: return null
        return charts.asReversed().asSequence().filter { it.notesTotal > 0 }.maxByOrNull(count)
    }
}

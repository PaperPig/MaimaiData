package com.paperpig.maimaidata.shared.songlist

object SongSearchRules {

    /** 将整数与十分位滑块值组合为定数，并限制在合法范围内。 */
    fun computeConstant(whole: Int, tenths: Int): Double {
        val clampedWhole = whole.coerceIn(SongSearchCatalog.DS_INT_MIN, SongSearchCatalog.DS_INT_MAX)
        val clampedTenths = tenths.coerceIn(SongSearchCatalog.DS_DECIMAL_MIN, SongSearchCatalog.DS_DECIMAL_MAX)
        return (clampedWhole * 10 + clampedTenths) / 10.0
    }

    /** 只有非默认（ID 降序）排序时才视为显式搜索排序，此时顶栏隐藏「新曲优先」按钮。 */
    fun hasExplicitSearchSort(sortOption: SongSortOption, ascending: Boolean): Boolean =
        sortOption != SongSortOption.ID || ascending

    /** 将搜索面板的版本简称展开为数据库中存储的具体版本名集合。 */
    fun expandVersions(versionList: List<String>): List<String> {
        val result = mutableListOf<String>()
        for (item in versionList) {
            when {
                item == "maimai" -> {
                    result.add(item)
                    result.add("$item PLUS")
                }

                item == "FiNALE" -> {
                    result.add("maimai $item")
                }

                !item.startsWith("舞萌") && !item.contains("FiNALE") -> {
                    result.add("maimai $item PLUS")
                    result.add("maimai $item")
                }

                else -> {
                    result.add(item)
                }
            }
        }
        return result
    }

    /** 将非空搜索词去重并置顶到历史列表，最多保留 [maxSize] 条。 */
    fun addSearchHistory(
        current: List<String>,
        query: String,
        maxSize: Int = SongSearchCatalog.MAX_HISTORY_SIZE
    ): List<String> {
        if (query.isEmpty()) return current
        val updated = current.filterTo(mutableListOf()) { it != query }
        updated.add(0, query)
        return if (updated.size > maxSize) updated.subList(0, maxSize) else updated
    }

    /**
     * 按选定排序字段、升降序和筛选条件对曲目排序，并计算进入详情页时的建议谱面索引。
     * 与原 `SongSortField.sort` 语义保持一致：空键值始终排在最后，同键值按曲目 ID 降序。
     */
    fun <T> sortMatches(
        candidates: List<SongSortCandidate<T>>,
        sortOption: SongSortOption,
        ascending: Boolean,
        selectLevel: String?,
        ds: Double?
    ): List<SortedSongMatch<T>> {
        val level = selectLevel?.takeUnless { it == SongSearchCatalog.ALL_LEVEL }
        val hasChartFilter = level != null || ds != null
        val noteCountSelector = noteCountSelector(sortOption)

        val keyed = candidates.map { candidate ->
            val matchingCharts = if (hasChartFilter) {
                candidate.charts.filter { chart ->
                    (level == null || chart.level == level) &&
                        (ds == null || chart.ds == ds) &&
                        (sortOption.difficulty == null || chart.difficulty == sortOption.difficulty)
                }
            } else {
                candidate.charts
            }
            val sortChart = chartForSort(matchingCharts, sortOption, noteCountSelector)
            val key = when {
                sortOption == SongSortOption.ID -> candidate.songId.toDouble()
                sortOption == SongSortOption.BPM -> candidate.bpm.takeIf { it > 0 }?.toDouble()
                sortOption.difficulty != null -> sortChart?.ds
                else -> sortChart?.let { noteCountSelector?.invoke(it)?.toDouble() }
            }
            val charterCharts = candidate.charterChartIds?.let { ids ->
                val matchedIds = ids.split(',').mapNotNull(String::toLongOrNull).toSet()
                matchingCharts.filter { it.id in matchedIds }
            }.orEmpty()
            val targetChart = when {
                charterCharts.isNotEmpty() ->
                    chartForSort(charterCharts, sortOption, noteCountSelector) ?: charterCharts.last()

                sortChart != null -> sortChart
                hasChartFilter -> matchingCharts.lastOrNull()
                else -> null
            }
            val matchedChartIndex = targetChart?.let { target ->
                candidate.charts.indexOf(target).takeIf { it >= 0 }
            }
            Triple(SortedSongMatch(candidate.payload, matchedChartIndex), candidate.songId, key)
        }

        val valueOrder = if (ascending) {
            compareBy<Triple<SortedSongMatch<T>, Int, Double?>> { it.third }
        } else {
            compareByDescending<Triple<SortedSongMatch<T>, Int, Double?>> { it.third }
        }
        return keyed.sortedWith(
            compareBy<Triple<SortedSongMatch<T>, Int, Double?>> { it.third == null }
                .then(valueOrder)
                .thenByDescending { it.second }
        ).map { it.first }
    }

    private fun noteCountSelector(sortOption: SongSortOption): ((SongSortChart) -> Int)? =
        when (sortOption) {
            SongSortOption.TOTAL -> SongSortChart::notesTotal
            SongSortOption.TAP -> SongSortChart::notesTap
            SongSortOption.HOLD -> SongSortChart::notesHold
            SongSortOption.SLIDE -> SongSortChart::notesSlide
            SongSortOption.TOUCH -> SongSortChart::notesTouch
            SongSortOption.BREAK -> SongSortChart::notesBreak
            else -> null
        }

    private fun chartForSort(
        charts: List<SongSortChart>,
        sortOption: SongSortOption,
        noteCountSelector: ((SongSortChart) -> Int)?
    ): SongSortChart? {
        if (sortOption.difficulty != null) {
            return charts.firstOrNull { it.difficulty == sortOption.difficulty }
        }
        val selector = noteCountSelector ?: return null
        // 反向遍历确保物量相同时优先选取更高难度谱面。
        return charts.asReversed().asSequence().filter { it.notesTotal > 0 }.maxByOrNull(selector)
    }
}

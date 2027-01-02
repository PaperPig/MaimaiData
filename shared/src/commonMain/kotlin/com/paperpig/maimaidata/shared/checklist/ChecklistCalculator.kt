package com.paperpig.maimaidata.shared.checklist

object ChecklistCalculator {

    private data class MatchedChart(
        val songId: Int,
        val title: String,
        val imageUrl: String,
        val isDx: Boolean,
        val levelIndex: Int,
        val ds: Double
    )

    fun buildLevelCheckData(
        songs: List<ChecklistSong>,
        records: List<ChecklistRecord>,
        selectedLevel: String
    ): ChecklistPageData {
        val matchedCharts = songs.flatMap { song ->
            song.charts.indices
                .filter { index -> song.charts[index].level == selectedLevel }
                .map { index ->
                    val chart = song.charts[index]
                    MatchedChart(
                        songId = song.id,
                        title = song.title,
                        imageUrl = song.imageUrl,
                        isDx = song.isDx,
                        levelIndex = index,
                        ds = chart.ds
                    )
                }
        }.sortedByDescending { it.ds }

        val recordByKey = LinkedHashMap<Pair<Int, Int>, ChecklistRecord>()
        for (record in records) {
            val key = record.songId to record.levelIndex
            if (key !in recordByKey) {
                recordByKey[key] = record
            }
        }

        val groups = matchedCharts
            .groupBy { it.ds }
            .map { (ds, charts) ->
                ChecklistGroup(
                    header = ds.toString(),
                    items = charts.map { chart ->
                        ChecklistTileItem(
                            songId = chart.songId,
                            title = chart.title,
                            imageUrl = chart.imageUrl,
                            levelIndex = chart.levelIndex,
                            showDxBadge = chart.isDx,
                            record = recordByKey[chart.songId to chart.levelIndex]
                        )
                    }
                )
            }

        val songIds = matchedCharts.map { it.songId }.toSet()
        val matchingRecords = records.filter { it.level == selectedLevel && it.songId in songIds }
        val total = matchedCharts.size

        return ChecklistPageData(
            progress = ChecklistProgressSummary(
                sss = ChecklistMetric(
                    target = ChecklistMetricTarget.SSS,
                    completed = matchingRecords.count { it.isSss },
                    total = total
                ),
                fc = ChecklistMetric(
                    target = ChecklistMetricTarget.FC,
                    completed = matchingRecords.count { it.isFc },
                    total = total
                ),
                ap = ChecklistMetric(
                    target = ChecklistMetricTarget.AP,
                    completed = matchingRecords.count { it.isAp },
                    total = total
                ),
                fdx = ChecklistMetric(
                    target = ChecklistMetricTarget.FDX,
                    completed = matchingRecords.count { it.isFdx },
                    total = total
                )
            ),
            groups = groups
        )
    }

    fun buildVersionCheckData(
        songs: List<ChecklistSong>,
        records: List<ChecklistRecord>,
        version: VersionSpec
    ): ChecklistPageData {
        val matchedSongs = songs
            .filter { song ->
                song.from == version.versionName && song.charts.getOrNull(3)?.isMaster == true
            }
            .sortedByDescending { it.charts[3].ds }

        val masterRecordBySongId = LinkedHashMap<Int, ChecklistRecord>()
        for (record in records) {
            if (record.levelIndex == 3 && record.songId !in masterRecordBySongId) {
                masterRecordBySongId[record.songId] = record
            }
        }

        val groups = matchedSongs
            .groupBy { it.charts[3].level }
            .map { (level, levelSongs) ->
                ChecklistGroup(
                    header = "Level $level",
                    items = levelSongs.map { song ->
                        ChecklistTileItem(
                            songId = song.id,
                            title = song.title,
                            imageUrl = song.imageUrl,
                            levelIndex = 3,
                            showDxBadge = false,
                            record = masterRecordBySongId[song.id]
                        )
                    }
                )
            }

        val songIds = matchedSongs.map { it.id }.toSet()
        val matchingRecords = records.filter { it.levelIndex == 3 && it.songId in songIds }
        val total = songIds.size

        val allPlates = version.plates
        val sssPlates = allPlates
            .filter { it.hasSss }
            .map { PlateBadge("${it.assetVersion}_sss", "${it.prefix}将") }
        val fcPlates = allPlates.map { PlateBadge("${it.assetVersion}_fc", "${it.prefix}極") }
        val apPlates = allPlates.map { PlateBadge("${it.assetVersion}_ap", "${it.prefix}神") }
        val fdxPlates = allPlates.map { PlateBadge("${it.assetVersion}_fsd", "${it.prefix}舞舞") }

        return ChecklistPageData(
            progress = ChecklistProgressSummary(
                sss = ChecklistMetric(
                    target = ChecklistMetricTarget.SSS,
                    completed = matchingRecords.count { it.isSss },
                    total = total,
                    plates = sssPlates,
                    showNoPlateNotice = allPlates.isNotEmpty() && sssPlates.isEmpty()
                ),
                fc = ChecklistMetric(
                    target = ChecklistMetricTarget.FC,
                    completed = matchingRecords.count { it.isFc },
                    total = total,
                    plates = fcPlates
                ),
                ap = ChecklistMetric(
                    target = ChecklistMetricTarget.AP,
                    completed = matchingRecords.count { it.isAp },
                    total = total,
                    plates = apPlates
                ),
                fdx = ChecklistMetric(
                    target = ChecklistMetricTarget.FDX,
                    completed = matchingRecords.count { it.isFdx },
                    total = total,
                    plates = fdxPlates
                )
            ),
            groups = groups
        )
    }
}

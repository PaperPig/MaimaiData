package com.paperpig.maimaidata.shared.checklist

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChecklistCalculatorTest {

    private fun chart(levelIndex: Int, level: String, ds: Double, isMaster: Boolean = levelIndex == 3) =
        ChecklistChart(levelIndex = levelIndex, level = level, ds = ds, isMaster = isMaster)

    private fun song(
        id: Int,
        title: String,
        type: String = "SD",
        from: String = "舞萌DX",
        imageUrl: String = "$id.png",
        charts: List<ChecklistChart>
    ) = ChecklistSong(id = id, title = title, type = type, from = from, imageUrl = imageUrl, charts = charts)

    private fun record(
        songId: Int,
        levelIndex: Int,
        level: String,
        achievements: Double,
        rate: String = "sss",
        fc: String = "",
        fs: String = ""
    ) = ChecklistRecord(
        songId = songId,
        levelIndex = levelIndex,
        level = level,
        achievements = achievements,
        rate = rate,
        fc = fc,
        fs = fs
    )

    @Test
    fun catalog_matchesOriginalCountsAndBounds() {
        assertEquals(23, ChecklistCatalog.LEVELS.size)
        assertEquals("1", ChecklistCatalog.LEVELS.first())
        assertEquals("15", ChecklistCatalog.LEVELS.last())

        assertEquals(21, ChecklistCatalog.VERSIONS.size)
        assertEquals("maimai", ChecklistCatalog.VERSIONS.first().versionName)
        assertEquals("舞萌DX 2027", ChecklistCatalog.VERSIONS.last().versionName)
    }

    @Test
    fun displayMode_cyclesInOrder() {
        assertEquals(CheckDisplayMode.COMBO, CheckDisplayMode.RANK.next())
        assertEquals(CheckDisplayMode.SYNC, CheckDisplayMode.COMBO.next())
        assertEquals(CheckDisplayMode.RANK, CheckDisplayMode.SYNC.next())
    }

    @Test
    fun buildLevelCheckData_handlesMultipleChartsSameSongAndGrouping() {
        val songs = listOf(
            song(
                id = 100,
                title = "Multi Chart",
                type = "DX",
                charts = listOf(
                    chart(0, "7", 7.0),
                    chart(1, "10", 10.0),
                    chart(2, "12+", 12.7),
                    chart(3, "14", 14.0, isMaster = true),
                    chart(4, "14", 14.5)
                )
            ),
            song(
                id = 200,
                title = "Single SD",
                type = "SD",
                charts = listOf(
                    chart(0, "6", 6.0),
                    chart(1, "9", 9.0),
                    chart(2, "12", 12.0),
                    chart(3, "14", 14.5, isMaster = true)
                )
            ),
            song(
                id = 300,
                title = "Utage",
                type = "DX",
                charts = listOf(
                    chart(0, "14?", 14.0, isMaster = false)
                )
            )
        )
        val records = listOf(
            record(100, 3, "14", achievements = 100.0, rate = "sss", fc = "fc", fs = "fs"),
            record(100, 4, "14", achievements = 99.9999, rate = "ssp", fc = "app", fs = "fsdp"),
            record(200, 3, "14", achievements = 100.5, rate = "sssp", fc = "ap", fs = "fsd"),
            record(100, 3, "14", achievements = 80.0, rate = "a", fc = "", fs = "")
        )

        val result = ChecklistCalculator.buildLevelCheckData(songs, records, "14")

        assertEquals(listOf("14.5", "14.0"), result.groups.map { it.header })
        assertEquals(2, result.groups[0].items.size)
        assertEquals(1, result.groups[1].items.size)

        val multiRemaster = result.groups[0].items.first { it.songId == 100 }
        assertTrue(multiRemaster.showDxBadge)
        assertEquals(4, multiRemaster.levelIndex)
        assertEquals("app", multiRemaster.record?.fc)

        val singleMaster = result.groups[0].items.first { it.songId == 200 }
        assertFalse(singleMaster.showDxBadge)
        assertEquals(3, singleMaster.levelIndex)

        val multiMaster = result.groups[1].items.single()
        assertEquals(3, multiMaster.levelIndex)
        // First-match semantics preserved (matches List.find)
        assertEquals(100.0, multiMaster.record?.achievements)

        assertEquals(3, result.progress.sss.total)
        // Records matching level "14" and songIds in {100, 200}; 99.9999 does not count as SSS
        assertEquals(2, result.progress.sss.completed)
        assertEquals(3, result.progress.fc.completed)
        assertEquals(2, result.progress.ap.completed)
        assertEquals(2, result.progress.fdx.completed)
    }

    @Test
    fun buildVersionCheckData_excludesUtageAndOtherVersionsAndChecksPlates() {
        val songs = listOf(
            song(
                id = 1,
                title = "Master 14",
                from = "舞萌DX",
                charts = listOf(
                    chart(0, "5", 5.0),
                    chart(1, "8", 8.0),
                    chart(2, "12", 12.0),
                    chart(3, "14", 14.2, isMaster = true)
                )
            ),
            song(
                id = 2,
                title = "Master 13+",
                from = "舞萌DX",
                charts = listOf(
                    chart(0, "5", 5.0),
                    chart(1, "8", 8.0),
                    chart(2, "11", 11.0),
                    chart(3, "13+", 13.7, isMaster = true)
                )
            ),
            song(
                id = 3,
                title = "Utage No Master",
                from = "舞萌DX",
                charts = listOf(
                    chart(0, "10?", 0.0, isMaster = false),
                    chart(1, "10?", 0.0, isMaster = false),
                    chart(2, "10?", 0.0, isMaster = false),
                    chart(3, "10?", 0.0, isMaster = false)
                )
            ),
            song(
                id = 4,
                title = "Other Version",
                from = "舞萌DX 2021",
                charts = listOf(
                    chart(0, "5", 5.0),
                    chart(1, "8", 8.0),
                    chart(2, "11", 11.0),
                    chart(3, "14", 14.8, isMaster = true)
                )
            )
        )
        val records = listOf(
            record(1, 3, "14", achievements = 100.2, rate = "sss", fc = "fcp", fs = "fsp"),
            // Non-MASTER record should be ignored in version check
            record(2, 2, "11", achievements = 100.5, rate = "sssp", fc = "app", fs = "fsdp")
        )

        val dxVersion = ChecklistCatalog.VERSIONS.first { it.versionName == "舞萌DX" }
        val dxData = ChecklistCalculator.buildVersionCheckData(songs, records, dxVersion)

        assertEquals(listOf("Level 14", "Level 13+"), dxData.groups.map { it.header })
        assertNotNull(dxData.groups[0].items.single().record)
        assertNull(dxData.groups[1].items.single().record)
        assertFalse(dxData.groups[0].items.single().showDxBadge)

        assertEquals(2, dxData.progress.sss.total)
        assertEquals(1, dxData.progress.sss.completed)
        assertEquals(1, dxData.progress.fc.completed)
        assertEquals(0, dxData.progress.ap.completed)
        assertEquals(0, dxData.progress.fdx.completed)

        assertEquals(
            listOf("maimaidx_sss" to "熊将", "maimaidx_plus_sss" to "華将"),
            dxData.progress.sss.plates.map { it.assetKey to it.contentDescription }
        )
        assertFalse(dxData.progress.sss.showNoPlateNotice)
    }

    @Test
    fun buildVersionCheckData_handlesShinAnd2027Plates() {
        val shin = ChecklistCatalog.VERSIONS.first { it.versionName == "maimai" }
        val shinData = ChecklistCalculator.buildVersionCheckData(emptyList(), emptyList(), shin)
        assertTrue(shinData.progress.sss.plates.isEmpty())
        assertTrue(shinData.progress.sss.showNoPlateNotice)
        assertEquals(
            listOf("maimai_plus_fc" to "真極"),
            shinData.progress.fc.plates.map { it.assetKey to it.contentDescription }
        )
        assertEquals(
            listOf("maimai_plus_ap" to "真神"),
            shinData.progress.ap.plates.map { it.assetKey to it.contentDescription }
        )
        assertEquals(
            listOf("maimai_plus_fsd" to "真舞舞"),
            shinData.progress.fdx.plates.map { it.assetKey to it.contentDescription }
        )

        val dx2027 = ChecklistCatalog.VERSIONS.first { it.versionName == "舞萌DX 2027" }
        val dx2027Data = ChecklistCalculator.buildVersionCheckData(emptyList(), emptyList(), dx2027)
        assertTrue(dx2027Data.progress.sss.plates.isEmpty())
        assertFalse(dx2027Data.progress.sss.showNoPlateNotice)
    }
}

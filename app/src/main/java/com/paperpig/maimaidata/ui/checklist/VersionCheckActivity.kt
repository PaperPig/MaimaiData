package com.paperpig.maimaidata.ui.checklist

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.MediatorLiveData
import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.db.entity.RecordEntity
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.network.MaimaiDataClient
import com.paperpig.maimaidata.repository.RecordRepository
import com.paperpig.maimaidata.repository.SongWithChartRepository
import com.paperpig.maimaidata.shared.checklist.CheckDisplayMode
import com.paperpig.maimaidata.shared.checklist.ChecklistCalculator
import com.paperpig.maimaidata.shared.checklist.ChecklistCatalog
import com.paperpig.maimaidata.shared.checklist.ChecklistRecord
import com.paperpig.maimaidata.shared.checklist.ChecklistSong
import com.paperpig.maimaidata.shared.checklist.VersionCheckScreen
import com.paperpig.maimaidata.shared.ui.LocalMaimaiImageRenderer
import com.paperpig.maimaidata.ui.compose.AndroidMaimaiImageRenderer
import com.paperpig.maimaidata.ui.songdetail.SongDetailActivity
import com.paperpig.maimaidata.utils.SpUtil
import com.paperpig.maimaidata.utils.enableAppEdgeToEdge

class VersionCheckActivity : AppCompatActivity() {

    private var songEntitiesById: Map<Int, SongWithChartsEntity> = emptyMap()
    private var checklistSongs by mutableStateOf<List<ChecklistSong>>(emptyList())
    private var checklistRecords by mutableStateOf<List<ChecklistRecord>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableAppEdgeToEdge(
            lightNavigationBar = true,
            lightStatusBar = false
        )

        val versions = ChecklistCatalog.VERSIONS
        val initialVersionIndex = SpUtil.getLastQueryVersion().coerceIn(versions.indices)

        setContent {
            var selectedVersionIndex by rememberSaveable { mutableIntStateOf(initialVersionIndex) }
            var displayModeName by rememberSaveable { mutableStateOf(CheckDisplayMode.RANK.name) }
            val displayMode = CheckDisplayMode.entries.firstOrNull { it.name == displayModeName }
                ?: CheckDisplayMode.RANK
            val pageData = remember(checklistSongs, checklistRecords, selectedVersionIndex) {
                ChecklistCalculator.buildVersionCheckData(
                    songs = checklistSongs,
                    records = checklistRecords,
                    version = versions[selectedVersionIndex]
                )
            }

            CompositionLocalProvider(LocalMaimaiImageRenderer provides AndroidMaimaiImageRenderer) {
                VersionCheckScreen(
                    versions = versions,
                    selectedVersionIndex = selectedVersionIndex,
                    onSelectVersionIndex = { index ->
                        selectedVersionIndex = index
                        SpUtil.saveLastQueryVersion(index)
                    },
                    displayMode = displayMode,
                    onToggleDisplayMode = { displayModeName = displayMode.next().name },
                    pageData = pageData,
                    coverBaseUrl = MaimaiDataClient.IMAGE_BASE_URL,
                    onSongClick = { songId ->
                        songEntitiesById[songId]?.let { entity ->
                            SongDetailActivity.actionStart(this, entity)
                        }
                    },
                    onNavigateBack = { finish() }
                )
            }
        }

        observeData()
    }

    private fun observeData() {
        var songs: List<SongWithChartsEntity>? = null
        var records: List<RecordEntity>? = null
        val allSongs = SongWithChartRepository.getInstance(
            AppDataBase.getInstance().songWithChartDao()
        ).getAllSongWithCharts()
        val allRecords = RecordRepository.getInstance(
            AppDataBase.getInstance().recordDao()
        ).getRecordsByDifficultyIndex(3)

        MediatorLiveData<Pair<List<SongWithChartsEntity>, List<RecordEntity>>>().apply {
            addSource(allSongs) { newSongs ->
                songs = newSongs
                if (songs != null && records != null) {
                    value = songs!! to records!!
                }
            }
            addSource(allRecords) { newRecords ->
                records = newRecords
                if (songs != null && records != null) {
                    value = songs!! to records!!
                }
            }
            observe(this@VersionCheckActivity) { (loadedSongs, loadedRecords) ->
                songEntitiesById = loadedSongs.associateBy { it.songData.id }
                checklistSongs = loadedSongs.map { it.toChecklistSong() }
                checklistRecords = loadedRecords.map { it.toChecklistRecord() }
            }
        }
    }
}

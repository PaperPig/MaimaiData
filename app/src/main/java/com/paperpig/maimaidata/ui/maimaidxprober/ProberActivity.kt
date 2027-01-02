package com.paperpig.maimaidata.ui.maimaidxprober

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.db.entity.RecordEntity
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.network.MaimaiDataClient
import com.paperpig.maimaidata.network.MaimaiDataRequests
import com.paperpig.maimaidata.network.lxns.LxnsClient
import com.paperpig.maimaidata.network.lxns.LxnsRecordConverter
import com.paperpig.maimaidata.network.lxns.toProberRecord
import com.paperpig.maimaidata.network.lxns.toProberSongMeta
import com.paperpig.maimaidata.repository.RecordRepository
import com.paperpig.maimaidata.repository.SongWithChartRepository
import com.paperpig.maimaidata.shared.prober.Best50ExportMode
import com.paperpig.maimaidata.shared.prober.Best50ExportProgressState
import com.paperpig.maimaidata.shared.prober.Best50ExportStage
import com.paperpig.maimaidata.shared.prober.ProberRules
import com.paperpig.maimaidata.shared.prober.ProberScreen
import com.paperpig.maimaidata.shared.prober.ProberSource
import com.paperpig.maimaidata.shared.prober.ProberTab
import com.paperpig.maimaidata.shared.prober.ProberUiState
import com.paperpig.maimaidata.shared.ui.LocalMaimaiImageRenderer
import com.paperpig.maimaidata.ui.compose.AndroidMaimaiDxBackground
import com.paperpig.maimaidata.ui.compose.AndroidMaimaiImageRenderer
import com.paperpig.maimaidata.ui.songdetail.PinchImageActivity
import com.paperpig.maimaidata.ui.songdetail.SongDetailActivity
import com.paperpig.maimaidata.utils.CreateBest50
import com.paperpig.maimaidata.utils.JsonConvertToDb
import com.paperpig.maimaidata.utils.PermissionHelper
import com.paperpig.maimaidata.utils.PictureUtils
import com.paperpig.maimaidata.utils.SpUtil
import com.paperpig.maimaidata.utils.enableAppEdgeToEdge
import com.paperpig.maimaidata.widgets.Settings
import io.reactivex.disposables.Disposable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ProberActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PROBER_SOURCE = "extra_prober_source"
        const val SOURCE_DIVING_FISH = "diving_fish"
        const val SOURCE_LXNS = "lxns"
        private const val KEY_SELECTED_TAB = "prober_selected_tab"

        fun actionStart(context: Context, source: String = SOURCE_DIVING_FISH) {
            val intent = Intent(context, ProberActivity::class.java).apply {
                putExtra(EXTRA_PROBER_SOURCE, source)
            }
            context.startActivity(intent)
        }
    }

    private var proberSource: String = SOURCE_DIVING_FISH
    private var uiState by mutableStateOf(ProberUiState(source = ProberSource.DIVING_FISH))
    private var isResumed by mutableStateOf(false)
    private var rawRecords: List<RecordEntity>? = null
    private var oldRating = listOf<RecordEntity>()
    private var newRating = listOf<RecordEntity>()
    private var dataList = listOf<SongWithChartsEntity>()
    private var songsById: Map<Int, SongWithChartsEntity> = emptyMap()
    private var hasRequestedRecords = false
    private var imageExportJob: Job? = null
    private var divingFishRequest: Disposable? = null

    private lateinit var permissionHelper: PermissionHelper

    val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            permissionHelper.onRequestPermissionsResult(result)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableAppEdgeToEdge(
            lightNavigationBar = true,
            lightStatusBar = false
        )

        proberSource = intent.getStringExtra(EXTRA_PROBER_SOURCE) ?: SOURCE_DIVING_FISH
        if (proberSource == SOURCE_DIVING_FISH && SpUtil.getCookie().isBlank()) {
            openDivingFishLogin()
            return
        }

        val sharedSource = if (proberSource == SOURCE_LXNS) {
            ProberSource.LXNS
        } else {
            ProberSource.DIVING_FISH
        }
        val restoredTab = savedInstanceState?.getString(KEY_SELECTED_TAB)?.let { name ->
            ProberTab.entries.firstOrNull { it.name == name }
        } ?: ProberTab.OLD_VERSION
        uiState = ProberUiState(
            source = sharedSource,
            selectedTab = restoredTab,
            isLoading = true
        )

        permissionHelper = PermissionHelper.with(this)

        setContent {
            CompositionLocalProvider(LocalMaimaiImageRenderer provides AndroidMaimaiImageRenderer) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AndroidMaimaiDxBackground(
                        active = isResumed,
                        modifier = Modifier.fillMaxSize()
                    )
                    ProberScreen(
                        state = uiState,
                        onSelectTab = { tab ->
                            if (uiState.selectedTab != tab) {
                                uiState = uiState.copy(selectedTab = tab)
                            }
                        },
                        onSongClick = { songId ->
                            songsById[songId]?.let { data ->
                                SongDetailActivity.actionStart(this@ProberActivity, data)
                            }
                        },
                        onPreviewBest50 = { createImage(preview = true) },
                        onSaveBest50 = {
                            permissionHelper.registerLauncher(requestPermissionLauncher)
                                .checkStoragePermission(object : PermissionHelper.PermissionCallback {
                                    override fun onAllGranted() {
                                        createImage(preview = false)
                                    }

                                    override fun onDenied(deniedPermissions: List<String>) {
                                        Toast.makeText(
                                            this@ProberActivity,
                                            getString(R.string.storage_permission_denied),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                })
                        },
                        onDismissMismatchDialog = {
                            uiState = uiState.copy(mismatchPreview = null)
                        },
                        onCancelExport = {
                            imageExportJob?.cancel()
                        },
                        onNavigateBack = { finish() }
                    )
                }
            }
        }

        SongWithChartRepository.getInstance(AppDataBase.getInstance().songWithChartDao())
            .getAllSongWithCharts(includeUtage = true)
            .observe(this) { list ->
                dataList = list
                songsById = list.associateBy { it.songData.id }
                val existing = rawRecords
                if (!hasRequestedRecords) {
                    hasRequestedRecords = true
                    getRecord(list)
                } else if (existing != null) {
                    applySummaryToUi(existing, list, showMismatchAlert = false)
                }
            }
    }

    private fun getRecord(list: List<SongWithChartsEntity>) {
        if (proberSource == SOURCE_LXNS) {
            getLxnsRecord(list)
        } else {
            getDivingFishRecord(list)
        }
    }

    private fun getLxnsRecord(list: List<SongWithChartsEntity>) {
        val token = SpUtil.getLxnsUserToken()
        if (token.isBlank()) {
            uiState = uiState.copy(isLoading = false)
            Toast.makeText(this, R.string.vpn_please_bind_lxns, Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        lifecycleScope.launch {
            try {
                val (player, scores) = withContext(Dispatchers.IO) {
                    val playerInfo = runCatching {
                        LxnsClient.instance.fetchUserPlayer(token)
                    }.getOrNull()
                    val scoreList = LxnsClient.instance.fetchUserScores(token)
                    playerInfo to scoreList
                }
                player?.let {
                    SpUtil.saveLxnsAccount(token, it.friendCode, it.name, it.rating)
                }

                val convertRecord = LxnsRecordConverter.convert(scores, list)
                applyRecordsToUi(convertRecord, list)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(
                    this@ProberActivity,
                    e.message ?: "落雪查分请求出错，请检查个人密钥与网络",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                uiState = uiState.copy(isLoading = false)
            }
        }
    }

    @SuppressLint("CheckResult")
    private fun getDivingFishRecord(list: List<SongWithChartsEntity>) {
        val cookie = SpUtil.getCookie()
        if (cookie.isBlank()) {
            openDivingFishLogin()
            return
        }
        divingFishRequest?.dispose()
        divingFishRequest = MaimaiDataRequests.getRecords(cookie).subscribe({ json ->
            if (SpUtil.getCookie() != cookie) return@subscribe
            uiState = uiState.copy(isLoading = false)
            val hasStatus = json.asJsonObject.has("status")
            if (hasStatus && json.asJsonObject.get("status").asString == "error") {
                Toast.makeText(
                    this@ProberActivity,
                    "请求出错，请重新登录",
                    Toast.LENGTH_SHORT
                ).show()
                openDivingFishLogin()
                return@subscribe
            }

            if (Settings.getEnableDivingFishNickname()) {
                val hasNickname = json.asJsonObject.has("nickname")
                if (hasNickname) {
                    SpUtil.saveDivingFishNickname(json.asJsonObject.get("nickname").asString)
                } else {
                    SpUtil.saveDivingFishNickname("")
                }
            }

            if (json.asJsonObject.has("records")) {
                val convertRecord = JsonConvertToDb.convertRecord(json.asJsonObject.get("records"))
                applyRecordsToUi(convertRecord, list)
            }
        }, { error ->
            if (SpUtil.getCookie() != cookie) return@subscribe
            uiState = uiState.copy(isLoading = false)
            error.printStackTrace()
            Toast.makeText(this@ProberActivity, "请求出错，请重新登录", Toast.LENGTH_SHORT).show()
            openDivingFishLogin()
        })
    }

    private fun openDivingFishLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    private fun applyRecordsToUi(
        convertRecord: List<RecordEntity>,
        list: List<SongWithChartsEntity>
    ) {
        rawRecords = convertRecord
        // 详情页仍读取完整成绩，写入 Room 前不可过滤宴会场。
        lifecycleScope.launch {
            RecordRepository.getInstance(AppDataBase.getInstance().recordDao())
                .replaceAllRecord(convertRecord)
        }
        applySummaryToUi(convertRecord, list, showMismatchAlert = true)
    }

    private fun applySummaryToUi(
        convertRecord: List<RecordEntity>,
        list: List<SongWithChartsEntity>,
        showMismatchAlert: Boolean
    ) {
        val entitiesBySharedRecord = convertRecord.associateBy { it.toProberRecord() }
        val sharedRecords = convertRecord.map { it.toProberRecord() }
        val songMetas = list.map { it.toProberSongMeta() }

        val summary = ProberRules.buildSummary(
            records = sharedRecords,
            songs = songMetas,
            source = uiState.source,
            coverBaseUrl = MaimaiDataClient.IMAGE_BASE_URL
        )

        oldRating = summary.oldBest35.mapNotNull { entitiesBySharedRecord[it] }
        newRating = summary.newBest15.mapNotNull { entitiesBySharedRecord[it] }

        if (showMismatchAlert && summary.unmatchedRecords.isNotEmpty() && summary.alertRecords.isEmpty()) {
            Log.i(
                "ProberActivity",
                "Ignored ${summary.unmatchedRecords.size} unmatched LXNS records below B50 threshold"
            )
        }

        uiState = uiState.copy(
            oldBest35RatingSum = summary.oldBest35RatingSum,
            newBest15RatingSum = summary.newBest15RatingSum,
            oldVersionCards = summary.oldVersionCards,
            newVersionCards = summary.newVersionCards,
            mismatchPreview = if (showMismatchAlert) summary.mismatchPreviewText else uiState.mismatchPreview
        )
    }

    /** 共用绘制进度，生成后按工具栏入口打开预览或保存到相册。 */
    private fun createImage(preview: Boolean) {
        if (imageExportJob?.isActive == true) return
        val old = oldRating
        val current = newRating
        val songs = dataList
        val total = old.size + current.size
        if (total == 0) {
            Toast.makeText(this, R.string.best50_export_no_records, Toast.LENGTH_SHORT).show()
            return
        }

        val mode = if (preview) Best50ExportMode.PREVIEW else Best50ExportMode.SAVE
        imageExportJob = lifecycleScope.launch {
            uiState = uiState.copy(
                exportProgress = Best50ExportProgressState(
                    mode = mode,
                    rendered = 0,
                    total = total,
                    stage = Best50ExportStage.RENDERING,
                    cancelable = true
                )
            )

            val preferredNickname = if (proberSource == SOURCE_LXNS) {
                SpUtil.getLxnsPlayerName().takeIf { it.isNotBlank() }
            } else {
                null
            }
            try {
                val bitmap = CreateBest50.createBest50Bitmap(
                    this@ProberActivity, songs, old, current, preferredNickname
                ) { rendered ->
                    runOnUiThread {
                        val currentProgress = uiState.exportProgress
                        if (currentProgress != null) {
                            uiState = uiState.copy(
                                exportProgress = currentProgress.copy(rendered = rendered)
                            )
                        }
                    }
                }

                val stage = if (preview) {
                    Best50ExportStage.PREPARING_PREVIEW
                } else {
                    Best50ExportStage.SAVING
                }
                uiState = uiState.copy(
                    exportProgress = Best50ExportProgressState(
                        mode = mode,
                        rendered = total,
                        total = total,
                        stage = stage,
                        cancelable = false
                    )
                )

                val time = SimpleDateFormat("yyyyMMddHHmmss", Locale.CHINA).format(Date())
                val fileName = "best50_${time}"
                if (preview) {
                    val file = PictureUtils.saveCacheBitmap(this@ProberActivity, bitmap, "${fileName}_")
                        ?: error("Could not cache B50 preview")
                    PinchImageActivity.openPreview(this@ProberActivity, file, fileName)
                } else {
                    PictureUtils.savePicture(this@ProberActivity, bitmap, PictureUtils.imagePath, fileName)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("ProberActivity", "B50 export failed", error)
                Toast.makeText(this@ProberActivity, R.string.image_generation_error, Toast.LENGTH_SHORT).show()
            } finally {
                uiState = uiState.copy(exportProgress = null)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_SELECTED_TAB, uiState.selectedTab.name)
    }

    override fun onResume() {
        super.onResume()
        isResumed = true
    }

    override fun onPause() {
        isResumed = false
        super.onPause()
    }

    override fun onDestroy() {
        imageExportJob?.cancel()
        divingFishRequest?.dispose()
        super.onDestroy()
    }
}

package com.paperpig.maimaidata.ui.maimaidxprober

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.ActivityProberBinding
import com.paperpig.maimaidata.databinding.DialogBest50ExportBinding
import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.db.entity.RecordEntity
import com.paperpig.maimaidata.db.entity.SongWithChartsEntity
import com.paperpig.maimaidata.network.MaimaiDataRequests
import com.paperpig.maimaidata.network.lxns.LxnsClient
import com.paperpig.maimaidata.network.lxns.LxnsRecordConverter
import com.paperpig.maimaidata.quickupload.LxnsRecentScoreHelper
import com.paperpig.maimaidata.quickupload.ScoreWidgetProvider
import com.paperpig.maimaidata.repository.RecordRepository
import com.paperpig.maimaidata.repository.SongWithChartRepository
import com.paperpig.maimaidata.ui.BaseActivity
import com.paperpig.maimaidata.ui.songdetail.PinchImageActivity
import com.paperpig.maimaidata.utils.Constants
import com.paperpig.maimaidata.utils.ConvertUtils
import com.paperpig.maimaidata.utils.CreateBest50
import com.paperpig.maimaidata.utils.JsonConvertToDb
import com.paperpig.maimaidata.utils.PermissionHelper
import com.paperpig.maimaidata.utils.PictureUtils
import com.paperpig.maimaidata.utils.SpUtil
import com.paperpig.maimaidata.widgets.Settings
import io.reactivex.disposables.Disposable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


class ProberActivity : BaseActivity<ActivityProberBinding>() {

    companion object {
        const val EXTRA_PROBER_SOURCE = "extra_prober_source"
        const val SOURCE_DIVING_FISH = "diving_fish"
        const val SOURCE_LXNS = "lxns"

        fun actionStart(context: Context, source: String = SOURCE_DIVING_FISH) {
            val intent = Intent(context, ProberActivity::class.java).apply {
                putExtra(EXTRA_PROBER_SOURCE, source)
            }
            context.startActivity(intent)
        }
    }

    private var proberSource: String = SOURCE_DIVING_FISH
    private lateinit var proberVersionAdapter: ProberVersionAdapter
    private var recordList = listOf<RecordEntity>()
    private var oldRating = listOf<RecordEntity>()
    private var newRating = listOf<RecordEntity>()
    private var dataList = listOf<SongWithChartsEntity>()
    private var imageExportJob: Job? = null
    private var divingFishRequest: Disposable? = null

    private lateinit var permissionHelper: PermissionHelper

    val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            permissionHelper.onRequestPermissionsResult(result)
        }

    override fun inflateBinding() = ActivityProberBinding.inflate(layoutInflater)

    override fun topInsetTargetView(): View = binding.toolbarLayout.toolbar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        proberSource = intent.getStringExtra(EXTRA_PROBER_SOURCE) ?: SOURCE_DIVING_FISH
        if (proberSource == SOURCE_DIVING_FISH && SpUtil.getCookie().isBlank()) {
            openDivingFishLogin()
            return
        }

        setSupportActionBar(binding.toolbarLayout.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
        }
        supportActionBar?.title = if (proberSource == SOURCE_LXNS) {
            getString(R.string.lxns_prober)
        } else {
            getString(R.string.diving_fish_prober)
        }
        binding.oldVersionRdoBtn.text = String.format(getString(R.string.old_version_35), 0)
        binding.newVersionRdoBtn.text = String.format(getString(R.string.new_version_15), 0)

        permissionHelper = PermissionHelper.with(this)


        SongWithChartRepository.getInstance(AppDataBase.getInstance().songWithChartDao())
            .getAllSongWithCharts(includeUtage = true).observe(this) {
                dataList = it
                setData(dataList)
            }

    }

    private fun setData(list: List<SongWithChartsEntity>) {
        binding.proberVp.apply {
            proberVersionAdapter = ProberVersionAdapter(list)
            adapter = proberVersionAdapter
            registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    if (position == 0) {
                        binding.oldVersionRdoBtn.isChecked = true
                        binding.oldVersionIndicator.visibility = View.VISIBLE
                        binding.newVersionIndicator.visibility = View.GONE
                    } else {
                        binding.newVersionRdoBtn.isChecked = true
                        binding.oldVersionIndicator.visibility = View.GONE
                        binding.newVersionIndicator.visibility = View.VISIBLE
                    }
                }
            })
        }

        binding.versionGroup.setOnCheckedChangeListener { _, i ->
            when (i) {
                R.id.old_version_rdo_btn -> {
                    binding.proberVp.currentItem = 0
                    binding.oldVersionIndicator.visibility = View.VISIBLE
                    binding.newVersionIndicator.visibility = View.GONE
                }

                R.id.new_version_rdo_btn -> {
                    binding.proberVp.currentItem = 1
                    binding.oldVersionIndicator.visibility = View.GONE
                    binding.newVersionIndicator.visibility = View.VISIBLE
                }
            }
        }

        binding.refreshLayout.apply {
            isEnabled = false
            isRefreshing = true
            setColorSchemeResources(R.color.colorPrimary)
        }

        getRecord(list)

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
            binding.refreshLayout.isRefreshing = false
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

                // 非阻塞在后台补全最近游玩单局历史并刷新桌面小组件（不阻塞主成绩页展示）
                if (ScoreWidgetProvider.hasActiveWidgets(this@ProberActivity)) {
                    lifecycleScope.launch(Dispatchers.IO) {
                        runCatching {
                            LxnsRecentScoreHelper.enrichAndSaveFromScores(
                                this@ProberActivity,
                                token,
                                scores,
                                list
                            )
                            ScoreWidgetProvider.refreshAll(this@ProberActivity)
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(
                    this@ProberActivity,
                    e.message ?: "落雪查分请求出错，请检查个人密钥与网络",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                binding.refreshLayout.isRefreshing = false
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
        divingFishRequest = MaimaiDataRequests.getRecords(cookie).subscribe({ it ->
            if (SpUtil.getCookie() != cookie) return@subscribe
            binding.refreshLayout.isRefreshing = false
            val hasStatus = it.asJsonObject.has("status")
            if (hasStatus) {
                if (it.asJsonObject.get("status").asString == "error") {
                    Toast.makeText(
                        this@ProberActivity, "请求出错，请重新登录", Toast.LENGTH_SHORT
                    ).show()
                    openDivingFishLogin()
                    return@subscribe
                }
            }

            if (Settings.getEnableDivingFishNickname()) {
                val hasNickname = it.asJsonObject.has("nickname")
                if (hasNickname) {
                    SpUtil.saveDivingFishNickname(it.asJsonObject.get("nickname").asString)
                } else {
                    SpUtil.saveDivingFishNickname("")
                }
            }

            val hasRecords = it.asJsonObject.has("records")
            if (hasRecords) {
                val convertRecord = JsonConvertToDb.convertRecord(it.asJsonObject.get("records"))
                applyRecordsToUi(convertRecord, list)
            }
        }, { error ->
            if (SpUtil.getCookie() != cookie) return@subscribe
            binding.refreshLayout.isRefreshing = false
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
        lifecycleScope.launch {
            RecordRepository.getInstance(AppDataBase.getInstance().recordDao())
                .replaceAllRecord(convertRecord)
        }

        // 详情页仍读取完整成绩，查分器只检查和显示常规谱面的成绩。
        val songsById = list.associateBy { it.songData.id }
        recordList = convertRecord.filterNot { record ->
            val song = songsById[record.songId]?.songData
            if (song != null) song.genre == Constants.GENRE_UTAGE
            else record.songId >= Constants.UTAGE_ID_THRESHOLD
        }
        proberVersionAdapter.setData(recordList)

        oldRating = recordList.sortedByDescending {
            it.ra
        }.filter {
            val song = songsById[it.songId]?.songData
            song != null && song.genre != Constants.GENRE_UTAGE && !song.isNew
        }.take(35)
        newRating = recordList.sortedByDescending {
            it.ra
        }.filter {
            val song = songsById[it.songId]?.songData
            song != null && song.genre != Constants.GENRE_UTAGE && song.isNew
        }.take(15)

        val unmatchedRecords = recordList.filter { songsById[it.songId] == null }
        val alertRecords = if (proberSource == SOURCE_LXNS) {
            val b50Incomplete = oldRating.size < 35 || newRating.size < 15
            val minThreshold = if (b50Incomplete) 0 else minOf(oldRating.last().ra, newRating.last().ra)
            unmatchedRecords.filter { it.ra > 0 && (b50Incomplete || it.ra >= minThreshold) }
        } else {
            unmatchedRecords
        }
        if (unmatchedRecords.isNotEmpty() && alertRecords.isEmpty()) {
            Log.i("ProberActivity", "Ignored ${unmatchedRecords.size} unmatched LXNS records below B50 threshold")
        }
        if (alertRecords.isNotEmpty()) {
            val missingTitles = alertRecords.distinctBy { it.songId }
                .map { it.title.ifBlank { "#${it.songId}" } }
            val preview = missingTitles.take(5).joinToString("、")
            val suffix = if (missingTitles.size > 5) " 等共 ${missingTitles.size} 首" else ""
            val content = "${getString(R.string.mismatching_data_content)}\n\n未匹配曲目：$preview$suffix"
            MaterialAlertDialogBuilder(this@ProberActivity)
                .setTitle(R.string.mismatching_data_title)
                .setMessage(content)
                .setPositiveButton(R.string.common_confirm, null)
                .show()
        }

        binding.oldVersionRdoBtn.text = String.format(
            getString(R.string.old_version_35), oldRating.sumOf {
                ConvertUtils.achievementToRating(
                    Math.round(it.ds * 10).toInt(),
                    Math.round(it.achievements * 10000).toInt(),
                    it.isAp()
                )
            })
        binding.newVersionRdoBtn.text = String.format(
            getString(R.string.new_version_15), newRating.sumOf {
                ConvertUtils.achievementToRating(
                    Math.round(it.ds * 10).toInt(),
                    Math.round(it.achievements * 10000).toInt(),
                    it.isAp()
                )
            })
    }


    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.share_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            android.R.id.home -> finish()

            // 查看只需要应用缓存，直接生成图片。
            R.id.menu_view_image -> createImage(preview = true)

            R.id.menu_share -> permissionHelper.registerLauncher(requestPermissionLauncher)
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
        }

        return true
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

        imageExportJob = lifecycleScope.launch {
            val progress = DialogBest50ExportBinding.inflate(layoutInflater)
            if (preview) progress.exportTitle.setText(R.string.best50_preview_title)
            progress.exportProgress.max = total
            progress.exportCount.text = getString(R.string.best50_export_count, 0, total)
            val exportJob = coroutineContext.job
            val dialog = MaterialAlertDialogBuilder(this@ProberActivity)
                .setView(progress.root)
                .setOnCancelListener { exportJob.cancel() }
                .create()
            dialog.setCanceledOnTouchOutside(false)
            dialog.show()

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
                        if (dialog.isShowing) {
                            progress.exportProgress.setProgressCompat(rendered, true)
                            progress.exportCount.text =
                                getString(R.string.best50_export_count, rendered, total)
                        }
                    }
                }
                dialog.setCancelable(false)
                val time = SimpleDateFormat("yyyyMMddHHmmss", Locale.CHINA).format(Date())
                val fileName = "best50_${time}"
                // 预览先写入应用缓存，保留原图供大图页缩放、保存和分享。
                if (preview) {
                    progress.exportStatus.setText(R.string.best50_preview_preparing)
                    val file = PictureUtils.saveCacheBitmap(this@ProberActivity, bitmap, "${fileName}_")
                        ?: error("Could not cache B50 preview")
                    PinchImageActivity.openPreview(this@ProberActivity, file, fileName)
                } else {
                    progress.exportStatus.setText(R.string.best50_export_saving)
                    PictureUtils.savePicture(this@ProberActivity, bitmap, PictureUtils.imagePath, fileName)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("ProberActivity", "B50 export failed", error)
                Toast.makeText(this@ProberActivity, R.string.image_generation_error, Toast.LENGTH_SHORT).show()
            } finally {
                dialog.dismiss()
            }
        }
    }


    override fun onResume() {
        super.onResume()
        binding.maimaiBgView.resumeAnimation()
    }

    override fun onDestroy() {
        divingFishRequest?.dispose()
        super.onDestroy()
    }

    override fun onPause() {
        super.onPause()
        binding.maimaiBgView.pauseAnimation()
    }


}
package com.paperpig.maimaidata.repository

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.paperpig.maimaidata.db.AppDataBase
import com.paperpig.maimaidata.model.SongData
import com.paperpig.maimaidata.utils.DownloadUtils
import com.paperpig.maimaidata.utils.SpUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

object SongDataRepository {
    sealed interface UpdateProgress {
        data class Downloading(
            val percent: Int? = null,
            val downloadedBytes: Long = 0L,
            val totalBytes: Long? = null
        ) : UpdateProgress
        data object Applying : UpdateProgress
    }

    private val updateScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var updateJob: Job? = null
    private val progress = MutableStateFlow<UpdateProgress?>(null)
    val updateProgress = progress.asStateFlow()

    /** 使用应用级作用域更新曲库，离开页面后仍可完成，并防止同一时间重复更新。 */
    @Synchronized
    fun updateInBackground(
        context: Context,
        url: String,
        version: String,
        onResult: (Boolean) -> Unit
    ) {
        if (updateJob?.isActive == true || SpUtil.getDataVersion() >= version) return
        val file = File(context.applicationContext.cacheDir, "songdata-update.json")
        updateJob = updateScope.launch {
            progress.value = UpdateProgress.Downloading()
            val success = try {
                // 先校验暂存的曲库，事务提交后再记录数据版本。
                DownloadUtils.downloadFile(url, file) { downloaded, total, percent ->
                    // 保留实际字节数；服务端未提供总大小时只显示已下载的大小。
                    progress.value = UpdateProgress.Downloading(
                        percent = percent.takeIf { it >= 0 },
                        downloadedBytes = downloaded,
                        totalBytes = total.takeIf { it > 0L }
                    )
                }
                progress.value = UpdateProgress.Applying
                val songs = file.bufferedReader().use {
                    Gson().fromJson<List<SongData>>(it, object : TypeToken<List<SongData>>() {}.type)
                }
                check(!songs.isNullOrEmpty()) { "Downloaded song data is empty" }
                SongWithChartRepository.getInstance(AppDataBase.getInstance().songWithChartDao())
                    .updateDatabase(songs)
                SpUtil.setDataVersion(version)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("SongDataRepository", "Failed to update song data", e)
                false
            } finally {
                file.delete()
                progress.value = null
            }
            withContext(Dispatchers.Main) { onResult(success) }
        }
    }
}
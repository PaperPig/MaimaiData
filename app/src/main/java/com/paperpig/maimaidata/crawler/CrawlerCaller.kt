package com.paperpig.maimaidata.crawler

import android.content.Intent
import com.paperpig.maimaidata.MaimaiDataApplication
import com.paperpig.maimaidata.network.server.HttpServerService
import com.paperpig.maimaidata.network.vpn.core.LocalVpnService
import com.paperpig.maimaidata.quickupload.ScoreWidgetProvider
import com.paperpig.maimaidata.utils.SpUtil
import com.paperpig.maimaidata.widgets.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.IOException

object CrawlerCaller {
    private var listener: WechatCrawlerListener? = null

    fun getWechatAuthUrl(): String? {
        return try {
            val crawler = WechatCrawler()
            crawler.getWechatAuthUrl()
        } catch (error: IOException) {
            writeLog("获取微信登录url时出现错误:")
            onError(error)
            null
        }
    }

    @JvmStatic
    fun writeLog(text: String) {
        CoroutineScope(Dispatchers.Main).launch {
            listener?.onMessageReceived(text)
        }
    }

    @JvmStatic
    fun startAuth() {
        CoroutineScope(Dispatchers.Main).launch {
            listener?.onStartAuth()
        }
    }

    @JvmStatic
    fun finishUpdate() {
        stopHttpServerSafely()
        runCatching { ScoreWidgetProvider.refreshAll(MaimaiDataApplication.instance) }
        CoroutineScope(Dispatchers.Main).launch {
            listener?.onFinishUpdate()
        }
    }

    @JvmStatic
    fun onError(e: Exception) {
        stopHttpServerSafely()
        CoroutineScope(Dispatchers.Main).launch {
            listener?.onError(e)
        }
    }

    private fun stopHttpServerSafely() {
        runCatching {
            val app = MaimaiDataApplication.instance
            app.stopService(Intent(app, HttpServerService::class.java))
        }
    }

    fun fetchData(authUrl: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Thread.sleep(3000)
                LocalVpnService.IsRunning = false
                Thread.sleep(3000)
            } catch (e: InterruptedException) {
                onError(e)
            }
            try {
                val target = Settings.getProberUploadTarget()
                val uploadDivingFish = target.includesDivingFish() && SpUtil.getUserName().isNotEmpty()
                val lxnsUserToken = SpUtil.getLxnsUserToken()
                val uploadLxns = target.includesLxns() && lxnsUserToken.isNotBlank()

                val crawler = WechatCrawler()
                crawler.fetchAndUploadData(
                    SpUtil.getUserName(),
                    SpUtil.getPassword(),
                    getDifficulties(),
                    authUrl,
                    uploadDivingFish,
                    uploadLxns,
                    lxnsUserToken
                )
            } catch (e: IOException) {
                onError(e)
            }
        }
    }

    fun setOnWechatCrawlerListener(listener: WechatCrawlerListener) {
        this.listener = listener
    }

    fun removeOnWechatCrawlerListener() {
        this.listener = null
    }

    private fun getDifficulties(): Set<Int> {
        return Settings.getUpdateDifficulty()
    }
}
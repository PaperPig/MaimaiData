package com.paperpig.maimaidata.quickupload

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.network.server.HttpServer
import com.paperpig.maimaidata.network.server.HttpServerService
import com.paperpig.maimaidata.network.vpn.core.LocalVpnService
import com.paperpig.maimaidata.utils.SpUtil
import com.paperpig.maimaidata.widgets.Settings
import kotlin.random.Random

object QuickUploadBridge {

    private const val TAG = "QuickUploadBridge"
    private const val WECHAT_PACKAGE = "com.tencent.mm"
    private const val WECHAT_LAUNCHER_CLASS = "com.tencent.mm.ui.LauncherUI"
    private const val RANDOM_URL_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"

    /**
     * 返回 MaimaiData 当前本地 VPN 与 HTTP 传分代理是否均在运行
     */
    fun isProxyRunning(context: Context): Boolean {
        return LocalVpnService.IsRunning && HttpServerService.IsRunning
    }

    /**
     * 启动 MaimaiData 现有的本地传分 VPN 服务与本地 HTTP 跳转服务。
     * 复用 RatingFragment 中已保存的传分目标（水鱼/落雪）与账号校验逻辑。
     *
     * @return 账号配置完整并成功发起启动返回 true，否则弹出提示并返回 false
     */
    fun startProxy(context: Context): Boolean {
        val target = Settings.getProberUploadTarget()
        val missingDivingFish = target.includesDivingFish() && SpUtil.getUserName().isEmpty()
        val missingLxns = target.includesLxns() && !SpUtil.hasLxnsBound()

        when {
            missingDivingFish && missingLxns -> {
                Toast.makeText(
                    context,
                    context.getString(R.string.vpn_please_login_both),
                    Toast.LENGTH_SHORT
                ).show()
                return false
            }

            missingDivingFish -> {
                Toast.makeText(
                    context,
                    context.getString(R.string.vpn_please_login),
                    Toast.LENGTH_SHORT
                ).show()
                return false
            }

            missingLxns -> {
                Toast.makeText(
                    context,
                    context.getString(R.string.vpn_please_bind_lxns),
                    Toast.LENGTH_SHORT
                ).show()
                return false
            }
        }

        return try {
            context.startService(Intent(context, LocalVpnService::class.java))
            context.startService(Intent(context, HttpServerService::class.java))
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start proxy services", e)
            stopProxy(context)
            Toast.makeText(context, R.string.quick_upload_start_failed, Toast.LENGTH_SHORT).show()
            false
        }
    }

    /**
     * 停止 MaimaiData 现有的本地传分 VPN 服务与本地 HTTP 跳转服务
     */
    fun stopProxy(context: Context) {
        LocalVpnService.IsRunning = false
        runCatching { context.stopService(Intent(context, LocalVpnService::class.java)) }
        runCatching { context.stopService(Intent(context, HttpServerService::class.java)) }
        ScoreUploadTileService.requestUpdate(context)
        ScoreWidgetProvider.refreshAll(context)
    }

    /**
     * 生成 MaimaiData 微信传分要粘贴的本地代理触发链接
     * 复用 RatingFragment.createLinkUrl() 的逻辑（http://127.0.0.2:8284/<random>）
     */
    fun getUploadAuthUrl(context: Context): String {
        val randomPath = (1..10)
            .map { RANDOM_URL_CHARS[Random.nextInt(RANDOM_URL_CHARS.length)] }
            .joinToString("")
        return "http://127.0.0.2:${HttpServer.Port}/$randomPath"
    }

    /**
     * 复制授权链接并跳转到微信
     */
    fun copyUrlAndLaunchWeChat(context: Context) {
        val url = getUploadAuthUrl(context)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("MaimaiUploadUrl", url))

        val launchIntent = context.packageManager.getLaunchIntentForPackage(WECHAT_PACKAGE)
            ?: Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(WECHAT_PACKAGE, WECHAT_LAUNCHER_CLASS)
            }

        try {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            Toast.makeText(context, R.string.quick_upload_wechat_launched, Toast.LENGTH_SHORT).show()
            context.startActivity(launchIntent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.quick_upload_wechat_missing, Toast.LENGTH_LONG).show()
        }
    }
}

package com.paperpig.maimaidata.quickupload

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.view.LayoutInflater
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.crawler.WahlapRecordPageParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 真机无损集成测试：不修改或清除任何已登录账号数据，
 * 校验快捷传分 Activity、下拉磁贴服务、桌面小组件注册与布局/预览图渲染、以及真机刷新流程。
 */
@RunWith(AndroidJUnit4::class)
class QuickUploadInstrumentedTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun quickUploadActivity_resolvesActionStartUpload() {
        val intent = Intent(QuickUploadActivity.ACTION_START_UPLOAD).apply {
            setPackage(context.packageName)
        }
        val resolved = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        assertNotNull("QuickUploadActivity 应能响应 ACTION_START_UPLOAD", resolved)
        assertEquals(QuickUploadActivity::class.java.name, resolved?.activityInfo?.name)
        assertTrue("QuickUploadActivity 应为 exported", resolved?.activityInfo?.exported == true)
    }

    @Test
    fun scoreUploadTileService_isRegisteredWithDerakkumaIcon() {
        val component = ComponentName(context, ScoreUploadTileService::class.java)
        val serviceInfo = context.packageManager.getServiceInfo(component, 0)
        assertEquals(android.Manifest.permission.BIND_QUICK_SETTINGS_TILE, serviceInfo.permission)
        assertTrue(serviceInfo.exported)
        assertEquals(context.getString(R.string.qs_tile_label), serviceInfo.loadLabel(context.packageManager).toString())

        val icon = ContextCompat.getDrawable(context, R.drawable.ic_qs_quick_upload)
        assertNotNull("单色迪拉熊磁贴图标应能正常加载", icon)
    }

    @Test
    fun scoreWidgetProvider_isRegisteredAndPreviewLayoutInflatesCleanly() {
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, ScoreWidgetProvider::class.java)
        val providerInfo = manager.installedProviders.firstOrNull { it.provider == component }
        assertNotNull("ScoreWidgetProvider 应已注册到系统 AppWidgetManager", providerInfo)
        assertEquals(R.layout.widget_score_quick_upload, providerInfo?.initialLayout)
        assertEquals(R.drawable.widget_score_preview_image, providerInfo?.previewImage)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            assertEquals(R.layout.widget_score_quick_upload_preview, providerInfo?.previewLayout)
        }

        // 校验运行态布局与三首白谱 15.0 理论 AP+ 预览布局均可正常 inflate
        val inflater = LayoutInflater.from(context)
        val mainView = inflater.inflate(R.layout.widget_score_quick_upload, null)
        assertNotNull(mainView.findViewById<TextView>(R.id.widget_title_1))
        assertNotNull(mainView.findViewById<ImageView>(R.id.widget_cover_1))

        val previewView = inflater.inflate(R.layout.widget_score_quick_upload_preview, null)
        assertNotNull(previewView)
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.widget_preview_pandora))
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.widget_preview_tsunagite))
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.widget_preview_xaleid))
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.bg_widget_diff_rem))
    }

    @Test
    fun quickUploadBridge_generatesValidLocalProxyUrl() {
        val url = QuickUploadBridge.getUploadAuthUrl(context)
        assertTrue(
            "授权链接应为本地代理随机地址: $url",
            Regex("""^http://127\.0\.0\.2:8284/[A-Za-z0-9]{10}$""").matches(url)
        )
    }

    @Test
    fun scoreWidgetRefresh_executesCleanlyWithoutCrashing() {
        // 对当前真机上已放置的桌面小组件触发一次真实刷新，并验证无异常崩溃
        ScoreWidgetProvider.refreshAll(context)
        Thread.sleep(2500)

        // 顺带验证 Wahlap 日期解析在真机运行环境（Asia/Shanghai）正常
        val millis = WahlapRecordPageParser.parseWahlapDateMillis("2027/01/01 16:23")
        assertTrue(millis > 0L)
    }
}

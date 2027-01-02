package com.paperpig.maimaidata.ui.about

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.paperpig.maimaidata.BuildConfig
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.network.MaimaiDataRequests
import com.paperpig.maimaidata.shared.settings.AboutInfo
import com.paperpig.maimaidata.shared.settings.AppSettingsValues
import com.paperpig.maimaidata.shared.settings.SettingsDestination
import com.paperpig.maimaidata.shared.settings.SettingsFlowScreen
import com.paperpig.maimaidata.shared.update.AppUpdateInfo
import com.paperpig.maimaidata.utils.SpUtil
import com.paperpig.maimaidata.utils.enableAppEdgeToEdge
import com.paperpig.maimaidata.widgets.Settings
import io.reactivex.disposables.Disposable
import java.text.SimpleDateFormat
import java.util.Locale

class SettingsActivity : AppCompatActivity() {

    private var updateCheck: Disposable? = null
    private var settingsState by mutableStateOf(AppSettingsValues())
    private var aboutInfoState by mutableStateOf(
        AboutInfo(
            appVersion = BuildConfig.VERSION_NAME,
            localDataVersion = "",
            chartStatsUpdatedAt = ""
        )
    )
    private var isCheckingUpdate by mutableStateOf(false)
    private var pendingUpdate by mutableStateOf<AppUpdateInfo?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableAppEdgeToEdge(
            lightNavigationBar = true,
            lightStatusBar = false
        )
        settingsState = loadSettings()
        aboutInfoState = loadAboutInfo()

        setContent {
            var destination by rememberSaveable { mutableStateOf(SettingsDestination.SETTINGS) }

            BackHandler(enabled = destination == SettingsDestination.ABOUT) {
                destination = SettingsDestination.SETTINGS
            }

            SettingsFlowScreen(
                destination = destination,
                onDestinationChange = { destination = it },
                settings = settingsState,
                aboutInfo = aboutInfoState,
                isCheckingUpdate = isCheckingUpdate,
                pendingUpdate = pendingUpdate,
                onEnableShowAliasChange = { enabled ->
                    settingsState = settingsState.copy(enableShowAlias = enabled)
                    Settings.setEnableShowAlias(enabled)
                },
                onEnableAliasSearchChange = { enabled ->
                    settingsState = settingsState.copy(enableAliasSearch = enabled)
                    Settings.setEnableAliasSearch(enabled)
                },
                onEnableCharterSearchChange = { enabled ->
                    settingsState = settingsState.copy(enableCharterSearch = enabled)
                    Settings.setEnableCharterSearch(enabled)
                },
                onEnableDivingFishNicknameChange = { enabled ->
                    settingsState = settingsState.copy(enableDivingFishNickname = enabled)
                    Settings.setEnableDivingFishNickname(enabled)
                },
                onNicknameChange = { nickname ->
                    settingsState = settingsState.copy(nickname = nickname)
                    Settings.setNickname(nickname)
                },
                onCheckAppUpdate = ::checkAppUpdate,
                onDownloadUpdate = ::openUrl,
                onIgnoreUpdate = { version -> SpUtil.ignoreAppVersion(version) },
                onDismissUpdateDialog = { pendingUpdate = null },
                onOpenUrl = ::openUrl,
                onNavigateBack = { finish() }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        aboutInfoState = loadAboutInfo()
    }

    override fun onDestroy() {
        updateCheck?.dispose()
        super.onDestroy()
    }

    private fun loadSettings(): AppSettingsValues = AppSettingsValues(
        enableShowAlias = Settings.getEnableShowAlias(),
        enableAliasSearch = Settings.getEnableAliasSearch(),
        enableCharterSearch = Settings.getEnableCharterSearch(),
        enableDivingFishNickname = Settings.getEnableDivingFishNickname(),
        nickname = Settings.getNickname()
    )

    private fun loadAboutInfo(): AboutInfo {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        return AboutInfo(
            appVersion = BuildConfig.VERSION_NAME,
            localDataVersion = SpUtil.getDataVersion(),
            chartStatsUpdatedAt = formatter.format(SpUtil.getLastUpdateChartStats())
        )
    }

    /** 查询可安装的应用版本，并反馈检查结果。 */
    private fun checkAppUpdate() {
        if (isCheckingUpdate) return
        isCheckingUpdate = true
        updateCheck?.dispose()
        updateCheck = MaimaiDataRequests.fetchUpdateInfo()
            .doFinally { isCheckingUpdate = false }
            .subscribe({ update ->
                if (isFinishing || isDestroyed) return@subscribe
                if (update.hasAppUpdate(BuildConfig.VERSION_NAME)) {
                    pendingUpdate = AppUpdateInfo(
                        version = update.version.orEmpty().trim(),
                        downloadUrl = update.url.orEmpty().trim(),
                        releaseNotes = update.info
                    )
                } else {
                    Toast.makeText(this, R.string.settings_app_is_latest, Toast.LENGTH_SHORT).show()
                }
            }, {
                if (isFinishing || isDestroyed) return@subscribe
                Toast.makeText(this, R.string.settings_check_update_failed, Toast.LENGTH_SHORT).show()
            })
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url.trim())))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.open_browser_failed, Toast.LENGTH_SHORT).show()
        }
    }
}

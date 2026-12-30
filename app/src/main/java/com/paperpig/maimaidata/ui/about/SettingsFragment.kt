package com.paperpig.maimaidata.ui.about

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.preference.EditTextPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.paperpig.maimaidata.BuildConfig
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.network.MaimaiDataRequests
import com.paperpig.maimaidata.utils.applyBottomSystemBarsPadding
import io.reactivex.disposables.Disposable

class SettingsFragment : PreferenceFragmentCompat() {

    private var updateCheck: Disposable? = null
    private var updateDialog: AlertDialog? = null

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.settings_preferences, rootKey)
        findPreference<EditTextPreference>("nickname")?.summaryProvider =
            EditTextPreference.SimpleSummaryProvider.getInstance()
        // 手动检查始终显示可更新的版本，包括首页曾忽略的版本。
        findPreference<Preference>("check_app_update")?.setOnPreferenceClickListener { preference ->
            checkAppUpdate(preference)
            true
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        listView.apply {
            clipToPadding = false
            applyBottomSystemBarsPadding(includeIme = true, includeHorizontal = true)
        }
    }

    /** 查询可安装的应用版本，并反馈检查结果。 */
    private fun checkAppUpdate(preference: Preference) {
        preference.isEnabled = false
        preference.setSummary(R.string.settings_checking_update)
        updateCheck = MaimaiDataRequests.fetchUpdateInfo()
            .doFinally {
                preference.isEnabled = true
                preference.summary = null
            }
            .subscribe({ update ->
                val context = context ?: return@subscribe
                if (update.hasAppUpdate(BuildConfig.VERSION_NAME)) {
                    updateDialog = AppUpdateDialog.show(context, update)
                } else {
                    Toast.makeText(context, R.string.settings_app_is_latest, Toast.LENGTH_SHORT).show()
                }
            }, {
                context?.let { context ->
                    Toast.makeText(context, R.string.settings_check_update_failed, Toast.LENGTH_SHORT).show()
                }
            })
    }

    // 离开设置页时停止检查，避免更新结果弹到其他页面。
    override fun onDestroyView() {
        updateCheck?.dispose()
        updateDialog?.dismiss()
        super.onDestroyView()
    }
}
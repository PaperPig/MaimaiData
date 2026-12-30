package com.paperpig.maimaidata.ui.about

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.model.AppUpdateModel
import com.paperpig.maimaidata.utils.SpUtil

object AppUpdateDialog {
    /** 共用版本更新弹窗，首页提醒和手动检查使用相同的下载与忽略操作。 */
    fun show(context: Context, update: AppUpdateModel): AlertDialog {
        val version = update.version.orEmpty().trim()
        val message = (update.info ?: context.getString(R.string.maimai_data_update_default_content))
            .replace("\\n", "\n")
        return MaterialAlertDialogBuilder(context)
            .setTitle(context.getString(R.string.maimai_data_update_title, version))
            .setMessage(message)
            .setPositiveButton(R.string.maimai_data_update_download) { _, _ ->
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.url.orEmpty().trim())))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(context, R.string.open_browser_failed, Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.common_cancel, null)
            .setNeutralButton(R.string.maimai_data_update_ignore) { _, _ ->
                SpUtil.ignoreAppVersion(version)
            }
            .show()
    }
}

package com.paperpig.maimaidata.quickupload

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.paperpig.maimaidata.R

class ScoreUploadTileService : TileService() {

    companion object {
        @JvmStatic
        fun requestUpdate(context: Context) {
            try {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, ScoreUploadTileService::class.java)
                )
            } catch (_: Exception) {
            }
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        val action = Runnable { handleTileClick() }
        if (isLocked) {
            unlockAndRun(action)
        } else {
            action.run()
        }
    }

    private fun handleTileClick() {
        if (QuickUploadBridge.isProxyRunning(this)) {
            QuickUploadBridge.stopProxy(this)
            refreshTileState(forceRunning = false)
            Toast.makeText(this, R.string.quick_upload_proxy_stopped, Toast.LENGTH_SHORT).show()
            return
        }

        val intent = Intent(this, QuickUploadActivity::class.java).apply {
            action = QuickUploadActivity.ACTION_START_UPLOAD
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun refreshTileState(forceRunning: Boolean? = null) {
        val tile = qsTile ?: return
        val running = forceRunning ?: QuickUploadBridge.isProxyRunning(this)
        tile.label = getString(R.string.qs_tile_label)
        tile.state = if (running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(
                if (running) R.string.qs_tile_subtitle_running
                else R.string.qs_tile_subtitle_idle
            )
        }
        tile.updateTile()
    }
}

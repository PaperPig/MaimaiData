package com.paperpig.maimaidata.quickupload

import android.app.Activity
import android.net.VpnService
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.paperpig.maimaidata.R

class QuickUploadActivity : ComponentActivity() {

    companion object {
        const val ACTION_START_UPLOAD = "com.paperpig.maimaidata.ACTION_START_UPLOAD"
    }

    private val vpnConsentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            startProxyAndJump()
        } else {
            Toast.makeText(this, R.string.quick_upload_vpn_denied, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (QuickUploadBridge.isProxyRunning(this)) {
            QuickUploadBridge.copyUrlAndLaunchWeChat(this)
            finish()
            return
        }

        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent != null) {
            vpnConsentLauncher.launch(prepareIntent)
        } else {
            startProxyAndJump()
        }
    }

    private fun startProxyAndJump() {
        if (QuickUploadBridge.startProxy(this)) {
            ScoreUploadTileService.requestUpdate(this)
            QuickUploadBridge.copyUrlAndLaunchWeChat(this)
        }
        finish()
    }
}

package com.paperpig.maimaidata.ui.finaletodx

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import com.paperpig.maimaidata.shared.finaletodx.FinaleToDxScreen
import com.paperpig.maimaidata.utils.enableAppEdgeToEdge

class FinaleToDxActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableAppEdgeToEdge(
            lightNavigationBar = true,
            lightStatusBar = false
        )
        setContent {
            FinaleToDxScreen(onNavigateBack = { finish() })
        }
    }
}

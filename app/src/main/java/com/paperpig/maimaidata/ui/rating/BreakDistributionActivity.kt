package com.paperpig.maimaidata.ui.rating

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import com.paperpig.maimaidata.shared.breakdistribution.BreakDistributionScreen
import com.paperpig.maimaidata.utils.enableAppEdgeToEdge

class BreakDistributionActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableAppEdgeToEdge(
            lightNavigationBar = true,
            lightStatusBar = false
        )
        setContent {
            BreakDistributionScreen(onNavigateBack = { finish() })
        }
    }
}

package com.paperpig.maimaidata.ui.rating

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import com.paperpig.maimaidata.shared.rating.RatingCalculatorScreen
import com.paperpig.maimaidata.utils.enableAppEdgeToEdge

/**
 * 独立 Rating 计算工具页：承载共享 Compose 页面，支持目标 Rating 推荐配置与单曲 Rating 实时测算。
 */
class RatingCalculatorActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableAppEdgeToEdge(
            lightNavigationBar = true,
            lightStatusBar = false
        )
        setContent {
            RatingCalculatorScreen(onNavigateBack = { finish() })
        }
    }
}

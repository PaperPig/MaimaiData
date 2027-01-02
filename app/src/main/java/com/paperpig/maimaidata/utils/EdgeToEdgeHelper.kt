package com.paperpig.maimaidata.utils

import android.graphics.Color
import android.os.Build
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity

/**
 * 统一启用 Edge-to-Edge 透明状态栏与手势条/导航栏沉浸适配。
 * 默认配置适配「主题色顶栏 + 浅色底/白底页面」。
 */
fun AppCompatActivity.enableAppEdgeToEdge(
    lightNavigationBar: Boolean = true,
    lightStatusBar: Boolean = false
) {
    val statusBarStyle = if (lightStatusBar) {
        SystemBarStyle.light(Color.TRANSPARENT, Color.argb(0x33, 0x00, 0x00, 0x00))
    } else {
        SystemBarStyle.dark(Color.TRANSPARENT)
    }
    val navigationBarStyle = if (lightNavigationBar) {
        SystemBarStyle.light(Color.TRANSPARENT, Color.argb(0x33, 0x00, 0x00, 0x00))
    } else {
        SystemBarStyle.dark(Color.TRANSPARENT)
    }
    enableEdgeToEdge(
        statusBarStyle = statusBarStyle,
        navigationBarStyle = navigationBarStyle
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        window.isNavigationBarContrastEnforced = false
    }
}


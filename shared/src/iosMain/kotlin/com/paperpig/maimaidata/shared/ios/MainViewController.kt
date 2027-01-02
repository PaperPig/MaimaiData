package com.paperpig.maimaidata.shared.ios

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.ComposeUIViewController
import com.paperpig.maimaidata.shared.finaletodx.FinaleToDxScreen
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.app_name
import com.paperpig.maimaidata.shared.resources.dx_score_transform
import com.paperpig.maimaidata.shared.ui.LocalMaimaiImageRenderer
import com.paperpig.maimaidata.shared.ui.MaimaiCard
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiTheme
import org.jetbrains.compose.resources.stringResource
import platform.UIKit.UIViewController

private enum class ProductionIosRoute {
    Launcher,
    FinaleToDx
}

fun MainViewController(): UIViewController = ComposeUIViewController {
    ProductionIosApp()
}

@Composable
private fun ProductionIosApp() {
    CompositionLocalProvider(LocalMaimaiImageRenderer provides IosPlaceholderImageRenderer) {
        MaimaiTheme {
            var route by remember { mutableStateOf(ProductionIosRoute.Launcher) }
            when (route) {
                ProductionIosRoute.Launcher -> ProductionLauncherScreen(
                    onOpenFinale = { route = ProductionIosRoute.FinaleToDx }
                )

                ProductionIosRoute.FinaleToDx -> FinaleToDxScreen(
                    onNavigateBack = { route = ProductionIosRoute.Launcher }
                )
            }
        }
    }
}

@Composable
private fun ProductionLauncherScreen(
    onOpenFinale: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaimaiColors.CanvasBackground)
    ) {
        Surface(
            color = MaimaiColors.BrandPrimary,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.statusBars.union(
                            WindowInsets.displayCutout.only(
                                WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                            )
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Text(
                    text = stringResource(Res.string.app_name),
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "iOS 预览版",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 13.sp
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .windowInsetsPadding(
                    WindowInsets.navigationBars.union(
                        WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MaimaiCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = stringResource(Res.string.dx_score_transform),
                        color = MaimaiColors.PrimaryText,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "将 FiNALE 判定次数换算为 DX 达成率或区间。",
                        color = MaimaiColors.SecondaryText,
                        fontSize = 13.sp
                    )
                    Button(
                        onClick = onOpenFinale,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaimaiColors.BrandPrimary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("ios_launcher_finale_button")
                    ) {
                        Text(
                            text = "打开 DX 分数转换",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

package com.paperpig.maimaidata.shared.debug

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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.ComposeUIViewController
import com.paperpig.maimaidata.shared.finaletodx.FinaleToDxScreen
import com.paperpig.maimaidata.shared.ios.IosPlaceholderImageRenderer
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.app_name
import com.paperpig.maimaidata.shared.resources.dx_score_transform
import com.paperpig.maimaidata.shared.ui.LocalMaimaiImageRenderer
import com.paperpig.maimaidata.shared.ui.MaimaiCard
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiTheme
import org.jetbrains.compose.resources.stringResource
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIViewController

private const val DEBUG_SANDBOX_SUITE = "com.paperpig.maimaidata.debug.sandbox"
private const val SELECTED_SCENARIO_KEY = "selected_scenario_id"

private enum class DebugIosRoute {
    Launcher,
    FinaleToDx,
    DeveloperMenu
}

class NSUserDefaultsDebugScenarioStorage(
    private val suiteName: String = DEBUG_SANDBOX_SUITE
) : DebugScenarioStorage {
    private val defaults: NSUserDefaults = NSUserDefaults(suiteName = suiteName)

    override fun loadSelectedScenarioKey(): String? =
        defaults.stringForKey(SELECTED_SCENARIO_KEY)

    override fun saveSelectedScenarioKey(key: String) {
        defaults.setObject(key, forKey = SELECTED_SCENARIO_KEY)
    }

    override fun clearAllDebugData() {
        defaults.removePersistentDomainForName(suiteName)
    }
}

fun DebugMainViewController(
    appVersion: String,
    commitSha: String
): UIViewController = ComposeUIViewController {
    DebugIosApp(
        metadata = DebugBuildMetadata(
            appVersion = appVersion,
            commitSha = commitSha
        )
    )
}

@Composable
private fun DebugIosApp(
    metadata: DebugBuildMetadata
) {
    val controller = remember {
        DebugDeveloperMenuController(NSUserDefaultsDebugScenarioStorage())
    }
    val menuState by controller.state.collectAsState()
    var route by remember { mutableStateOf(DebugIosRoute.Launcher) }

    CompositionLocalProvider(LocalMaimaiImageRenderer provides IosPlaceholderImageRenderer) {
        MaimaiTheme {
            when (route) {
                DebugIosRoute.Launcher -> DebugLauncherScreen(
                    metadata = metadata,
                    activeScenario = menuState.activeScenario,
                    onOpenFinale = { route = DebugIosRoute.FinaleToDx },
                    onOpenDeveloperMenu = { route = DebugIosRoute.DeveloperMenu }
                )

                DebugIosRoute.FinaleToDx -> FinaleToDxScreen(
                    onNavigateBack = { route = DebugIosRoute.Launcher },
                    initialState = controller.currentFinaleInitialState(),
                    stateKey = menuState.generation,
                    topBarActions = {
                        TextButton(
                            onClick = { controller.clearFinaleInputs() },
                            modifier = Modifier.testTag("finale_debug_clear_button")
                        ) {
                            Text(
                                text = "清空",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                )

                DebugIosRoute.DeveloperMenu -> DebugDeveloperMenuScreen(
                    metadata = metadata,
                    state = menuState,
                    onSelectScenario = controller::selectScenario,
                    onApply = {
                        controller.applySelectedScenario()
                        route = DebugIosRoute.FinaleToDx
                    },
                    onRestoreDefault = controller::restoreDefaultScenario,
                    onResetTestData = controller::resetTestData,
                    onNavigateBack = { route = DebugIosRoute.Launcher }
                )
            }
        }
    }
}

@Composable
private fun DebugLauncherScreen(
    metadata: DebugBuildMetadata,
    activeScenario: DebugScenarioId,
    onOpenFinale: () -> Unit,
    onOpenDeveloperMenu: () -> Unit
) {
    val activeSpec = remember(activeScenario) { DebugFixtures.specOf(activeScenario) }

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
                    text = "iOS I1 Debug · ${metadata.appVersion} (${metadata.commitSha})",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "当前场景：${activeSpec.title}",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp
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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.dx_score_transform),
                        color = MaimaiColors.PrimaryText,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "首个 iOS 验收页面：输入判定次数并计算 DX 达成率或区间。",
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

            MaimaiCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "开发者菜单",
                        color = MaimaiColors.PrimaryText,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "切换 I1 脱敏测试样例、恢复默认场景或重置体验包测试数据（仅 Debug 构建包含）。",
                        color = MaimaiColors.SecondaryText,
                        fontSize = 13.sp
                    )
                    OutlinedButton(
                        onClick = onOpenDeveloperMenu,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("ios_launcher_dev_menu_button")
                    ) {
                        Text(
                            text = "开发者菜单",
                            color = MaimaiColors.BrandPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

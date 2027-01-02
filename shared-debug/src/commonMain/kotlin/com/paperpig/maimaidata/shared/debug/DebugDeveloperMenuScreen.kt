package com.paperpig.maimaidata.shared.debug

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.paperpig.maimaidata.shared.ui.MaimaiCard
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiTheme
import com.paperpig.maimaidata.shared.ui.MaimaiTopBar

@Composable
fun DebugDeveloperMenuScreen(
    metadata: DebugBuildMetadata,
    state: DebugDeveloperMenuState,
    onSelectScenario: (DebugScenarioId) -> Unit,
    onApply: () -> Unit,
    onRestoreDefault: () -> Unit,
    onResetTestData: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    MaimaiTheme {
        val scrollState = rememberScrollState()
        val activeSpec = remember(state.activeScenario) {
            DebugFixtures.specOf(state.activeScenario)
        }
        var showResetConfirm by remember { mutableStateOf(false) }

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaimaiColors.CanvasBackground)
        ) {
            MaimaiTopBar(
                title = "开发者菜单",
                onNavigateBack = onNavigateBack
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .windowInsetsPadding(
                        WindowInsets.navigationBars.union(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                        )
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MaimaiCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "体验包信息",
                            color = MaimaiColors.PrimaryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        MetadataRow(label = "构建版本", value = metadata.appVersion)
                        MetadataRow(label = "提交短 SHA", value = metadata.commitSha)
                        MetadataRow(label = "当前场景", value = activeSpec.title)
                        MetadataRow(label = "数据来源", value = metadata.dataSourceLabel)
                    }
                }

                state.statusMessage?.let { message ->
                    Surface(
                        color = MaimaiColors.GoodSurface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dev_menu_status_message")
                    ) {
                        Text(
                            text = message,
                            color = MaimaiColors.GoodText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                MaimaiCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "I1 场景选择",
                            color = MaimaiColors.PrimaryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "选择样例后点击“应用”，将返回 FiNALE 页面并仅预填输入；计算结果仍由真实计算器生成。",
                            color = MaimaiColors.SecondaryText,
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))

                        DebugFixtures.i1Scenarios.forEach { spec ->
                            val selected = state.pendingScenario == spec.id
                            val borderColor = if (selected) {
                                MaimaiColors.BrandPrimary
                            } else {
                                MaimaiColors.CardStroke
                            }
                            val surfaceColor = if (selected) {
                                MaimaiColors.UpdateCapsuleSurface
                            } else {
                                MaimaiColors.CardSurface
                            }
                            Surface(
                                color = surfaceColor,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, borderColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dev_menu_scenario_${spec.id.storageKey}")
                                    .clickable { onSelectScenario(spec.id) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = { onSelectScenario(spec.id) }
                                    )
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(top = 8.dp, end = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = spec.title,
                                            color = MaimaiColors.PrimaryText,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = spec.description,
                                            color = MaimaiColors.SecondaryText,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            text = spec.expectedHint,
                                            color = MaimaiColors.PrimaryDark,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onApply,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaimaiColors.BrandPrimary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("dev_menu_apply_button")
                ) {
                    Text(
                        text = "应用",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                OutlinedButton(
                    onClick = onRestoreDefault,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("dev_menu_restore_default_button")
                ) {
                    Text(
                        text = "恢复默认场景",
                        color = MaimaiColors.PrimaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                OutlinedButton(
                    onClick = { showResetConfirm = true },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("dev_menu_reset_data_button")
                ) {
                    Text(
                        text = "重置测试数据",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        if (showResetConfirm) {
            AlertDialog(
                onDismissRequest = { showResetConfirm = false },
                title = { Text("确认重置测试数据") },
                text = {
                    Text("将清空体验包独立的调试测试数据并恢复默认初始状态，不会影响正式数据。")
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showResetConfirm = false
                            onResetTestData()
                        },
                        modifier = Modifier.testTag("dev_menu_confirm_reset_button")
                    ) {
                        Text(
                            text = "确认重置",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showResetConfirm = false }) {
                        Text("取消")
                    }
                }
            )
        }
    }
}

@Composable
private fun MetadataRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = MaimaiColors.SecondaryText,
            fontSize = 12.sp
        )
        Text(
            text = value,
            color = MaimaiColors.PrimaryText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

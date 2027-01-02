package com.paperpig.maimaidata.shared.proxy

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.common_cancel
import com.paperpig.maimaidata.shared.resources.common_confirm
import com.paperpig.maimaidata.shared.resources.ic_expand_more
import com.paperpig.maimaidata.shared.resources.prober_proxy_section_title
import com.paperpig.maimaidata.shared.resources.prober_target_both
import com.paperpig.maimaidata.shared.resources.prober_target_diving_fish
import com.paperpig.maimaidata.shared.resources.prober_target_lxns
import com.paperpig.maimaidata.shared.resources.prober_update_content_step1
import com.paperpig.maimaidata.shared.resources.prober_update_content_step2
import com.paperpig.maimaidata.shared.resources.prober_update_content_step3
import com.paperpig.maimaidata.shared.resources.prober_update_content_step4
import com.paperpig.maimaidata.shared.resources.prober_update_help
import com.paperpig.maimaidata.shared.resources.prober_upload_difficulty_all
import com.paperpig.maimaidata.shared.resources.prober_upload_difficulty_label
import com.paperpig.maimaidata.shared.resources.prober_upload_difficulty_none
import com.paperpig.maimaidata.shared.resources.proxy_difficulty_utage
import com.paperpig.maimaidata.shared.resources.start_proxy
import com.paperpig.maimaidata.shared.resources.stop_proxy
import com.paperpig.maimaidata.shared.resources.vpn_authorization_failed_message
import com.paperpig.maimaidata.shared.resources.vpn_authorization_failed_title
import com.paperpig.maimaidata.shared.resources.vpn_open_settings
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiImage
import com.paperpig.maimaidata.shared.ui.MaimaiImageSource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val ProxyCardShape = RoundedCornerShape(14.dp)
private val ProxyButtonShape = RoundedCornerShape(10.dp)
private val ProxyDiffChipShape = RoundedCornerShape(8.dp)
private val ProxySecondaryGray = Color(0xFF8B8B8B)

@Composable
fun WechatProxyCard(
    state: WechatProxyUiState,
    onSelectTarget: (SharedProberUploadTarget) -> Unit,
    onToggleDifficultyExpanded: () -> Unit,
    onToggleDifficulty: (Int) -> Unit,
    onToggleProxy: () -> Unit,
    onOpenLogSheet: () -> Unit,
    onOpenHelpDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val diffSummary = WechatProxyRules.summarizeSelectedDifficulties(state.selectedDifficulties)
    val diffSummaryText = when (diffSummary) {
        ProxyDifficultySummary.None -> stringResource(Res.string.prober_upload_difficulty_none)
        is ProxyDifficultySummary.All -> stringResource(
            Res.string.prober_upload_difficulty_all,
            diffSummary.totalCount
        )
        is ProxyDifficultySummary.Selected -> diffSummary.labels.joinToString(" · ")
    }
    val arrowRotation by animateFloatAsState(
        targetValue = if (state.isDifficultyExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 150)
    )

    Surface(
        color = MaimaiColors.CardSurface,
        shape = ProxyCardShape,
        border = BorderStroke(1.dp, MaimaiColors.CardStroke),
        modifier = modifier
            .fillMaxWidth()
            .testTag("wechat_proxy_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(Res.string.prober_proxy_section_title),
                    color = Color.Black,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onOpenHelpDialog,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("wechat_proxy_help_button")
                ) {
                    MaimaiImage(
                        source = MaimaiImageSource.TipsIcon,
                        contentDescription = stringResource(Res.string.prober_update_help),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            UploadTargetSegmentedControl(
                selectedTarget = state.uploadTarget,
                onSelectTarget = onSelectTarget
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ProxyButtonShape)
                    .background(MaimaiColors.StatusBoxSurface)
                    .clickable(onClick = onToggleDifficultyExpanded)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("wechat_proxy_diff_toggle_row"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(Res.string.prober_upload_difficulty_label),
                    color = MaimaiColors.UpdateLabelText,
                    fontSize = 13.sp
                )
                Text(
                    text = diffSummaryText,
                    color = ProxySecondaryGray,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .testTag("wechat_proxy_diff_summary")
                )
                Icon(
                    painter = painterResource(Res.drawable.ic_expand_more),
                    contentDescription = stringResource(Res.string.prober_upload_difficulty_label),
                    tint = MaimaiColors.UpdateLabelText,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(arrowRotation)
                )
            }

            AnimatedVisibility(visible = state.isDifficultyExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .testTag("wechat_proxy_diff_grid"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DifficultyToggleButton(
                            label = ProxyDifficultyOption.BASIC.label,
                            checked = state.selectedDifficulties.contains(ProxyDifficultyOption.BASIC.difficultyId),
                            onClick = { onToggleDifficulty(ProxyDifficultyOption.BASIC.difficultyId) },
                            modifier = Modifier.weight(1f)
                        )
                        DifficultyToggleButton(
                            label = ProxyDifficultyOption.ADVANCED.label,
                            checked = state.selectedDifficulties.contains(ProxyDifficultyOption.ADVANCED.difficultyId),
                            onClick = { onToggleDifficulty(ProxyDifficultyOption.ADVANCED.difficultyId) },
                            modifier = Modifier.weight(1f)
                        )
                        DifficultyToggleButton(
                            label = ProxyDifficultyOption.EXPERT.label,
                            checked = state.selectedDifficulties.contains(ProxyDifficultyOption.EXPERT.difficultyId),
                            onClick = { onToggleDifficulty(ProxyDifficultyOption.EXPERT.difficultyId) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DifficultyToggleButton(
                            label = ProxyDifficultyOption.MASTER.label,
                            checked = state.selectedDifficulties.contains(ProxyDifficultyOption.MASTER.difficultyId),
                            onClick = { onToggleDifficulty(ProxyDifficultyOption.MASTER.difficultyId) },
                            modifier = Modifier.weight(1f)
                        )
                        DifficultyToggleButton(
                            label = ProxyDifficultyOption.REMASTER.label,
                            checked = state.selectedDifficulties.contains(ProxyDifficultyOption.REMASTER.difficultyId),
                            onClick = { onToggleDifficulty(ProxyDifficultyOption.REMASTER.difficultyId) },
                            modifier = Modifier.weight(1f)
                        )
                        DifficultyToggleButton(
                            label = stringResource(Res.string.proxy_difficulty_utage),
                            checked = state.selectedDifficulties.contains(ProxyDifficultyOption.UTAGE.difficultyId),
                            onClick = { onToggleDifficulty(ProxyDifficultyOption.UTAGE.difficultyId) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onToggleProxy,
                shape = ProxyButtonShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaimaiColors.BrandPrimary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("wechat_proxy_toggle_button")
            ) {
                Text(
                    text = stringResource(
                        if (state.isRunning) Res.string.stop_proxy else Res.string.start_proxy
                    ),
                    fontSize = 14.sp
                )
            }

            if (state.isStatusVisible) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wechat_proxy_status_group")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .background(MaimaiColors.StatusBoxSurface)
                            .clickable(onClick = onOpenLogSheet)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("wechat_proxy_status_text"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.latestStatusText,
                            color = MaimaiColors.UpdateLabelText,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            style = TextStyle(
                                lineHeightStyle = LineHeightStyle(
                                    alignment = LineHeightStyle.Alignment.Center,
                                    trim = LineHeightStyle.Trim.Both
                                )
                            ),
                            textAlign = TextAlign.Center,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    LinearProgressIndicator(
                        color = MaimaiColors.BrandPrimary,
                        trackColor = MaimaiColors.ProgressTrack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (state.isProgressVisible) 1f else 0f)
                            .testTag("wechat_proxy_progress")
                    )
                }
            }
        }
    }
}

@Composable
private fun UploadTargetSegmentedControl(
    selectedTarget: SharedProberUploadTarget,
    onSelectTarget: (SharedProberUploadTarget) -> Unit
) {
    val options = listOf(
        SharedProberUploadTarget.DIVING_FISH to stringResource(Res.string.prober_target_diving_fish),
        SharedProberUploadTarget.LXNS to stringResource(Res.string.prober_target_lxns),
        SharedProberUploadTarget.BOTH to stringResource(Res.string.prober_target_both)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        options.forEachIndexed { index, (target, label) ->
            val selected = target == selectedTarget
            val shape = when (index) {
                0 -> RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp)
                options.lastIndex -> RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp)
                else -> RoundedCornerShape(0.dp)
            }
            Surface(
                onClick = { onSelectTarget(target) },
                shape = shape,
                color = if (selected) MaimaiColors.UpdateIndicatorTrack else MaimaiColors.CardSurface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) MaimaiColors.BrandPrimary else MaimaiColors.CardStroke
                ),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 40.dp)
                    .offset(x = if (index == 0) 0.dp else (-1 * index).dp)
                    .zIndex(if (selected) 1f else 0f)
                    .testTag("wechat_proxy_target_${target.prefValue}")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = label,
                        color = if (selected) MaimaiColors.BrandPrimary else MaimaiColors.UpdateLabelText,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DifficultyToggleButton(
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        shape = ProxyDiffChipShape,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (checked) MaimaiColors.UpdateIndicatorTrack else MaimaiColors.CardSurface,
            contentColor = if (checked) MaimaiColors.BrandPrimary else MaimaiColors.UpdateLabelText
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (checked) MaimaiColors.BrandPrimary else MaimaiColors.CardStroke
        ),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
        modifier = modifier.height(38.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WechatProxyLogSheet(
    logLines: List<String>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()

    LaunchedEffect(logLines.size) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaimaiColors.CardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .testTag("wechat_proxy_log_sheet"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .width(100.dp)
                    .height(2.dp)
                    .background(MaimaiColors.BrandPrimary)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .verticalScroll(scrollState)
                    .padding(12.dp)
            ) {
                Text(
                    text = logLines.joinToString("\n"),
                    color = MaimaiColors.UpdateLabelText,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun WechatProxyHelpDialog(onDismiss: () -> Unit) {
    val steps = listOf(
        stringResource(Res.string.prober_update_content_step1),
        stringResource(Res.string.prober_update_content_step2),
        stringResource(Res.string.prober_update_content_step3),
        stringResource(Res.string.prober_update_content_step4)
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaimaiColors.CardSurface,
        title = {
            Text(
                text = stringResource(Res.string.prober_update_help),
                color = Color.Black,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = steps.joinToString("\n"),
                color = MaimaiColors.UpdateLabelText,
                fontSize = 14.sp
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(Res.string.common_confirm),
                    color = MaimaiColors.BrandPrimary
                )
            }
        }
    )
}

@Composable
fun VpnAuthFailedDialog(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaimaiColors.CardSurface,
        title = {
            Text(
                text = stringResource(Res.string.vpn_authorization_failed_title),
                color = Color.Black,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = stringResource(Res.string.vpn_authorization_failed_message),
                color = MaimaiColors.UpdateLabelText,
                fontSize = 14.sp
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(Res.string.common_cancel),
                    color = MaimaiColors.SecondaryText
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenSettings) {
                Text(
                    text = stringResource(Res.string.vpn_open_settings),
                    color = MaimaiColors.BrandPrimary
                )
            }
        }
    )
}

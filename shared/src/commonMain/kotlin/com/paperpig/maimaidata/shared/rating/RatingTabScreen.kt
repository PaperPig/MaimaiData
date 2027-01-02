package com.paperpig.maimaidata.shared.rating

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperpig.maimaidata.shared.account.LxnsBindSheet
import com.paperpig.maimaidata.shared.account.LxnsBindUiState
import com.paperpig.maimaidata.shared.profile.PlayerProfile
import com.paperpig.maimaidata.shared.profile.PlayerProfileCard
import com.paperpig.maimaidata.shared.proxy.SharedProberUploadTarget
import com.paperpig.maimaidata.shared.proxy.VpnAuthFailedDialog
import com.paperpig.maimaidata.shared.proxy.WechatProxyCard
import com.paperpig.maimaidata.shared.proxy.WechatProxyHelpDialog
import com.paperpig.maimaidata.shared.proxy.WechatProxyLogSheet
import com.paperpig.maimaidata.shared.proxy.WechatProxyUiState
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.break_distribution
import com.paperpig.maimaidata.shared.resources.change_account
import com.paperpig.maimaidata.shared.resources.diving_fish_prober
import com.paperpig.maimaidata.shared.resources.dx_score_transform
import com.paperpig.maimaidata.shared.resources.friends_manage_entry
import com.paperpig.maimaidata.shared.resources.friends_section_desc
import com.paperpig.maimaidata.shared.resources.friends_section_title
import com.paperpig.maimaidata.shared.resources.friends_summary_empty
import com.paperpig.maimaidata.shared.resources.friends_summary_with_count
import com.paperpig.maimaidata.shared.resources.level_query
import com.paperpig.maimaidata.shared.resources.login
import com.paperpig.maimaidata.shared.resources.lxns_bind
import com.paperpig.maimaidata.shared.resources.lxns_bound_summary
import com.paperpig.maimaidata.shared.resources.lxns_not_bound
import com.paperpig.maimaidata.shared.resources.lxns_prober
import com.paperpig.maimaidata.shared.resources.lxns_rebind
import com.paperpig.maimaidata.shared.resources.maimaidx_prober
import com.paperpig.maimaidata.shared.resources.no_logged_in
import com.paperpig.maimaidata.shared.resources.prober_tools_section_title
import com.paperpig.maimaidata.shared.resources.query_record
import com.paperpig.maimaidata.shared.resources.rating_calculator
import com.paperpig.maimaidata.shared.resources.version_query
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiTheme
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * Rating 页顶部账号与好友摘要状态。
 */
data class RatingAccountsSummary(
    val divingFishUserName: String = "",
    val lxnsDisplayName: String? = null,
    val lxnsRating: Int = 0,
    val friendCount: Int = 0
) {
    val hasDivingFishAccount: Boolean get() = divingFishUserName.isNotEmpty()
    val hasLxnsAccount: Boolean get() = lxnsDisplayName != null
}

private val RatingCardShape = RoundedCornerShape(14.dp)
private val RatingButtonShape = RoundedCornerShape(10.dp)
private val RatingDividerColor = Color(0xFFE0E0E0)
private val RatingGrayText = Color(0xFF8B8B8B)
private val RatingButtonContentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)

@Composable
fun RatingTabScreen(
    playerProfile: PlayerProfile?,
    accountsSummary: RatingAccountsSummary,
    lxnsBindState: LxnsBindUiState,
    proxyState: WechatProxyUiState,
    bottomPaddingPx: Int,
    scrollToTopTick: Int,
    onContentScrolled: (dy: Int, canScrollUp: Boolean) -> Unit,
    onDivingFishLoginClick: () -> Unit,
    onDivingFishQueryClick: () -> Unit,
    onLxnsBindClick: () -> Unit,
    onLxnsQueryClick: () -> Unit,
    onFriendsManageClick: () -> Unit,
    onVersionCheckClick: () -> Unit,
    onLevelCheckClick: () -> Unit,
    onFinaleToDxClick: () -> Unit,
    onRatingCalcClick: () -> Unit,
    onBreakDistributionClick: () -> Unit,
    onLxnsTokenInputChange: (String) -> Unit,
    onLxnsToggleTokenVisibility: () -> Unit,
    onLxnsSubmitBind: () -> Unit,
    onLxnsUnbind: () -> Unit,
    onLxnsDismiss: () -> Unit,
    onProxySelectTarget: (SharedProberUploadTarget) -> Unit,
    onProxyToggleDifficultyExpanded: () -> Unit,
    onProxyToggleDifficulty: (Int) -> Unit,
    onProxyToggleClick: () -> Unit,
    onProxyOpenLogSheet: () -> Unit,
    onProxyDismissLogSheet: () -> Unit,
    onProxyOpenHelpDialog: () -> Unit,
    onProxyDismissHelpDialog: () -> Unit,
    onVpnOpenSettings: () -> Unit,
    onVpnDismissAuthFailedDialog: () -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState()
) {
    MaimaiTheme {
        val density = LocalDensity.current
        val bottomPaddingDp = with(density) { bottomPaddingPx.toDp() }
        val currentOnContentScrolled by rememberUpdatedState(onContentScrolled)

        val nestedScrollConnection = remember(scrollState) {
            object : NestedScrollConnection {
                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    if (consumed.y != 0f) {
                        currentOnContentScrolled(
                            (-consumed.y).roundToInt(),
                            scrollState.value > 0
                        )
                    }
                    return Offset.Zero
                }
            }
        }

        var handledScrollTick by remember { mutableIntStateOf(scrollToTopTick) }
        LaunchedEffect(scrollToTopTick) {
            if (scrollToTopTick > handledScrollTick) {
                handledScrollTick = scrollToTopTick
                scrollState.animateScrollTo(0)
            }
        }

        Column(
            modifier = modifier
                .fillMaxSize()
                .nestedScroll(nestedScrollConnection)
                .verticalScroll(scrollState)
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = 12.dp,
                    bottom = bottomPaddingDp + 12.dp
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            playerProfile?.let { profile ->
                PlayerProfileCard(profile = profile)
            }

            // 卡片一：查分器账号与查分入口
            RatingCard {
                Text(
                    text = stringResource(Res.string.maimaidx_prober),
                    color = Color.Black,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(12.dp))

                AccountSummaryRow(
                    label = stringResource(Res.string.diving_fish_prober),
                    value = if (accountsSummary.hasDivingFishAccount) {
                        accountsSummary.divingFishUserName
                    } else {
                        stringResource(Res.string.no_logged_in)
                    },
                    highlighted = accountsSummary.hasDivingFishAccount
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RatingOutlinedButton(
                        text = stringResource(
                            if (accountsSummary.hasDivingFishAccount) {
                                Res.string.change_account
                            } else {
                                Res.string.login
                            }
                        ),
                        onClick = onDivingFishLoginClick,
                        modifier = Modifier.weight(1f)
                    )
                    if (accountsSummary.hasDivingFishAccount) {
                        RatingPrimaryButton(
                            text = stringResource(Res.string.query_record),
                            onClick = onDivingFishQueryClick,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = RatingDividerColor,
                    modifier = Modifier.padding(vertical = 14.dp)
                )

                AccountSummaryRow(
                    label = stringResource(Res.string.lxns_prober),
                    value = if (accountsSummary.lxnsDisplayName != null) {
                        stringResource(
                            Res.string.lxns_bound_summary,
                            accountsSummary.lxnsDisplayName,
                            accountsSummary.lxnsRating
                        )
                    } else {
                        stringResource(Res.string.lxns_not_bound)
                    },
                    highlighted = accountsSummary.hasLxnsAccount
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RatingOutlinedButton(
                        text = stringResource(
                            if (accountsSummary.hasLxnsAccount) {
                                Res.string.lxns_rebind
                            } else {
                                Res.string.lxns_bind
                            }
                        ),
                        onClick = onLxnsBindClick,
                        modifier = Modifier.weight(1f)
                    )
                    if (accountsSummary.hasLxnsAccount) {
                        RatingPrimaryButton(
                            text = stringResource(Res.string.query_record),
                            onClick = onLxnsQueryClick,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 卡片二：好友管理（OAuth 成绩分享）
            RatingCard {
                AccountSummaryRow(
                    label = stringResource(Res.string.friends_section_title),
                    labelFontSize = 16.sp,
                    labelColor = Color.Black,
                    value = if (accountsSummary.friendCount > 0) {
                        stringResource(
                            Res.string.friends_summary_with_count,
                            accountsSummary.friendCount
                        )
                    } else {
                        stringResource(Res.string.friends_summary_empty)
                    },
                    highlighted = accountsSummary.friendCount > 0
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(Res.string.friends_section_desc),
                    color = RatingGrayText,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                RatingOutlinedButton(
                    text = stringResource(Res.string.friends_manage_entry),
                    onClick = onFriendsManageClick,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 卡片三：微信代理传分（按平台能力开关展示）
            if (proxyState.isSupported) {
                WechatProxyCard(
                    state = proxyState,
                    onSelectTarget = onProxySelectTarget,
                    onToggleDifficultyExpanded = onProxyToggleDifficultyExpanded,
                    onToggleDifficulty = onProxyToggleDifficulty,
                    onToggleProxy = onProxyToggleClick,
                    onOpenLogSheet = onProxyOpenLogSheet,
                    onOpenHelpDialog = onProxyOpenHelpDialog
                )
            }

            // 卡片四：进度与工具
            RatingCard {
                Text(
                    text = stringResource(Res.string.prober_tools_section_title),
                    color = Color.Black,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RatingOutlinedButton(
                        text = stringResource(Res.string.version_query),
                        onClick = onVersionCheckClick,
                        modifier = Modifier.weight(1f)
                    )
                    RatingOutlinedButton(
                        text = stringResource(Res.string.level_query),
                        onClick = onLevelCheckClick,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RatingOutlinedButton(
                        text = stringResource(Res.string.dx_score_transform),
                        onClick = onFinaleToDxClick,
                        modifier = Modifier.weight(1f)
                    )
                    RatingOutlinedButton(
                        text = stringResource(Res.string.rating_calculator),
                        onClick = onRatingCalcClick,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                RatingOutlinedButton(
                    text = stringResource(Res.string.break_distribution),
                    onClick = onBreakDistributionClick,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (lxnsBindState.isVisible) {
            LxnsBindSheet(
                state = lxnsBindState,
                onTokenInputChange = onLxnsTokenInputChange,
                onToggleTokenVisibility = onLxnsToggleTokenVisibility,
                onSubmitBind = onLxnsSubmitBind,
                onUnbind = onLxnsUnbind,
                onDismiss = onLxnsDismiss
            )
        }

        if (proxyState.isLogSheetVisible) {
            WechatProxyLogSheet(
                logLines = proxyState.logLines,
                onDismiss = onProxyDismissLogSheet
            )
        }

        if (proxyState.isHelpDialogVisible) {
            WechatProxyHelpDialog(onDismiss = onProxyDismissHelpDialog)
        }

        if (proxyState.isVpnAuthFailedDialogVisible) {
            VpnAuthFailedDialog(
                onOpenSettings = onVpnOpenSettings,
                onDismiss = onVpnDismissAuthFailedDialog
            )
        }
    }
}

@Composable
private fun RatingCard(content: @Composable () -> Unit) {
    Surface(
        color = MaimaiColors.CardSurface,
        shape = RatingCardShape,
        border = BorderStroke(1.dp, MaimaiColors.CardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun AccountSummaryRow(
    label: String,
    value: String,
    highlighted: Boolean,
    labelFontSize: androidx.compose.ui.unit.TextUnit = 14.sp,
    labelColor: Color = MaimaiColors.UpdateLabelText
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = labelColor,
            fontSize = labelFontSize,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = value,
            color = if (highlighted) MaimaiColors.UpdateLabelText else RatingGrayText,
            fontSize = 14.sp,
            fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp)
        )
    }
}

@Composable
private fun RatingPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        shape = RatingButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaimaiColors.BrandPrimary,
            contentColor = Color.White
        ),
        contentPadding = RatingButtonContentPadding,
        modifier = modifier.heightIn(min = 40.dp)
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RatingOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        shape = RatingButtonShape,
        border = BorderStroke(1.dp, MaimaiColors.CardStroke),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaimaiColors.CardSurface,
            contentColor = MaimaiColors.BrandPrimary
        ),
        contentPadding = RatingButtonContentPadding,
        modifier = modifier.heightIn(min = 40.dp)
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

package com.paperpig.maimaidata.shared.friend

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.friends_add_by_code
import com.paperpig.maimaidata.shared.resources.friends_empty
import com.paperpig.maimaidata.shared.resources.friends_list_title
import com.paperpig.maimaidata.shared.resources.friends_loading_create_invite
import com.paperpig.maimaidata.shared.resources.friends_loading_default
import com.paperpig.maimaidata.shared.resources.friends_loading_redeem
import com.paperpig.maimaidata.shared.resources.friends_loading_refresh
import com.paperpig.maimaidata.shared.resources.friends_loading_revoke_viewer
import com.paperpig.maimaidata.shared.resources.friends_loading_unbind
import com.paperpig.maimaidata.shared.resources.friends_loading_verify_owner
import com.paperpig.maimaidata.shared.resources.friends_loading_viewers
import com.paperpig.maimaidata.shared.resources.friends_manage_title
import com.paperpig.maimaidata.shared.resources.friends_share_account_label
import com.paperpig.maimaidata.shared.resources.friends_share_action_authorize
import com.paperpig.maimaidata.shared.resources.friends_share_action_invite
import com.paperpig.maimaidata.shared.resources.friends_share_action_reauthorize
import com.paperpig.maimaidata.shared.resources.friends_share_action_unbind
import com.paperpig.maimaidata.shared.resources.friends_share_action_viewers
import com.paperpig.maimaidata.shared.resources.friends_share_authorization_expired
import com.paperpig.maimaidata.shared.resources.friends_share_authorized
import com.paperpig.maimaidata.shared.resources.friends_share_df_nickname_label
import com.paperpig.maimaidata.shared.resources.friends_share_df_title
import com.paperpig.maimaidata.shared.resources.friends_share_lxns_id_label
import com.paperpig.maimaidata.shared.resources.friends_share_lxns_title
import com.paperpig.maimaidata.shared.resources.friends_share_not_authorized
import com.paperpig.maimaidata.shared.resources.friends_share_section_title
import com.paperpig.maimaidata.shared.resources.friends_share_value_missing
import com.paperpig.maimaidata.shared.resources.friend_action_refresh
import com.paperpig.maimaidata.shared.resources.friend_action_remove
import com.paperpig.maimaidata.shared.resources.friend_last_sync
import com.paperpig.maimaidata.shared.resources.friend_rating
import com.paperpig.maimaidata.shared.resources.friend_rating_unsynced
import com.paperpig.maimaidata.shared.resources.friend_records_count
import com.paperpig.maimaidata.shared.resources.friend_records_unsynced
import com.paperpig.maimaidata.shared.resources.friend_score_access_revoked
import com.paperpig.maimaidata.shared.resources.friend_source_df_badge
import com.paperpig.maimaidata.shared.resources.friend_source_lxns_badge
import com.paperpig.maimaidata.shared.resources.friend_subtitle_df_id
import com.paperpig.maimaidata.shared.resources.friend_subtitle_lxns_code
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiTheme
import com.paperpig.maimaidata.shared.ui.MaimaiTopBar
import org.jetbrains.compose.resources.stringResource

private val CardShape = RoundedCornerShape(14.dp)
private val InnerBoxShape = RoundedCornerShape(10.dp)
private val ButtonShape = RoundedCornerShape(10.dp)
private val OverlayScrim = Color(0x66000000)
private val MutedTextColor = Color(0xFF8B8B8B)
private val BodyTextColor = Color(0xFF333333)

@Composable
fun FriendManageScreen(
    state: FriendManageUiState,
    formatViewerTimestamp: (Long) -> String,
    onOwnerPrimaryAction: (SharedFriendSource) -> Unit,
    onOwnerViewersClick: (SharedFriendSource) -> Unit,
    onOwnerUnbindClick: (SharedFriendSource) -> Unit,
    onOpenRedeemCode: () -> Unit,
    onRefreshFriend: (SharedFriendAccount) -> Unit,
    onRemoveFriend: (SharedFriendAccount) -> Unit,
    onDismissDialog: () -> Unit,
    onToggleOAuthNoticeDontShowAgain: (Boolean) -> Unit,
    onConfirmOAuthNotice: () -> Unit,
    onRequestReauthorize: (SharedFriendSource) -> Unit,
    onStartReauthorizeDirect: (SharedFriendSource) -> Unit,
    onInviteLabelChange: (String) -> Unit,
    onSubmitCreateInvite: () -> Unit,
    onCopyInviteCode: (String) -> Unit,
    onShareInviteCode: (String) -> Unit,
    onRequestRevokeViewer: (SharedOwnerViewer) -> Unit,
    onCancelRevokeViewer: () -> Unit,
    onConfirmRevokeViewer: () -> Unit,
    onConfirmUnbindOwner: () -> Unit,
    onRedeemCodeChange: (String) -> Unit,
    onSubmitRedeemCode: () -> Unit,
    onConfirmRemoveFriend: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    MaimaiTheme {
        val navInsets = WindowInsets.navigationBars
            .union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            .asPaddingValues()

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaimaiColors.StatusBoxSurface)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                MaimaiTopBar(
                    title = stringResource(Res.string.friends_manage_title),
                    onNavigateBack = onNavigateBack
                )

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        top = 12.dp,
                        end = 12.dp,
                        bottom = 12.dp + navInsets.calculateBottomPadding()
                    )
                ) {
                    item(key = "section_share_title") {
                        Text(
                            text = stringResource(Res.string.friends_share_section_title),
                            color = BodyTextColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 8.dp)
                        )
                    }

                    items(
                        items = state.ownerCards,
                        key = { "owner_${it.source.wireKey}" }
                    ) { card ->
                        OwnerShareAccountCard(
                            state = card,
                            onPrimaryClick = { onOwnerPrimaryAction(card.source) },
                            onViewersClick = { onOwnerViewersClick(card.source) },
                            onUnbindClick = { onOwnerUnbindClick(card.source) },
                            modifier = Modifier.padding(
                                top = if (card.source == SharedFriendSource.LXNS) 10.dp else 0.dp
                            )
                        )
                    }

                    item(key = "section_friends_title") {
                        Text(
                            text = stringResource(Res.string.friends_list_title),
                            color = BodyTextColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp)
                        )
                    }

                    item(key = "add_friend_button") {
                        Button(
                            onClick = onOpenRedeemCode,
                            shape = ButtonShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaimaiColors.BrandPrimary,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .heightIn(min = 40.dp)
                                .testTag("friends_add_by_code_button")
                        ) {
                            Text(
                                text = stringResource(Res.string.friends_add_by_code),
                                fontSize = 14.sp
                            )
                        }
                    }

                    if (state.friends.isEmpty()) {
                        item(key = "friends_empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(InnerBoxShape)
                                    .background(MaimaiColors.StatusBoxSurface)
                                    .padding(20.dp)
                            ) {
                                Text(
                                    text = stringResource(Res.string.friends_empty),
                                    color = MutedTextColor,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    modifier = Modifier.testTag("friends_empty_state")
                                )
                            }
                        }
                    } else {
                        items(
                            items = state.friends,
                            key = { "friend_${it.friend.id}" }
                        ) { card ->
                            FriendAccountCard(
                                state = card,
                                onRefreshClick = { onRefreshFriend(card.friend) },
                                onRemoveClick = { onRemoveFriend(card.friend) },
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                        }
                    }
                }
            }

            state.loading?.let { loadingKind ->
                FriendLoadingOverlay(kind = loadingKind)
            }
        }

        state.activeDialog?.let { dialog ->
            FriendManageDialogs(
                dialog = dialog,
                formatViewerTimestamp = formatViewerTimestamp,
                onDismiss = onDismissDialog,
                onToggleOAuthNoticeDontShowAgain = onToggleOAuthNoticeDontShowAgain,
                onConfirmOAuthNotice = onConfirmOAuthNotice,
                onRequestReauthorize = onRequestReauthorize,
                onStartReauthorizeDirect = onStartReauthorizeDirect,
                onInviteLabelChange = onInviteLabelChange,
                onSubmitCreateInvite = onSubmitCreateInvite,
                onCopyInviteCode = onCopyInviteCode,
                onShareInviteCode = onShareInviteCode,
                onRequestRevokeViewer = onRequestRevokeViewer,
                onCancelRevokeViewer = onCancelRevokeViewer,
                onConfirmRevokeViewer = onConfirmRevokeViewer,
                onConfirmUnbindOwner = onConfirmUnbindOwner,
                onRedeemCodeChange = onRedeemCodeChange,
                onSubmitRedeemCode = onSubmitRedeemCode,
                onConfirmRemoveFriend = onConfirmRemoveFriend
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OwnerShareAccountCard(
    state: OwnerShareCardState,
    onPrimaryClick: () -> Unit,
    onViewersClick: () -> Unit,
    onUnbindClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLxns = state.source == SharedFriendSource.LXNS
    val grant = state.grant
    val missingValue = stringResource(Res.string.friends_share_value_missing)
    val statusText = when {
        grant == null -> stringResource(Res.string.friends_share_not_authorized)
        state.isReauthorizationRequired -> stringResource(Res.string.friends_share_authorization_expired)
        else -> stringResource(Res.string.friends_share_authorized)
    }
    val primaryText = when {
        grant == null -> stringResource(Res.string.friends_share_action_authorize)
        state.isReauthorizationRequired -> stringResource(Res.string.friends_share_action_reauthorize)
        else -> stringResource(Res.string.friends_share_action_invite)
    }

    Surface(
        color = MaimaiColors.CardSurface,
        shape = CardShape,
        border = BorderStroke(1.dp, MaimaiColors.CardStroke),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        if (isLxns) Res.string.friends_share_lxns_title
                        else Res.string.friends_share_df_title
                    ),
                    color = BodyTextColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(InnerBoxShape)
                        .background(MaimaiColors.StatusBoxSurface)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = statusText,
                        color = MaimaiColors.SecondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (grant != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(InnerBoxShape)
                        .background(MaimaiColors.StatusBoxSurface)
                        .padding(10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.friends_share_account_label),
                            color = MaimaiColors.SecondaryText,
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = state.accountPrimary.ifBlank { missingValue },
                            color = BodyTextColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 8.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (isLxns) Res.string.friends_share_lxns_id_label
                                else Res.string.friends_share_df_nickname_label
                            ),
                            color = MaimaiColors.SecondaryText,
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = state.accountDetail.ifBlank { missingValue },
                            color = BodyTextColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onPrimaryClick,
                    shape = ButtonShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaimaiColors.BrandPrimary,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(min = 96.dp)
                        .heightIn(min = 40.dp)
                ) {
                    Text(text = primaryText, fontSize = 14.sp, maxLines = 1)
                }

                if (grant != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = onViewersClick,
                            shape = ButtonShape,
                            border = BorderStroke(1.dp, MaimaiColors.ControlOutline),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Text(
                                text = stringResource(Res.string.friends_share_action_viewers),
                                color = MaimaiColors.BrandPrimary,
                                fontSize = 14.sp,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        OutlinedButton(
                            onClick = onUnbindClick,
                            shape = ButtonShape,
                            border = BorderStroke(1.dp, MaimaiColors.ControlOutline),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Text(
                                text = stringResource(Res.string.friends_share_action_unbind),
                                color = MaimaiColors.BrandPrimary,
                                fontSize = 14.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendAccountCard(
    state: FriendCardState,
    onRefreshClick: () -> Unit,
    onRemoveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val friend = state.friend
    val isLxns = friend.source == SharedFriendSource.LXNS

    Surface(
        color = MaimaiColors.CardSurface,
        shape = CardShape,
        border = BorderStroke(1.dp, MaimaiColors.CardStroke),
        modifier = modifier.fillMaxWidth()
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
                Box(
                    modifier = Modifier
                        .clip(InnerBoxShape)
                        .background(MaimaiColors.StatusBoxSurface)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = stringResource(
                            if (isLxns) Res.string.friend_source_lxns_badge
                            else Res.string.friend_source_df_badge
                        ),
                        color = MaimaiColors.BrandPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = friend.effectiveDisplayName,
                    color = Color.Black,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(InnerBoxShape)
                        .background(MaimaiColors.StatusBoxSurface)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (friend.rating > 0) {
                            stringResource(Res.string.friend_rating, friend.rating)
                        } else {
                            stringResource(Res.string.friend_rating_unsynced)
                        },
                        color = BodyTextColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (friend.identifier.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        if (isLxns) Res.string.friend_subtitle_lxns_code
                        else Res.string.friend_subtitle_df_id,
                        friend.identifier
                    ),
                    color = MutedTextColor,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (friend.scoreSyncedAtEpochMs <= 0L) {
                        stringResource(Res.string.friend_records_unsynced)
                    } else {
                        stringResource(Res.string.friend_records_count, friend.recordCount)
                    },
                    color = BodyTextColor,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                if (friend.scoreAccessRevoked) {
                    Text(
                        text = stringResource(Res.string.friend_score_access_revoked),
                        color = MaimaiColors.SecondaryText,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = stringResource(Res.string.friend_last_sync, state.formattedLastSync),
                color = MutedTextColor,
                fontSize = 12.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRefreshClick,
                    enabled = !state.isBusy,
                    shape = ButtonShape,
                    border = BorderStroke(1.dp, MaimaiColors.ControlOutline),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.friend_action_refresh),
                        color = if (state.isBusy) MutedTextColor else MaimaiColors.BrandPrimary,
                        fontSize = 14.sp
                    )
                }
                OutlinedButton(
                    onClick = onRemoveClick,
                    enabled = !state.isBusy,
                    shape = ButtonShape,
                    border = BorderStroke(1.dp, MaimaiColors.ControlOutline),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.friend_action_remove),
                        color = if (state.isBusy) MutedTextColor else MaimaiColors.BrandPrimary,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun FriendLoadingOverlay(kind: FriendLoadingKind) {
    val textRes = when (kind) {
        FriendLoadingKind.VERIFY_OWNER -> Res.string.friends_loading_verify_owner
        FriendLoadingKind.CREATE_INVITE -> Res.string.friends_loading_create_invite
        FriendLoadingKind.VIEWERS -> Res.string.friends_loading_viewers
        FriendLoadingKind.REVOKE_VIEWER -> Res.string.friends_loading_revoke_viewer
        FriendLoadingKind.UNBIND -> Res.string.friends_loading_unbind
        FriendLoadingKind.REDEEM -> Res.string.friends_loading_redeem
        FriendLoadingKind.REFRESH -> Res.string.friends_loading_refresh
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OverlayScrim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .testTag("friends_loading_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaimaiColors.CardSurface,
            shape = CardShape,
            shadowElevation = 6.dp
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(min = 168.dp)
                    .padding(horizontal = 28.dp, vertical = 20.dp)
            ) {
                CircularProgressIndicator(
                    color = MaimaiColors.BrandPrimary,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(36.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(textRes),
                    color = BodyTextColor,
                    fontSize = 13.sp
                )
            }
        }
    }
}

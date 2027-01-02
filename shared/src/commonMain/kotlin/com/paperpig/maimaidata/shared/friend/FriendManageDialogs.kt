package com.paperpig.maimaidata.shared.friend

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.common_cancel
import com.paperpig.maimaidata.shared.resources.common_confirm
import com.paperpig.maimaidata.shared.resources.friends_invite_copy
import com.paperpig.maimaidata.shared.resources.friends_invite_dialog_message
import com.paperpig.maimaidata.shared.resources.friends_invite_dialog_title
import com.paperpig.maimaidata.shared.resources.friends_invite_generate
import com.paperpig.maimaidata.shared.resources.friends_invite_label_hint
import com.paperpig.maimaidata.shared.resources.friends_invite_result_message
import com.paperpig.maimaidata.shared.resources.friends_invite_result_title
import com.paperpig.maimaidata.shared.resources.friends_invite_share
import com.paperpig.maimaidata.shared.resources.friends_oauth_notice_continue
import com.paperpig.maimaidata.shared.resources.friends_oauth_notice_dont_show_again
import com.paperpig.maimaidata.shared.resources.friends_oauth_notice_message
import com.paperpig.maimaidata.shared.resources.friends_oauth_notice_title
import com.paperpig.maimaidata.shared.resources.friends_redeem_confirm
import com.paperpig.maimaidata.shared.resources.friends_redeem_dialog_message
import com.paperpig.maimaidata.shared.resources.friends_redeem_dialog_title
import com.paperpig.maimaidata.shared.resources.friends_redeem_hint
import com.paperpig.maimaidata.shared.resources.friends_share_action_reauthorize
import com.paperpig.maimaidata.shared.resources.friends_share_action_unbind
import com.paperpig.maimaidata.shared.resources.friends_share_authorization_expired
import com.paperpig.maimaidata.shared.resources.friends_share_reauthorize_message
import com.paperpig.maimaidata.shared.resources.friends_share_wrong_owner_message
import com.paperpig.maimaidata.shared.resources.friends_share_wrong_owner_title
import com.paperpig.maimaidata.shared.resources.friends_unbind_failed_title
import com.paperpig.maimaidata.shared.resources.friends_unbind_message
import com.paperpig.maimaidata.shared.resources.friends_unbind_reauthorize
import com.paperpig.maimaidata.shared.resources.friends_unbind_title
import com.paperpig.maimaidata.shared.resources.friends_viewers_created_at
import com.paperpig.maimaidata.shared.resources.friends_viewers_dialog_title
import com.paperpig.maimaidata.shared.resources.friends_viewers_empty
import com.paperpig.maimaidata.shared.resources.friends_viewers_last_used_at
import com.paperpig.maimaidata.shared.resources.friends_viewers_never_used
import com.paperpig.maimaidata.shared.resources.friends_viewers_revoke
import com.paperpig.maimaidata.shared.resources.friends_viewers_revoke_message
import com.paperpig.maimaidata.shared.resources.friends_viewers_unnamed
import com.paperpig.maimaidata.shared.resources.friend_action_remove
import com.paperpig.maimaidata.shared.resources.friend_remove_message
import com.paperpig.maimaidata.shared.resources.friend_remove_title
import com.paperpig.maimaidata.shared.resources.ic_trash_outline
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val ViewerDeleteRed = Color(0xFFFF4646)

@Composable
internal fun FriendManageDialogs(
    dialog: FriendManageDialog,
    formatViewerTimestamp: (Long) -> String,
    onDismiss: () -> Unit,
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
    onConfirmRemoveFriend: () -> Unit
) {
    when (dialog) {
        is FriendManageDialog.OAuthNotice -> AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaimaiColors.CardSurface,
            title = {
                Text(
                    text = stringResource(Res.string.friends_oauth_notice_title, dialog.source.displayLabel),
                    color = MaimaiColors.PrimaryText
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(Res.string.friends_oauth_notice_message, dialog.source.displayLabel),
                        color = MaimaiColors.PrimaryText,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleOAuthNoticeDontShowAgain(!dialog.dontShowAgain) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = dialog.dontShowAgain,
                            onCheckedChange = onToggleOAuthNoticeDontShowAgain,
                            colors = CheckboxDefaults.colors(checkedColor = MaimaiColors.BrandPrimary)
                        )
                        Text(
                            text = stringResource(Res.string.friends_oauth_notice_dont_show_again),
                            color = MaimaiColors.SecondaryText,
                            fontSize = 13.sp
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(Res.string.common_cancel), color = MaimaiColors.SecondaryText)
                }
            },
            confirmButton = {
                TextButton(onClick = onConfirmOAuthNotice) {
                    Text(stringResource(Res.string.friends_oauth_notice_continue), color = MaimaiColors.BrandPrimary)
                }
            }
        )

        is FriendManageDialog.OwnerAuthExpired -> AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaimaiColors.CardSurface,
            title = {
                Text(
                    text = stringResource(Res.string.friends_share_authorization_expired),
                    color = MaimaiColors.PrimaryText
                )
            },
            text = {
                Text(
                    text = stringResource(Res.string.friends_share_reauthorize_message, dialog.source.displayLabel),
                    color = MaimaiColors.SecondaryText
                )
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(Res.string.common_cancel), color = MaimaiColors.SecondaryText)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDismiss()
                        onRequestReauthorize(dialog.source)
                    }
                ) {
                    Text(stringResource(Res.string.friends_share_action_reauthorize), color = MaimaiColors.BrandPrimary)
                }
            }
        )

        is FriendManageDialog.WrongOwnerAccount -> AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaimaiColors.CardSurface,
            title = {
                Text(
                    text = stringResource(Res.string.friends_share_wrong_owner_title),
                    color = MaimaiColors.PrimaryText
                )
            },
            text = {
                Text(
                    text = stringResource(
                        Res.string.friends_share_wrong_owner_message,
                        dialog.expectedIdentifier,
                        dialog.actualIdentifier
                    ),
                    color = MaimaiColors.SecondaryText
                )
            },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(Res.string.common_confirm), color = MaimaiColors.BrandPrimary)
                }
            }
        )

        is FriendManageDialog.CreateInvite -> AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaimaiColors.CardSurface,
            title = {
                Text(
                    text = stringResource(Res.string.friends_invite_dialog_title),
                    color = MaimaiColors.PrimaryText
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(Res.string.friends_invite_dialog_message),
                        color = MaimaiColors.SecondaryText,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = dialog.label,
                        onValueChange = onInviteLabelChange,
                        placeholder = { Text(stringResource(Res.string.friends_invite_label_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("friend_invite_label_input")
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(Res.string.common_cancel), color = MaimaiColors.SecondaryText)
                }
            },
            confirmButton = {
                TextButton(onClick = onSubmitCreateInvite) {
                    Text(stringResource(Res.string.friends_invite_generate), color = MaimaiColors.BrandPrimary)
                }
            }
        )

        is FriendManageDialog.InviteResult -> AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaimaiColors.CardSurface,
            title = {
                Text(
                    text = stringResource(Res.string.friends_invite_result_title),
                    color = MaimaiColors.PrimaryText
                )
            },
            text = {
                Text(
                    text = stringResource(Res.string.friends_invite_result_message, dialog.code),
                    color = MaimaiColors.PrimaryText
                )
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { onShareInviteCode(dialog.code) }) {
                        Text(stringResource(Res.string.friends_invite_share), color = MaimaiColors.PrimaryText)
                    }
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(Res.string.common_cancel), color = MaimaiColors.SecondaryText)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onCopyInviteCode(dialog.code) }) {
                    Text(stringResource(Res.string.friends_invite_copy), color = MaimaiColors.BrandPrimary)
                }
            }
        )

        is FriendManageDialog.ViewersEmpty -> AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaimaiColors.CardSurface,
            title = {
                Text(
                    text = stringResource(Res.string.friends_viewers_dialog_title, dialog.source.displayLabel),
                    color = MaimaiColors.PrimaryText
                )
            },
            text = {
                Text(
                    text = stringResource(Res.string.friends_viewers_empty),
                    color = MaimaiColors.SecondaryText
                )
            },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(Res.string.common_confirm), color = MaimaiColors.BrandPrimary)
                }
            }
        )

        is FriendManageDialog.ViewersList -> AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaimaiColors.CardSurface,
            title = {
                Text(
                    text = stringResource(Res.string.friends_viewers_dialog_title, dialog.source.displayLabel),
                    color = MaimaiColors.PrimaryText
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    items(items = dialog.viewers, key = { it.id }) { viewer ->
                        ViewerItemCard(
                            viewer = viewer,
                            formatTimestamp = formatViewerTimestamp,
                            onRevoke = { onRequestRevokeViewer(viewer) }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(Res.string.common_cancel), color = MaimaiColors.SecondaryText)
                }
            }
        )

        is FriendManageDialog.ConfirmRevokeViewer -> {
            val viewerName = dialog.target.label.ifBlank { stringResource(Res.string.friends_viewers_unnamed) }
            AlertDialog(
                onDismissRequest = onCancelRevokeViewer,
                containerColor = MaimaiColors.CardSurface,
                title = {
                    Text(
                        text = stringResource(Res.string.friends_viewers_revoke),
                        color = MaimaiColors.PrimaryText
                    )
                },
                text = {
                    Text(
                        text = stringResource(Res.string.friends_viewers_revoke_message, viewerName),
                        color = MaimaiColors.SecondaryText
                    )
                },
                dismissButton = {
                    TextButton(onClick = onCancelRevokeViewer) {
                        Text(stringResource(Res.string.common_cancel), color = MaimaiColors.SecondaryText)
                    }
                },
                confirmButton = {
                    TextButton(onClick = onConfirmRevokeViewer) {
                        Text(stringResource(Res.string.friends_viewers_revoke), color = ViewerDeleteRed)
                    }
                }
            )
        }

        is FriendManageDialog.ConfirmUnbindOwner -> AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaimaiColors.CardSurface,
            title = {
                Text(
                    text = stringResource(Res.string.friends_unbind_title),
                    color = MaimaiColors.PrimaryText
                )
            },
            text = {
                Text(
                    text = stringResource(Res.string.friends_unbind_message, dialog.accountLabel),
                    color = MaimaiColors.SecondaryText
                )
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(Res.string.common_cancel), color = MaimaiColors.SecondaryText)
                }
            },
            confirmButton = {
                TextButton(onClick = onConfirmUnbindOwner) {
                    Text(stringResource(Res.string.friends_share_action_unbind), color = ViewerDeleteRed)
                }
            }
        )

        is FriendManageDialog.UnbindFailedReauthorize -> AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaimaiColors.CardSurface,
            title = {
                Text(
                    text = stringResource(Res.string.friends_unbind_failed_title),
                    color = MaimaiColors.PrimaryText
                )
            },
            text = {
                Text(
                    text = stringResource(Res.string.friends_unbind_reauthorize),
                    color = MaimaiColors.SecondaryText
                )
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(Res.string.common_cancel), color = MaimaiColors.SecondaryText)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDismiss()
                        onStartReauthorizeDirect(dialog.source)
                    }
                ) {
                    Text(stringResource(Res.string.friends_share_action_reauthorize), color = MaimaiColors.BrandPrimary)
                }
            }
        )

        is FriendManageDialog.RedeemCode -> AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaimaiColors.CardSurface,
            title = {
                Text(
                    text = stringResource(Res.string.friends_redeem_dialog_title),
                    color = MaimaiColors.PrimaryText
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(Res.string.friends_redeem_dialog_message),
                        color = MaimaiColors.SecondaryText,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = dialog.code,
                        onValueChange = onRedeemCodeChange,
                        placeholder = { Text(stringResource(Res.string.friends_redeem_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            autoCorrectEnabled = false
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("friend_redeem_code_input")
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(Res.string.common_cancel), color = MaimaiColors.SecondaryText)
                }
            },
            confirmButton = {
                TextButton(onClick = onSubmitRedeemCode) {
                    Text(stringResource(Res.string.friends_redeem_confirm), color = MaimaiColors.BrandPrimary)
                }
            }
        )

        is FriendManageDialog.ConfirmRemoveFriend -> AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaimaiColors.CardSurface,
            title = {
                Text(
                    text = stringResource(Res.string.friend_remove_title),
                    color = MaimaiColors.PrimaryText
                )
            },
            text = {
                Text(
                    text = stringResource(Res.string.friend_remove_message, dialog.friend.effectiveDisplayName),
                    color = MaimaiColors.SecondaryText
                )
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(Res.string.common_cancel), color = MaimaiColors.SecondaryText)
                }
            },
            confirmButton = {
                TextButton(onClick = onConfirmRemoveFriend) {
                    Text(stringResource(Res.string.friend_action_remove), color = ViewerDeleteRed)
                }
            }
        )
    }
}

@Composable
private fun ViewerItemCard(
    viewer: SharedOwnerViewer,
    formatTimestamp: (Long) -> String,
    onRevoke: () -> Unit
) {
    val name = viewer.label.ifBlank { stringResource(Res.string.friends_viewers_unnamed) }
    val created = formatTimestamp(viewer.createdAt)
    val lastUsed = if (viewer.lastUsedAt > 0L) {
        formatTimestamp(viewer.lastUsedAt)
    } else {
        stringResource(Res.string.friends_viewers_never_used)
    }

    Surface(
        color = MaimaiColors.StatusBoxSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaimaiColors.CardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 10.dp, end = 6.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    color = Color.Black,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(Res.string.friends_viewers_created_at, created),
                    color = MaimaiColors.SecondaryText,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(Res.string.friends_viewers_last_used_at, lastUsed),
                    color = MaimaiColors.SecondaryText,
                    fontSize = 12.sp
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = onRevoke,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    painter = painterResource(Res.drawable.ic_trash_outline),
                    contentDescription = stringResource(Res.string.friends_viewers_revoke),
                    tint = ViewerDeleteRed,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

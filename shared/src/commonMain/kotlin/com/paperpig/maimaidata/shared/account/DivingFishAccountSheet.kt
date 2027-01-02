package com.paperpig.maimaidata.shared.account

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.account_management
import com.paperpig.maimaidata.shared.resources.common_cancel
import com.paperpig.maimaidata.shared.resources.current_diving_fish_account
import com.paperpig.maimaidata.shared.resources.delete_account_accessibility
import com.paperpig.maimaidata.shared.resources.delete_account_action
import com.paperpig.maimaidata.shared.resources.delete_current_account_message
import com.paperpig.maimaidata.shared.resources.delete_saved_account_message
import com.paperpig.maimaidata.shared.resources.diving_fish_account_list_hint
import com.paperpig.maimaidata.shared.resources.no_saved_accounts
import com.paperpig.maimaidata.shared.resources.remove_saved_account
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DivingFishAccountSheet(
    accounts: List<ManagedDivingFishAccount>,
    onSelectAccount: (String) -> Unit,
    onRequestDeleteAccount: (ManagedDivingFishAccount) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaimaiColors.CardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = stringResource(Res.string.account_management),
                style = MaterialTheme.typography.titleLarge,
                color = MaimaiColors.PrimaryText,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            )

            if (accounts.isEmpty()) {
                Text(
                    text = stringResource(Res.string.no_saved_accounts),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaimaiColors.SecondaryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .testTag("diving_fish_account_empty_state")
                )
            } else {
                Text(
                    text = stringResource(Res.string.diving_fish_account_list_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaimaiColors.SecondaryText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 8.dp)
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    items(
                        items = accounts,
                        key = { it.username }
                    ) { account ->
                        DivingFishAccountRow(
                            account = account,
                            onSelect = { onSelectAccount(account.username) },
                            onDelete = { onRequestDeleteAccount(account) }
                        )
                        HorizontalDivider(
                            color = MaimaiColors.CardStroke,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DivingFishAccountRow(
    account: ManagedDivingFishAccount,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    val deleteAccessibility = stringResource(
        Res.string.delete_account_accessibility,
        account.username
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onSelect)
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        ) {
            Text(
                text = account.username,
                style = MaterialTheme.typography.bodyLarge,
                color = MaimaiColors.PrimaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (account.isCurrent) {
                Text(
                    text = stringResource(Res.string.current_diving_fish_account),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaimaiColors.BrandPrimary,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .testTag("diving_fish_account_current_badge")
                )
            }
        }
        Spacer(modifier = Modifier.width(4.dp))
        TextButton(
            onClick = onDelete,
            modifier = Modifier
                .widthIn(min = 64.dp)
                .heightIn(min = 48.dp)
                .testTag("diving_fish_account_delete_button")
                .semantics { contentDescription = deleteAccessibility }
        ) {
            Text(
                text = stringResource(Res.string.delete_account_action),
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
internal fun DivingFishDeleteConfirmDialog(
    account: ManagedDivingFishAccount,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    val message = if (account.isCurrent) {
        stringResource(Res.string.delete_current_account_message, account.username)
    } else {
        stringResource(Res.string.delete_saved_account_message, account.username)
    }
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = MaimaiColors.CardSurface,
        title = {
            Text(
                text = stringResource(Res.string.remove_saved_account),
                style = MaterialTheme.typography.titleMedium,
                color = MaimaiColors.PrimaryText
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaimaiColors.SecondaryText
            )
        },
        dismissButton = {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag("diving_fish_cancel_delete_button")
            ) {
                Text(
                    text = stringResource(Res.string.common_cancel),
                    color = MaimaiColors.SecondaryText
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("diving_fish_confirm_delete_button")
            ) {
                Text(
                    text = stringResource(Res.string.delete_account_action),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    )
}

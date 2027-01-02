package com.paperpig.maimaidata.shared.settings

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.about
import com.paperpig.maimaidata.shared.resources.app_name
import com.paperpig.maimaidata.shared.resources.common_cancel
import com.paperpig.maimaidata.shared.resources.common_confirm
import com.paperpig.maimaidata.shared.resources.feedback
import com.paperpig.maimaidata.shared.resources.fit_diff_update_date
import com.paperpig.maimaidata.shared.resources.ic_chevron_right
import com.paperpig.maimaidata.shared.resources.local_data_version
import com.paperpig.maimaidata.shared.resources.project_url
import com.paperpig.maimaidata.shared.resources.settings
import com.paperpig.maimaidata.shared.resources.settings_check_app_update
import com.paperpig.maimaidata.shared.resources.settings_checking_update
import com.paperpig.maimaidata.shared.resources.settings_enable_alias_search
import com.paperpig.maimaidata.shared.resources.settings_enable_charter_search
import com.paperpig.maimaidata.shared.resources.settings_enable_show_alias
import com.paperpig.maimaidata.shared.resources.settings_nickname
import com.paperpig.maimaidata.shared.resources.settings_nickname_dialog_title
import com.paperpig.maimaidata.shared.resources.settings_nickname_not_set
import com.paperpig.maimaidata.shared.resources.settings_use_diving_fish_nickname
import com.paperpig.maimaidata.shared.ui.MaimaiCard
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import com.paperpig.maimaidata.shared.ui.MaimaiTheme
import com.paperpig.maimaidata.shared.ui.MaimaiTopBar
import com.paperpig.maimaidata.shared.update.AppUpdateConfirmDialog
import com.paperpig.maimaidata.shared.update.AppUpdateInfo
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun SettingsFlowScreen(
    destination: SettingsDestination,
    onDestinationChange: (SettingsDestination) -> Unit,
    settings: AppSettingsValues,
    aboutInfo: AboutInfo,
    isCheckingUpdate: Boolean,
    pendingUpdate: AppUpdateInfo?,
    onEnableShowAliasChange: (Boolean) -> Unit,
    onEnableAliasSearchChange: (Boolean) -> Unit,
    onEnableCharterSearchChange: (Boolean) -> Unit,
    onEnableDivingFishNicknameChange: (Boolean) -> Unit,
    onNicknameChange: (String) -> Unit,
    onCheckAppUpdate: () -> Unit,
    onDownloadUpdate: (String) -> Unit,
    onIgnoreUpdate: (String) -> Unit,
    onDismissUpdateDialog: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    MaimaiTheme {
        var showNicknameDialog by rememberSaveable { mutableStateOf(false) }
        var nicknameDraft by rememberSaveable { mutableStateOf(settings.nickname) }

        val title = when (destination) {
            SettingsDestination.SETTINGS -> stringResource(Res.string.settings)
            SettingsDestination.ABOUT -> stringResource(Res.string.about)
        }
        val handleBack: () -> Unit = when (destination) {
            SettingsDestination.SETTINGS -> onNavigateBack
            SettingsDestination.ABOUT -> {
                { onDestinationChange(SettingsDestination.SETTINGS) }
            }
        }

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaimaiColors.CanvasBackground)
        ) {
            MaimaiTopBar(
                title = title,
                onNavigateBack = handleBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(
                        WindowInsets.navigationBars
                            .union(WindowInsets.ime)
                            .union(
                                WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                            )
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (destination) {
                    SettingsDestination.SETTINGS -> {
                        SettingsContent(
                            settings = settings,
                            isCheckingUpdate = isCheckingUpdate,
                            onEnableShowAliasChange = onEnableShowAliasChange,
                            onEnableAliasSearchChange = onEnableAliasSearchChange,
                            onEnableCharterSearchChange = onEnableCharterSearchChange,
                            onEnableDivingFishNicknameChange = onEnableDivingFishNicknameChange,
                            onOpenNicknameDialog = {
                                nicknameDraft = settings.nickname
                                showNicknameDialog = true
                            },
                            onCheckAppUpdate = onCheckAppUpdate,
                            onOpenAbout = { onDestinationChange(SettingsDestination.ABOUT) }
                        )
                    }

                    SettingsDestination.ABOUT -> {
                        AboutContent(
                            aboutInfo = aboutInfo,
                            onOpenUrl = onOpenUrl
                        )
                    }
                }
            }
        }

        if (showNicknameDialog) {
            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                focusRequester.requestFocus()
            }
            AlertDialog(
                onDismissRequest = { showNicknameDialog = false },
                containerColor = MaimaiColors.CardSurface,
                title = {
                    Text(
                        text = stringResource(Res.string.settings_nickname_dialog_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaimaiColors.PrimaryText
                    )
                },
                text = {
                    OutlinedTextField(
                        value = nicknameDraft,
                        onValueChange = { nicknameDraft = it },
                        label = {
                            Text(text = stringResource(Res.string.settings_nickname))
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                },
                dismissButton = {
                    TextButton(onClick = { showNicknameDialog = false }) {
                        Text(
                            text = stringResource(Res.string.common_cancel),
                            color = MaimaiColors.SecondaryText
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onNicknameChange(nicknameDraft)
                            showNicknameDialog = false
                        }
                    ) {
                        Text(
                            text = stringResource(Res.string.common_confirm),
                            color = MaimaiColors.BrandPrimary
                        )
                    }
                }
            )
        }

        pendingUpdate?.let { update ->
            AppUpdateConfirmDialog(
                update = update,
                onDownload = onDownloadUpdate,
                onIgnore = onIgnoreUpdate,
                onDismiss = onDismissUpdateDialog
            )
        }
    }
}

@Composable
private fun SettingsContent(
    settings: AppSettingsValues,
    isCheckingUpdate: Boolean,
    onEnableShowAliasChange: (Boolean) -> Unit,
    onEnableAliasSearchChange: (Boolean) -> Unit,
    onEnableCharterSearchChange: (Boolean) -> Unit,
    onEnableDivingFishNicknameChange: (Boolean) -> Unit,
    onOpenNicknameDialog: () -> Unit,
    onCheckAppUpdate: () -> Unit,
    onOpenAbout: () -> Unit
) {
    MaimaiCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_enable_show_alias),
                checked = settings.enableShowAlias,
                onCheckedChange = onEnableShowAliasChange
            )
            SettingsDivider()
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_enable_alias_search),
                checked = settings.enableAliasSearch,
                onCheckedChange = onEnableAliasSearchChange
            )
            SettingsDivider()
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_enable_charter_search),
                checked = settings.enableCharterSearch,
                onCheckedChange = onEnableCharterSearchChange
            )
        }
    }

    MaimaiCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_use_diving_fish_nickname),
                checked = settings.enableDivingFishNickname,
                onCheckedChange = onEnableDivingFishNicknameChange
            )
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(Res.string.settings_nickname),
                summary = settings.nickname.ifEmpty {
                    stringResource(Res.string.settings_nickname_not_set)
                },
                onClick = onOpenNicknameDialog
            )
        }
    }

    MaimaiCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            SettingsActionRow(
                title = stringResource(Res.string.settings_check_app_update),
                summary = if (isCheckingUpdate) {
                    stringResource(Res.string.settings_checking_update)
                } else {
                    null
                },
                enabled = !isCheckingUpdate,
                trailing = if (isCheckingUpdate) {
                    {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaimaiColors.BrandPrimary
                        )
                    }
                } else {
                    null
                },
                onClick = onCheckAppUpdate
            )
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(Res.string.about),
                trailing = { ChevronIcon() },
                onClick = onOpenAbout
            )
        }
    }
}

@Composable
private fun AboutContent(
    aboutInfo: AboutInfo,
    onOpenUrl: (String) -> Unit
) {
    MaimaiCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            SettingsInfoRow(
                title = stringResource(Res.string.app_name),
                summary = aboutInfo.appVersion
            )
            SettingsDivider()
            SettingsInfoRow(
                title = stringResource(Res.string.local_data_version),
                summary = aboutInfo.localDataVersion
            )
            SettingsDivider()
            SettingsInfoRow(
                title = stringResource(Res.string.fit_diff_update_date),
                summary = aboutInfo.chartStatsUpdatedAt
            )
        }
    }

    MaimaiCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            SettingsActionRow(
                title = stringResource(Res.string.project_url),
                summary = aboutInfo.projectUrl,
                trailing = { ChevronIcon() },
                onClick = { onOpenUrl(aboutInfo.projectUrl) }
            )
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(Res.string.feedback),
                summary = aboutInfo.feedbackUrl,
                trailing = { ChevronIcon() },
                onClick = { onOpenUrl(aboutInfo.feedbackUrl) }
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(
                value = checked,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaimaiColors.PrimaryText,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            interactionSource = interactionSource
        )
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    summary: String? = null,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.6f)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaimaiColors.PrimaryText
            )
            if (summary != null) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaimaiColors.SecondaryText,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
private fun SettingsInfoRow(
    title: String,
    summary: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaimaiColors.PrimaryText
        )
        Text(
            text = summary,
            style = MaterialTheme.typography.bodySmall,
            color = MaimaiColors.SecondaryText,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = MaimaiColors.CardStroke,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun ChevronIcon() {
    Icon(
        painter = painterResource(Res.drawable.ic_chevron_right),
        contentDescription = null,
        tint = MaimaiColors.SecondaryText,
        modifier = Modifier.size(20.dp)
    )
}

package com.paperpig.maimaidata.shared.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.common_cancel
import com.paperpig.maimaidata.shared.resources.maimai_data_update_default_content
import com.paperpig.maimaidata.shared.resources.maimai_data_update_download
import com.paperpig.maimaidata.shared.resources.maimai_data_update_ignore
import com.paperpig.maimaidata.shared.resources.maimai_data_update_title
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import org.jetbrains.compose.resources.stringResource

@Composable
fun AppUpdateConfirmDialog(
    update: AppUpdateInfo,
    onDownload: (String) -> Unit,
    onIgnore: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val defaultContent = stringResource(Res.string.maimai_data_update_default_content)
    val releaseNotes = AppUpdateChecker.formatReleaseNotes(update.releaseNotes, defaultContent)
    val compactPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaimaiColors.CardSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 16.dp)
            ) {
                Text(
                    text = stringResource(Res.string.maimai_data_update_title, update.version),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaimaiColors.PrimaryText
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = releaseNotes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaimaiColors.SecondaryText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState())
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            onIgnore(update.version)
                            onDismiss()
                        },
                        contentPadding = compactPadding
                    ) {
                        Text(
                            text = stringResource(Res.string.maimai_data_update_ignore),
                            color = MaimaiColors.SecondaryText
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            contentPadding = compactPadding
                        ) {
                            Text(
                                text = stringResource(Res.string.common_cancel),
                                color = MaimaiColors.SecondaryText
                            )
                        }
                        TextButton(
                            onClick = {
                                onDownload(update.downloadUrl)
                                onDismiss()
                            },
                            contentPadding = compactPadding
                        ) {
                            Text(
                                text = stringResource(Res.string.maimai_data_update_download),
                                color = MaimaiColors.BrandPrimary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

package com.paperpig.maimaidata.shared.update

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.paperpig.maimaidata.shared.ui.MaimaiTheme

@Composable
fun MainUpdateOverlay(
    progress: SongDataUpdateProgress?,
    isImeVisible: Boolean,
    pendingAppUpdate: AppUpdateInfo?,
    pendingDataUpdate: SongDataUpdateInfo?,
    onDownloadAppUpdate: (String) -> Unit,
    onIgnoreAppUpdate: (String) -> Unit,
    onDismissAppUpdate: () -> Unit,
    onConfirmDataUpdate: (SongDataUpdateInfo) -> Unit,
    onDismissDataUpdate: () -> Unit
) {
    MaimaiTheme {
        if (progress != null && !isImeVisible) {
            SongDataUpdateCapsule(
                progress = progress,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        if (pendingAppUpdate != null) {
            AppUpdateConfirmDialog(
                update = pendingAppUpdate,
                onDownload = onDownloadAppUpdate,
                onIgnore = onIgnoreAppUpdate,
                onDismiss = onDismissAppUpdate
            )
        } else if (pendingDataUpdate != null) {
            SongDataUpdateConfirmDialog(
                update = pendingDataUpdate,
                onDownload = onConfirmDataUpdate,
                onDismiss = onDismissDataUpdate
            )
        }
    }
}

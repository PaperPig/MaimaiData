package com.paperpig.maimaidata.shared.update

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.maimai_data_update_applying
import com.paperpig.maimaidata.shared.resources.maimai_data_update_downloaded_size
import com.paperpig.maimaidata.shared.resources.maimai_data_update_downloading
import com.paperpig.maimaidata.shared.resources.maimai_data_update_file_size
import com.paperpig.maimaidata.shared.resources.maimai_data_update_percent
import com.paperpig.maimaidata.shared.ui.MaimaiColors
import org.jetbrains.compose.resources.stringResource

@Composable
fun SongDataUpdateCapsule(
    progress: SongDataUpdateProgress,
    modifier: Modifier = Modifier
) {
    val download = progress as? SongDataUpdateProgress.Downloading
    val percent = download?.percent?.coerceIn(0, 100)
    val status = if (download == null) {
        stringResource(Res.string.maimai_data_update_applying)
    } else {
        stringResource(Res.string.maimai_data_update_downloading)
    }
    val sizeText = download?.let {
        val downloaded = AppUpdateChecker.formatShortByteSize(it.downloadedBytes)
        val total = it.totalBytes?.let(AppUpdateChecker::formatShortByteSize)
        if (total != null) {
            stringResource(Res.string.maimai_data_update_file_size, downloaded, total)
        } else {
            stringResource(Res.string.maimai_data_update_downloaded_size, downloaded)
        }
    }
    val percentText = percent?.let {
        stringResource(Res.string.maimai_data_update_percent, it)
    }
    val accessibilityDescription = listOfNotNull(status, sizeText, percentText).joinToString("，")

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaimaiColors.UpdateCapsuleSurface,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, MaimaiColors.UpdateCapsuleStroke),
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = accessibilityDescription }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .clearAndSetSemantics {},
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (percent == null) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = MaimaiColors.BrandPrimary,
                    trackColor = MaimaiColors.UpdateIndicatorTrack,
                    strokeWidth = 2.dp,
                    strokeCap = StrokeCap.Round
                )
            } else {
                val animatedProgress by animateFloatAsState(
                    targetValue = percent / 100f,
                    animationSpec = tween(durationMillis = 150),
                    label = "songDataUpdateProgress"
                )
                CircularProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.size(22.dp),
                    color = MaimaiColors.BrandPrimary,
                    trackColor = MaimaiColors.UpdateIndicatorTrack,
                    strokeWidth = 2.dp,
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp
                )
            }

            // 预留标题与文件大小两行高度，切换到入库阶段时避免胶囊缩矮并垂直居中单行状态。
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 9.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Column(modifier = Modifier.alpha(0f)) {
                    Text(
                        text = status,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                    Text(
                        text = sizeText ?: "0 B",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1
                    )
                }
                if (sizeText != null) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = status,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaimaiColors.UpdateLabelText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = sizeText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaimaiColors.SecondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text(
                        text = status,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaimaiColors.UpdateLabelText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (percentText != null) {
                Text(
                    text = percentText,
                    modifier = Modifier.padding(start = 8.dp),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaimaiColors.PrimaryDark,
                    maxLines = 1
                )
            }
        }
    }
}

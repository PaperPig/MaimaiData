package com.paperpig.maimaidata.shared.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale

sealed interface MaimaiImageSource {
    data class RemoteUrl(val url: String, val targetSizeDp: Int? = null) : MaimaiImageSource
    data class VersionPlate(val assetKey: String) : MaimaiImageSource
    data class VersionLogo(val logoKey: String) : MaimaiImageSource
    data class RecordRank(val rate: String) : MaimaiImageSource
    data class RecordFc(val fc: String) : MaimaiImageSource
    data class RecordFs(val fs: String) : MaimaiImageSource
    data class DxStarBadge(val stars: Int) : MaimaiImageSource
    data object DeluxeBadge : MaimaiImageSource
    data object StandardBadge : MaimaiImageSource
    data object UtagePartyMark : MaimaiImageSource
    data object JacketPlaceholder : MaimaiImageSource
    data object TipsIcon : MaimaiImageSource
    data object CoverSaveIcon : MaimaiImageSource
    data object CoverShareIcon : MaimaiImageSource
    data class ProberDifficultyBanner(val levelIndex: Int) : MaimaiImageSource
    data object ProberLevelBox : MaimaiImageSource
    data object ProberRatingIcon : MaimaiImageSource
    data object ProberDxTypeIcon : MaimaiImageSource
    data object ProberStandardTypeIcon : MaimaiImageSource
    data object ProberTabIndicator : MaimaiImageSource
    data object ProberDividerLeft : MaimaiImageSource
    data object ProberDividerRight : MaimaiImageSource
}

interface MaimaiImageRenderer {
    @Composable
    fun rememberPainter(source: MaimaiImageSource): Painter?
}

val LocalMaimaiImageRenderer = staticCompositionLocalOf<MaimaiImageRenderer> {
    error("No MaimaiImageRenderer provided")
}

@Composable
fun MaimaiImage(
    source: MaimaiImageSource,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    colorFilter: ColorFilter? = null
) {
    val painter = LocalMaimaiImageRenderer.current.rememberPainter(source)
    if (painter != null) {
        Image(
            painter = painter,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
            colorFilter = colorFilter
        )
    } else {
        Spacer(modifier = modifier)
    }
}

package com.paperpig.maimaidata.shared.ios

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import com.paperpig.maimaidata.shared.ui.MaimaiImageRenderer
import com.paperpig.maimaidata.shared.ui.MaimaiImageSource

/**
 * Placeholder [MaimaiImageRenderer] for early iOS bring-up (I1).
 * Prevents [com.paperpig.maimaidata.shared.ui.LocalMaimaiImageRenderer] default error.
 * Replaced with real asset & remote image loading in I2a.
 */
object IosPlaceholderImageRenderer : MaimaiImageRenderer {
    @Composable
    override fun rememberPainter(source: MaimaiImageSource): Painter? = null
}

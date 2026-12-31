package com.paperpig.maimaidata.shared.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object MaimaiColors {
    val BrandPrimary = Color(0xFFFA3582)
    val CanvasBackground = Color(0xFFF4F6FA)
    val CardSurface = Color(0xFFFFFFFF)
    val PrimaryText = Color(0xFF1D2839)
    val SecondaryText = Color(0xFF516075)
    val CardStroke = Color(0xFFE6E8EC)
    val MutedSurface = Color(0xFFEEF2F7)
    val StatusBoxSurface = Color(0xFFF7F8FA)
    val GreatSurface = Color(0xFFFBEAF2)
    val GreatText = Color(0xFF9D3264)
    val GoodSurface = Color(0xFFE9F6EF)
    val GoodText = Color(0xFF20683F)
}

private val MaimaiLightColorScheme = lightColorScheme(
    primary = MaimaiColors.BrandPrimary,
    onPrimary = Color.White,
    background = MaimaiColors.CanvasBackground,
    onBackground = MaimaiColors.PrimaryText,
    surface = MaimaiColors.CardSurface,
    onSurface = MaimaiColors.PrimaryText,
    onSurfaceVariant = MaimaiColors.SecondaryText,
    outline = MaimaiColors.CardStroke
)

@Composable
fun MaimaiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MaimaiLightColorScheme,
        content = content
    )
}

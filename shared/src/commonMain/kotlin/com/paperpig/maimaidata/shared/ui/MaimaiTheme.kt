package com.paperpig.maimaidata.shared.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object MaimaiColors {
    val BrandPrimary = Color(0xFFFA3582)
    val PrimaryDark = Color(0xFFC21A5B)
    val CanvasBackground = Color(0xFFF4F6FA)
    val CardSurface = Color(0xFFFFFFFF)
    val PrimaryText = Color(0xFF1D2839)
    val SecondaryText = Color(0xFF516075)
    val CardStroke = Color(0xFFE6E8EC)
    val ControlOutline = Color(0xFF7A8699)
    val MutedSurface = Color(0xFFEEF2F7)
    val ProgressTrack = Color(0xFFDDE3EC)
    val StatusBoxSurface = Color(0xFFF7F8FA)
    val GreatSurface = Color(0xFFFBEAF2)
    val GreatText = Color(0xFF9D3264)
    val GoodSurface = Color(0xFFE9F6EF)
    val GoodText = Color(0xFF20683F)
    val IncreaseText = Color(0xFFB02A41)
    val TtsButtonBackground = Color(0xB31B2330)
    val TtsPopupBackground = Color(0xE61B2330)
    val TtsStroke = Color(0x40FFFFFF)
    val DifficultyBasic = Color(0xFF6FD43D)
    val DifficultyAdvanced = Color(0xFFF8B709)
    val DifficultyExpert = Color(0xFFFF818D)
    val DifficultyMaster = Color(0xFF9F51DC)
    val DifficultyReMasterBorder = Color(0xFFEDD2F1)
    val UpdateCapsuleSurface = Color(0xFFFFF2F7)
    val UpdateCapsuleStroke = Color(0xFFFFD4E5)
    val UpdateIndicatorTrack = Color(0x1FFA3582)
    val UpdateLabelText = Color(0xFF333333)
}

private val MaimaiLightColorScheme = lightColorScheme(
    primary = MaimaiColors.BrandPrimary,
    onPrimary = Color.White,
    background = MaimaiColors.CanvasBackground,
    onBackground = MaimaiColors.PrimaryText,
    surface = MaimaiColors.CardSurface,
    onSurface = MaimaiColors.PrimaryText,
    onSurfaceVariant = MaimaiColors.SecondaryText,
    outline = MaimaiColors.ControlOutline,
    outlineVariant = MaimaiColors.CardStroke,
    surfaceContainer = MaimaiColors.CardSurface,
    surfaceContainerHigh = MaimaiColors.CardSurface,
    surfaceContainerHighest = MaimaiColors.MutedSurface
)

@Composable
fun MaimaiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MaimaiLightColorScheme,
        content = content
    )
}

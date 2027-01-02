package com.paperpig.maimaidata.shared.imageviewer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import kotlin.math.roundToInt

private const val COVER_OPEN_ANIMATION_MS = 280
private const val COVER_CLOSE_ANIMATION_MS = 240

@Composable
fun SharedCoverViewerOverlay(
    isOpen: Boolean,
    sourceBoundsInRoot: Rect?,
    imagePainter: Painter?,
    showActionButtons: Boolean,
    onSaveClick: () -> Unit,
    onShareClick: () -> Unit,
    onDismissRequest: () -> Unit,
    onClosed: () -> Unit,
    modifier: Modifier = Modifier,
    sourceCornerRadius: Dp = 14.dp
) {
    val density = LocalDensity.current
    val currentOnClosed by rememberUpdatedState(onClosed)
    val progress = remember { Animatable(0f) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var currentTransform by remember { mutableStateOf(ZoomTransform()) }
    var closingStartRect by remember { mutableStateOf<Rect?>(null) }

    val containerWidth = containerSize.width.toFloat()
    val containerHeight = containerSize.height.toFloat()
    val imageSize = imagePainter?.intrinsicSize
    val imageWidth = if (imageSize != null && imageSize.isSpecified && imageSize.width > 0f) {
        imageSize.width
    } else {
        1f
    }
    val imageHeight = if (imageSize != null && imageSize.isSpecified && imageSize.height > 0f) {
        imageSize.height
    } else {
        1f
    }

    val fitBounds = ImageZoomMath.computeVisualBounds(
        containerWidth = containerWidth,
        containerHeight = containerHeight,
        imageWidth = imageWidth,
        imageHeight = imageHeight
    )
    val fitRect = Rect(
        left = fitBounds.left,
        top = fitBounds.top,
        right = fitBounds.left + fitBounds.width,
        bottom = fitBounds.top + fitBounds.height
    )

    val fallbackSizePx = with(density) { 104.dp.toPx() }
    val resolvedSourceRect = sourceBoundsInRoot ?: Rect(
        left = (containerWidth - fallbackSizePx) / 2f,
        top = (containerHeight - fallbackSizePx) / 2f,
        right = (containerWidth + fallbackSizePx) / 2f,
        bottom = (containerHeight + fallbackSizePx) / 2f
    )

    LaunchedEffect(isOpen) {
        if (isOpen) {
            closingStartRect = null
            currentTransform = ZoomTransform()
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = COVER_OPEN_ANIMATION_MS,
                    easing = FastOutSlowInEasing
                )
            )
        } else {
            val snapshotBounds = ImageZoomMath.computeVisualBounds(
                containerWidth = containerWidth,
                containerHeight = containerHeight,
                imageWidth = imageWidth,
                imageHeight = imageHeight,
                transform = currentTransform
            )
            closingStartRect = Rect(
                left = snapshotBounds.left,
                top = snapshotBounds.top,
                right = snapshotBounds.left + snapshotBounds.width,
                bottom = snapshotBounds.top + snapshotBounds.height
            )
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = COVER_CLOSE_ANIMATION_MS,
                    easing = FastOutSlowInEasing
                )
            )
            currentOnClosed()
        }
    }

    val fraction = progress.value.coerceIn(0f, 1f)
    val settledOpen = isOpen && fraction >= 0.999f

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
    ) {
        if (settledOpen) {
            ImageViewerScreen(
                imagePainter = imagePainter,
                showActionButtons = showActionButtons,
                onSaveClick = onSaveClick,
                onShareClick = onShareClick,
                onTapClose = onDismissRequest,
                onTransformChange = { currentTransform = it },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = fraction))
            )

            if (imagePainter != null && containerSize.width > 0 && containerSize.height > 0) {
                val targetRect = if (isOpen) fitRect else (closingStartRect ?: fitRect)
                val left = resolvedSourceRect.left + (targetRect.left - resolvedSourceRect.left) * fraction
                val top = resolvedSourceRect.top + (targetRect.top - resolvedSourceRect.top) * fraction
                val right = resolvedSourceRect.right + (targetRect.right - resolvedSourceRect.right) * fraction
                val bottom = resolvedSourceRect.bottom + (targetRect.bottom - resolvedSourceRect.bottom) * fraction
                val widthDp = with(density) { (right - left).coerceAtLeast(1f).toDp() }
                val heightDp = with(density) { (bottom - top).coerceAtLeast(1f).toDp() }
                val cornerRadius = lerp(sourceCornerRadius, 0.dp, fraction)

                Image(
                    painter = imagePainter,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                        .size(width = widthDp, height = heightDp)
                        .clip(RoundedCornerShape(cornerRadius))
                )
            }
        }
    }
}

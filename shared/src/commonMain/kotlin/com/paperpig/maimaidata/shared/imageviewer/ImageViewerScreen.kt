package com.paperpig.maimaidata.shared.imageviewer

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.paperpig.maimaidata.shared.resources.Res
import com.paperpig.maimaidata.shared.resources.save_cover
import com.paperpig.maimaidata.shared.resources.share_cover
import com.paperpig.maimaidata.shared.ui.MaimaiImage
import com.paperpig.maimaidata.shared.ui.MaimaiImageSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

private const val DOUBLE_TAP_ANIMATION_MS = 200

@Composable
fun ImageViewerScreen(
    imagePainter: Painter?,
    showActionButtons: Boolean,
    onSaveClick: () -> Unit,
    onShareClick: () -> Unit,
    onTapClose: () -> Unit,
    modifier: Modifier = Modifier,
    onTransformChange: (ZoomTransform) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val currentOnTapClose by rememberUpdatedState(onTapClose)
    val currentOnTransformChange by rememberUpdatedState(onTransformChange)
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var transform by remember { mutableStateOf(ZoomTransform()) }
    var animationJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(transform) {
        currentOnTransformChange(transform)
    }

    val imageSize = imagePainter?.intrinsicSize
    val imageWidth = if (imageSize != null && imageSize.isSpecified && imageSize.width > 0f) {
        imageSize.width
    } else {
        0f
    }
    val imageHeight = if (imageSize != null && imageSize.isSpecified && imageSize.height > 0f) {
        imageSize.height
    } else {
        0f
    }
    val currentImageWidth by rememberUpdatedState(imageWidth)
    val currentImageHeight by rememberUpdatedState(imageHeight)

    LaunchedEffect(containerSize, imageWidth, imageHeight) {
        if (containerSize.width > 0 && containerSize.height > 0) {
            val (clampedX, clampedY) = ImageZoomMath.clampOffset(
                offsetX = transform.offsetX,
                offsetY = transform.offsetY,
                scale = transform.scale,
                containerWidth = containerSize.width.toFloat(),
                containerHeight = containerSize.height.toFloat(),
                imageWidth = imageWidth,
                imageHeight = imageHeight
            )
            if (clampedX != transform.offsetX || clampedY != transform.offsetY) {
                transform = transform.copy(offsetX = clampedX, offsetY = clampedY)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .onSizeChanged { containerSize = it }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { currentOnTapClose() },
                        onDoubleTap = { tapOffset ->
                            val w = containerSize.width.toFloat()
                            val h = containerSize.height.toFloat()
                            if (w <= 0f || h <= 0f) return@detectTapGestures
                            val start = transform
                            val target = ImageZoomMath.doubleTapTarget(
                                current = start,
                                tapX = tapOffset.x,
                                tapY = tapOffset.y,
                                containerWidth = w,
                                containerHeight = h,
                                imageWidth = currentImageWidth,
                                imageHeight = currentImageHeight
                            )
                            animationJob?.cancel()
                            animationJob = scope.launch {
                                animate(
                                    initialValue = 0f,
                                    targetValue = 1f,
                                    animationSpec = tween(durationMillis = DOUBLE_TAP_ANIMATION_MS)
                                ) { fraction, _ ->
                                    transform = ZoomTransform(
                                        scale = start.scale + (target.scale - start.scale) * fraction,
                                        offsetX = start.offsetX + (target.offsetX - start.offsetX) * fraction,
                                        offsetY = start.offsetY + (target.offsetY - start.offsetY) * fraction
                                    )
                                }
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        val touchSlop = viewConfiguration.touchSlop
                        var totalPanX = 0f
                        var totalPanY = 0f
                        var pastTouchSlop = false

                        do {
                            val event = awaitPointerEvent()
                            val pointerCount = event.changes.size
                            val isMultiTouch = pointerCount > 1

                            if (isMultiTouch) {
                                pastTouchSlop = true
                            }

                            val zoomChange = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = false)

                            if (!pastTouchSlop) {
                                totalPanX += pan.x
                                totalPanY += pan.y
                                val distanceSq = totalPanX * totalPanX + totalPanY * totalPanY
                                if (distanceSq > touchSlop * touchSlop || abs(zoomChange - 1f) > 0.02f) {
                                    pastTouchSlop = true
                                }
                            }

                            val shouldTransform = isMultiTouch || (transform.scale > 1.01f && pastTouchSlop)
                            if (shouldTransform && containerSize.width > 0 && containerSize.height > 0) {
                                animationJob?.cancel()
                                val cx = if (centroid.isSpecified) centroid.x else containerSize.width / 2f
                                val cy = if (centroid.isSpecified) centroid.y else containerSize.height / 2f
                                transform = ImageZoomMath.applyTransform(
                                    current = transform,
                                    zoomChange = zoomChange,
                                    panX = pan.x,
                                    panY = pan.y,
                                    centroidX = cx,
                                    centroidY = cy,
                                    containerWidth = containerSize.width.toFloat(),
                                    containerHeight = containerSize.height.toFloat(),
                                    imageWidth = currentImageWidth,
                                    imageHeight = currentImageHeight
                                )
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) {
                                        change.consume()
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
        ) {
            if (imagePainter != null) {
                Image(
                    painter = imagePainter,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = transform.scale
                            scaleY = transform.scale
                            translationX = transform.offsetX
                            translationY = transform.offsetY
                        }
                )
            }
        }

        if (showActionButtons) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(
                        WindowInsets.navigationBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                    )
                    .padding(end = 24.dp, bottom = 24.dp)
            ) {
                MaimaiImage(
                    source = MaimaiImageSource.CoverShareIcon,
                    contentDescription = stringResource(Res.string.share_cover),
                    modifier = Modifier
                        .size(42.dp)
                        .clickable(onClick = onShareClick)
                )
                MaimaiImage(
                    source = MaimaiImageSource.CoverSaveIcon,
                    contentDescription = stringResource(Res.string.save_cover),
                    modifier = Modifier
                        .size(42.dp)
                        .clickable(onClick = onSaveClick)
                )
            }
        }
    }
}

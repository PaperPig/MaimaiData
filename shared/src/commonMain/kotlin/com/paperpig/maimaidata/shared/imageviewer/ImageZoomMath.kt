package com.paperpig.maimaidata.shared.imageviewer

const val MIN_SCALE = 1f
const val DOUBLE_TAP_SCALE = 2.5f
const val MAX_SCALE = 5f

data class ZoomTransform(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f
)

data class VisualBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
)

object ImageZoomMath {
    fun computeFitSize(
        containerWidth: Float,
        containerHeight: Float,
        imageWidth: Float,
        imageHeight: Float
    ): Pair<Float, Float> {
        if (containerWidth <= 0f || containerHeight <= 0f || imageWidth <= 0f || imageHeight <= 0f) {
            return containerWidth.coerceAtLeast(0f) to containerHeight.coerceAtLeast(0f)
        }
        val factor = minOf(containerWidth / imageWidth, containerHeight / imageHeight)
        return (imageWidth * factor) to (imageHeight * factor)
    }

    fun computeVisualBounds(
        containerWidth: Float,
        containerHeight: Float,
        imageWidth: Float,
        imageHeight: Float,
        transform: ZoomTransform = ZoomTransform()
    ): VisualBounds {
        val (fitW, fitH) = computeFitSize(
            containerWidth = containerWidth,
            containerHeight = containerHeight,
            imageWidth = imageWidth,
            imageHeight = imageHeight
        )
        val dispW = fitW * transform.scale
        val dispH = fitH * transform.scale
        val centerX = containerWidth / 2f + transform.offsetX
        val centerY = containerHeight / 2f + transform.offsetY
        return VisualBounds(
            left = centerX - dispW / 2f,
            top = centerY - dispH / 2f,
            width = dispW,
            height = dispH
        )
    }

    fun clampOffset(
        offsetX: Float,
        offsetY: Float,
        scale: Float,
        containerWidth: Float,
        containerHeight: Float,
        imageWidth: Float,
        imageHeight: Float
    ): Pair<Float, Float> {
        val (fitW, fitH) = computeFitSize(
            containerWidth = containerWidth,
            containerHeight = containerHeight,
            imageWidth = imageWidth,
            imageHeight = imageHeight
        )
        val maxX = ((fitW * scale - containerWidth) / 2f).coerceAtLeast(0f)
        val maxY = ((fitH * scale - containerHeight) / 2f).coerceAtLeast(0f)
        return offsetX.coerceIn(-maxX, maxX) to offsetY.coerceIn(-maxY, maxY)
    }

    fun applyTransform(
        current: ZoomTransform,
        zoomChange: Float,
        panX: Float,
        panY: Float,
        centroidX: Float,
        centroidY: Float,
        containerWidth: Float,
        containerHeight: Float,
        imageWidth: Float,
        imageHeight: Float,
        minScale: Float = MIN_SCALE,
        maxScale: Float = MAX_SCALE
    ): ZoomTransform {
        val newScale = (current.scale * zoomChange).coerceIn(minScale, maxScale)
        val ratio = newScale / current.scale
        val cx = centroidX - containerWidth / 2f
        val cy = centroidY - containerHeight / 2f
        val rawX = (current.offsetX - cx) * ratio + cx + panX
        val rawY = (current.offsetY - cy) * ratio + cy + panY
        val (clampedX, clampedY) = clampOffset(
            offsetX = rawX,
            offsetY = rawY,
            scale = newScale,
            containerWidth = containerWidth,
            containerHeight = containerHeight,
            imageWidth = imageWidth,
            imageHeight = imageHeight
        )
        return ZoomTransform(scale = newScale, offsetX = clampedX, offsetY = clampedY)
    }

    fun doubleTapTarget(
        current: ZoomTransform,
        tapX: Float,
        tapY: Float,
        containerWidth: Float,
        containerHeight: Float,
        imageWidth: Float,
        imageHeight: Float,
        targetScale: Float = DOUBLE_TAP_SCALE
    ): ZoomTransform {
        if (current.scale > 1.05f) {
            return ZoomTransform()
        }
        return applyTransform(
            current = ZoomTransform(),
            zoomChange = targetScale,
            panX = 0f,
            panY = 0f,
            centroidX = tapX,
            centroidY = tapY,
            containerWidth = containerWidth,
            containerHeight = containerHeight,
            imageWidth = imageWidth,
            imageHeight = imageHeight
        )
    }
}

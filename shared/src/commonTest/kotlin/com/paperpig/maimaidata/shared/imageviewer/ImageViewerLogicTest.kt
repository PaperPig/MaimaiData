package com.paperpig.maimaidata.shared.imageviewer

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ImageViewerLogicTest {

    private val divingFishBase = "https://www.diving-fish.com/covers/"
    private val lxnsBase = "https://assets.lxns.net/maimai/jacket/"

    private fun assertApprox(expected: Float, actual: Float, tolerance: Float = 0.01f) {
        assertTrue(abs(expected - actual) <= tolerance, "Expected $expected, got $actual")
    }

    @Test
    fun coverResolver_formatsIdsAndFallbackUrls() {
        val standard = CoverImageResolver.resolveCoverSpec(
            rawId = "834",
            thumbnailUrl = "https://example.com/thumb.png",
            divingFishCoverBaseUrl = divingFishBase,
            lxnsCoverBaseUrl = lxnsBase
        )
        assertEquals("00834", standard.fileName)
        assertEquals("${divingFishBase}00834.png", standard.largeCoverUrl)
        assertEquals("${lxnsBase}834.png", standard.fallbackCoverUrl)
        assertEquals("https://example.com/thumb.png", standard.thumbnailUrl)

        val dx = CoverImageResolver.resolveCoverSpec("10834", null, divingFishBase, lxnsBase)
        assertEquals("10834", dx.fileName)
        assertEquals("${divingFishBase}10834.png", dx.largeCoverUrl)
        assertEquals("${lxnsBase}834.png", dx.fallbackCoverUrl)
        assertNull(dx.thumbnailUrl)

        val utage = CoverImageResolver.resolveCoverSpec("100834", "  ", divingFishBase, lxnsBase)
        assertEquals("100834", utage.fileName)
        assertEquals("${divingFishBase}100834.png", utage.largeCoverUrl)
        assertEquals("${lxnsBase}834.png", utage.fallbackCoverUrl)
        assertNull(utage.thumbnailUrl)
    }

    @Test
    fun coverResolver_handlesBlankAndNullIds() {
        val blank = CoverImageResolver.resolveCoverSpec("  ", null, divingFishBase, lxnsBase)
        assertNull(blank.fileName)
        assertNull(blank.fallbackCoverUrl)

        val missing = CoverImageResolver.resolveCoverSpec(null, null, divingFishBase, lxnsBase)
        assertNull(missing.fileName)
        assertNull(missing.fallbackCoverUrl)
    }

    @Test
    fun computeFitSize_preservesAspectRatio() {
        val (sqW, sqH) = ImageZoomMath.computeFitSize(1080f, 2400f, 400f, 400f)
        assertApprox(1080f, sqW)
        assertApprox(1080f, sqH)

        val (tallW, tallH) = ImageZoomMath.computeFitSize(1080f, 2400f, 500f, 2000f)
        assertApprox(600f, tallW)
        assertApprox(2400f, tallH)

        val (wideW, wideH) = ImageZoomMath.computeFitSize(1080f, 2400f, 2000f, 1000f)
        assertApprox(1080f, wideW)
        assertApprox(540f, wideH)
    }

    @Test
    fun clampOffset_boundsCorrectlyByScaleAndAspect() {
        val (x1, y1) = ImageZoomMath.clampOffset(200f, -200f, 1f, 1080f, 2400f, 400f, 400f)
        assertApprox(0f, x1)
        assertApprox(0f, y1)

        // At 2f: fit 1080x1080 -> 2160x2160; maxX = (2160-1080)/2 = 540, maxY = 0 (< 2400)
        val (x2, y2) = ImageZoomMath.clampOffset(999f, -999f, 2f, 1080f, 2400f, 400f, 400f)
        assertApprox(540f, x2)
        assertApprox(0f, y2)

        val (x2Neg, _) = ImageZoomMath.clampOffset(-999f, 0f, 2f, 1080f, 2400f, 400f, 400f)
        assertApprox(-540f, x2Neg)

        // At 3f: 3240x3240; maxX = 1080, maxY = (3240-2400)/2 = 420
        val (x3, y3) = ImageZoomMath.clampOffset(2000f, -2000f, 3f, 1080f, 2400f, 400f, 400f)
        assertApprox(1080f, x3)
        assertApprox(-420f, y3)
    }

    @Test
    fun applyTransform_clampsScaleAndPreservesFocalPoint() {
        val overZoom = ImageZoomMath.applyTransform(
            current = ZoomTransform(),
            zoomChange = 10f,
            panX = 0f,
            panY = 0f,
            centroidX = 540f,
            centroidY = 1200f,
            containerWidth = 1080f,
            containerHeight = 2400f,
            imageWidth = 400f,
            imageHeight = 400f
        )
        assertApprox(MAX_SCALE, overZoom.scale)

        val underZoom = ImageZoomMath.applyTransform(
            current = ZoomTransform(),
            zoomChange = 0.2f,
            panX = 50f,
            panY = 50f,
            centroidX = 540f,
            centroidY = 1200f,
            containerWidth = 1080f,
            containerHeight = 2400f,
            imageWidth = 400f,
            imageHeight = 400f
        )
        assertApprox(MIN_SCALE, underZoom.scale)
        assertApprox(0f, underZoom.offsetX)
        assertApprox(0f, underZoom.offsetY)

        // Off-center zoom shifts offset opposite to centroid offset from center
        val leftZoom = ImageZoomMath.applyTransform(
            current = ZoomTransform(),
            zoomChange = 2f,
            panX = 0f,
            panY = 0f,
            centroidX = 240f,
            centroidY = 1200f,
            containerWidth = 1080f,
            containerHeight = 2400f,
            imageWidth = 400f,
            imageHeight = 400f
        )
        assertApprox(2f, leftZoom.scale)
        assertApprox(300f, leftZoom.offsetX)
        assertApprox(0f, leftZoom.offsetY)
    }

    @Test
    fun doubleTapTarget_togglesBetweenFitAndZoomed() {
        val zoomed = ImageZoomMath.doubleTapTarget(
            current = ZoomTransform(),
            tapX = 340f,
            tapY = 1200f,
            containerWidth = 1080f,
            containerHeight = 2400f,
            imageWidth = 400f,
            imageHeight = 400f
        )
        assertApprox(DOUBLE_TAP_SCALE, zoomed.scale)
        assertTrue(zoomed.offsetX > 0f)

        val reset = ImageZoomMath.doubleTapTarget(
            current = zoomed,
            tapX = 340f,
            tapY = 1200f,
            containerWidth = 1080f,
            containerHeight = 2400f,
            imageWidth = 400f,
            imageHeight = 400f
        )
        assertEquals(ZoomTransform(), reset)
    }

    @Test
    fun computeVisualBounds_matchesCenteredAndTransformedRects() {
        val fit = ImageZoomMath.computeVisualBounds(
            containerWidth = 1080f,
            containerHeight = 2400f,
            imageWidth = 400f,
            imageHeight = 400f
        )
        assertApprox(0f, fit.left)
        assertApprox(660f, fit.top)
        assertApprox(1080f, fit.width)
        assertApprox(1080f, fit.height)

        val zoomed = ImageZoomMath.computeVisualBounds(
            containerWidth = 1080f,
            containerHeight = 2400f,
            imageWidth = 400f,
            imageHeight = 400f,
            transform = ZoomTransform(scale = 2f, offsetX = 120f, offsetY = -80f)
        )
        assertApprox(-420f, zoomed.left)
        assertApprox(40f, zoomed.top)
        assertApprox(2160f, zoomed.width)
        assertApprox(2160f, zoomed.height)
    }
}

package com.gunpla.mate.utils

import kotlin.math.max
import kotlin.math.min

/**
 * Declarative zoom, pan, and overlay scaling parameters for interactive Gunpla canvases.
 */
data class ZoomSpec(
    val minScale: Float,
    val maxScale: Float,
    val focusScale: Float,
    val doubleTapResetThreshold: Float,
    val headerResetThreshold: Float,
    val activePanScaleThreshold: Float,
    val panOverscrollPx: Float,
    val minBoxSizePx: Float,
    val strokeScaleDamping: Float = 0.6f,
    val badgeScaleDamping: Float = 0.65f
) {
    companion object {
        val RUNNER = ZoomSpec(
            minScale = 1.0f,
            maxScale = 4.5f,
            focusScale = 2.25f,
            doubleTapResetThreshold = 1.2f,
            headerResetThreshold = 1.15f,
            activePanScaleThreshold = 1.02f,
            panOverscrollPx = 120f,
            minBoxSizePx = 28f,
            strokeScaleDamping = 0.6f,
            badgeScaleDamping = 0.65f
        )

        val MANUAL = ZoomSpec(
            minScale = 1.0f,
            maxScale = 4.0f,
            focusScale = 2.2f,
            doubleTapResetThreshold = 1.2f,
            headerResetThreshold = 1.06f,
            activePanScaleThreshold = 1.02f,
            panOverscrollPx = 80f,
            minBoxSizePx = 16f
        )
    }
}

data class FitRectPx(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float
)

data class ViewportPoint(
    val x: Float,
    val y: Float
)

data class ZoomTransform(
    val scale: Float,
    val panX: Float,
    val panY: Float
)

data class OverlayBounds(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val isFocused: Boolean = false
)

/**
 * Shared pure coordinate projection, pan-clamping, and inverse-transform hit-testing
 * for runner photos and manual pages.
 */
object ViewportGeometry {

    fun computeFitRect(
        viewportW: Float,
        viewportH: Float,
        naturalW: Float,
        naturalH: Float
    ): FitRectPx {
        if (viewportW <= 0f || viewportH <= 0f || naturalW <= 0f || naturalH <= 0f) {
            return FitRectPx(0f, 0f, max(0f, viewportW), max(0f, viewportH))
        }
        val vpRatio = viewportW / viewportH
        val imgRatio = naturalW / naturalH
        return if (imgRatio > vpRatio) {
            val fitH = viewportW / imgRatio
            FitRectPx(0f, (viewportH - fitH) * 0.5f, viewportW, fitH)
        } else {
            val fitW = viewportH * imgRatio
            FitRectPx((viewportW - fitW) * 0.5f, 0f, fitW, viewportH)
        }
    }

    fun clampScale(rawScale: Float, spec: ZoomSpec): Float {
        return rawScale.coerceIn(spec.minScale, spec.maxScale)
    }

    fun clampPan(
        rawPanX: Float,
        rawPanY: Float,
        scale: Float,
        fitRect: FitRectPx,
        viewportW: Float,
        viewportH: Float,
        spec: ZoomSpec
    ): ViewportPoint {
        if (scale <= spec.activePanScaleThreshold || viewportW <= 0f || viewportH <= 0f) {
            return ViewportPoint(0f, 0f)
        }
        val maxX = max(0f, (fitRect.width * scale - viewportW) * 0.5f + spec.panOverscrollPx)
        val maxY = max(0f, (fitRect.height * scale - viewportH) * 0.5f + spec.panOverscrollPx)
        return ViewportPoint(
            x = rawPanX.coerceIn(-maxX, maxX),
            y = rawPanY.coerceIn(-maxY, maxY)
        )
    }

    fun projectNormalizedRect(
        normX: Float,
        normY: Float,
        normW: Float,
        normH: Float,
        fitRect: FitRectPx,
        minSizePx: Float
    ): FitRectPx {
        return FitRectPx(
            x = fitRect.x + normX * fitRect.width,
            y = fitRect.y + normY * fitRect.height,
            width = max(minSizePx, normW * fitRect.width),
            height = max(minSizePx, normH * fitRect.height)
        )
    }

    fun computeFocusTransform(
        normX: Float,
        normY: Float,
        normW: Float,
        normH: Float,
        viewportW: Float,
        viewportH: Float,
        naturalW: Float,
        naturalH: Float,
        spec: ZoomSpec
    ): ZoomTransform {
        val targetScale = spec.focusScale
        if (viewportW <= 0f || viewportH <= 0f || naturalW <= 0f || naturalH <= 0f) {
            return ZoomTransform(targetScale, 0f, 0f)
        }
        val fit = computeFitRect(viewportW, viewportH, naturalW, naturalH)
        val centerX = fit.x + (normX + normW * 0.5f) * fit.width
        val centerY = fit.y + (normY + normH * 0.5f) * fit.height
        val rawPanX = (viewportW * 0.5f - centerX) * targetScale
        val rawPanY = (viewportH * 0.5f - centerY) * targetScale
        val clamped = clampPan(rawPanX, rawPanY, targetScale, fit, viewportW, viewportH, spec)
        return ZoomTransform(targetScale, clamped.x, clamped.y)
    }

    /**
     * Maps a touch coordinate in viewport space back into unscaled content fit-space,
     * inverting a center-pivoted scale followed by translation `(panX, panY)`.
     */
    fun viewportToContentPoint(
        tapX: Float,
        tapY: Float,
        viewportW: Float,
        viewportH: Float,
        scale: Float,
        panX: Float,
        panY: Float
    ): ViewportPoint {
        val safeScale = if (scale > 0.001f) scale else 1f
        val halfW = viewportW * 0.5f
        val halfH = viewportH * 0.5f
        return ViewportPoint(
            x = halfW + (tapX - halfW - panX) / safeScale,
            y = halfH + (tapY - halfH - panY) / safeScale
        )
    }

    /**
     * Hit-tests projected overlay boxes without creating per-box Compose clickable nodes.
     * Prioritizes smaller nested regions and focused overlays when multiple boxes overlap.
     *
     * @return matching index in [overlays], or -1 if no overlay contains the tap point.
     */
    fun hitTestOverlay(
        tapX: Float,
        tapY: Float,
        viewportW: Float,
        viewportH: Float,
        scale: Float,
        panX: Float,
        panY: Float,
        overlays: List<OverlayBounds>,
        touchSlopViewportPx: Float = 8f
    ): Int {
        if (overlays.isEmpty() || viewportW <= 0f || viewportH <= 0f) return -1
        val safeScale = if (scale > 0.001f) scale else 1f
        val contentPt = viewportToContentPoint(tapX, tapY, viewportW, viewportH, safeScale, panX, panY)
        val slop = max(0f, touchSlopViewportPx) / safeScale

        var bestIndex = -1
        var bestScore = Float.MAX_VALUE
        for (i in overlays.indices.reversed()) {
            val box = overlays[i]
            val left = box.x - slop
            val top = box.y - slop
            val right = box.x + box.width + slop
            val bottom = box.y + box.height + slop
            if (contentPt.x in left..right && contentPt.y in top..bottom) {
                val area = max(1f, box.width * box.height)
                // Slight preference for focused overlay when areas are nearly identical,
                // while allowing smaller nested sibling boxes to remain selectable.
                val effectiveScore = if (box.isFocused) area * 0.85f else area
                if (effectiveScore < bestScore) {
                    bestScore = effectiveScore
                    bestIndex = min(overlays.lastIndex, i)
                }
            }
        }
        return bestIndex
    }
}

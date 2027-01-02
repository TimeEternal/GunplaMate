export interface ZoomSpec {
  minScale: number;
  maxScale: number;
  focusScale: number;
  doubleTapResetThreshold: number;
  headerResetThreshold: number;
  snapBackThreshold: number;
  activePanScaleThreshold: number;
  panOverscrollVp: number;
  minBoxSizeVp: number;
  strokeScaleDamping: number;
  badgeScaleDamping: number;
}

export interface FitRect {
  x: number;
  y: number;
  w: number;
  h: number;
}

export interface PanOffset {
  x: number;
  y: number;
}

export interface ZoomTransform {
  scale: number;
  panX: number;
  panY: number;
}

export const RUNNER_ZOOM_SPEC: ZoomSpec = {
  minScale: 1.0,
  maxScale: 4.5,
  focusScale: 2.25,
  doubleTapResetThreshold: 1.2,
  headerResetThreshold: 1.15,
  snapBackThreshold: 1.02,
  activePanScaleThreshold: 1.02,
  panOverscrollVp: 48,
  minBoxSizeVp: 18,
  strokeScaleDamping: 0.6,
  badgeScaleDamping: 0.65
};

export const MANUAL_ZOOM_SPEC: ZoomSpec = {
  minScale: 1.0,
  maxScale: 4.0,
  focusScale: 2.2,
  doubleTapResetThreshold: 1.2,
  headerResetThreshold: 1.06,
  snapBackThreshold: 1.04,
  activePanScaleThreshold: 1.02,
  panOverscrollVp: 40,
  minBoxSizeVp: 8,
  strokeScaleDamping: 0.6,
  badgeScaleDamping: 0.65
};

export function computeFitRect(
  viewportW: number,
  viewportH: number,
  naturalW: number,
  naturalH: number
): FitRect {
  if (viewportW <= 0 || viewportH <= 0 || naturalW <= 0 || naturalH <= 0) {
    return {
      x: 0,
      y: 0,
      w: Math.max(0, viewportW),
      h: Math.max(0, viewportH)
    };
  }
  const vpRatio: number = viewportW / viewportH;
  const imgRatio: number = naturalW / naturalH;
  if (imgRatio > vpRatio) {
    const fitH: number = viewportW / imgRatio;
    return { x: 0, y: (viewportH - fitH) * 0.5, w: viewportW, h: fitH };
  }
  const fitW: number = viewportH * imgRatio;
  return { x: (viewportW - fitW) * 0.5, y: 0, w: fitW, h: viewportH };
}

export function clampScale(rawScale: number, spec: ZoomSpec): number {
  return Math.max(spec.minScale, Math.min(spec.maxScale, rawScale));
}

export function clampPanOffset(
  rawPanX: number,
  rawPanY: number,
  scale: number,
  fitRect: FitRect,
  viewportW: number,
  viewportH: number,
  spec: ZoomSpec
): PanOffset {
  if (scale <= spec.activePanScaleThreshold || viewportW <= 0 || viewportH <= 0) {
    return { x: 0, y: 0 };
  }
  const maxX: number = Math.max(0, (fitRect.w * scale - viewportW) * 0.5 + spec.panOverscrollVp);
  const maxY: number = Math.max(0, (fitRect.h * scale - viewportH) * 0.5 + spec.panOverscrollVp);
  return {
    x: Math.max(-maxX, Math.min(maxX, rawPanX)),
    y: Math.max(-maxY, Math.min(maxY, rawPanY))
  };
}

export function projectNormalizedRect(
  normX: number,
  normY: number,
  normW: number,
  normH: number,
  fitRect: FitRect,
  minSizeVp: number
): FitRect {
  return {
    x: fitRect.x + normX * fitRect.w,
    y: fitRect.y + normY * fitRect.h,
    w: Math.max(minSizeVp, normW * fitRect.w),
    h: Math.max(minSizeVp, normH * fitRect.h)
  };
}

export function computeFocusTransform(
  normX: number,
  normY: number,
  normW: number,
  normH: number,
  viewportW: number,
  viewportH: number,
  naturalW: number,
  naturalH: number,
  spec: ZoomSpec
): ZoomTransform {
  const targetScale: number = spec.focusScale;
  if (viewportW <= 0 || viewportH <= 0 || naturalW <= 0 || naturalH <= 0) {
    return { scale: targetScale, panX: 0, panY: 0 };
  }
  const fit: FitRect = computeFitRect(viewportW, viewportH, naturalW, naturalH);
  const cx: number = fit.x + (normX + normW * 0.5) * fit.w;
  const cy: number = fit.y + (normY + normH * 0.5) * fit.h;
  const rawPanX: number = (viewportW * 0.5 - cx) * targetScale;
  const rawPanY: number = (viewportH * 0.5 - cy) * targetScale;
  const clamped: PanOffset = clampPanOffset(rawPanX, rawPanY, targetScale, fit, viewportW, viewportH, spec);
  return {
    scale: targetScale,
    panX: clamped.x,
    panY: clamped.y
  };
}

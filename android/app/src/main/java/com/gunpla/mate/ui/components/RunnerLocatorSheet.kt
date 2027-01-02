package com.gunpla.mate.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.gunpla.mate.model.KitRunner
import com.gunpla.mate.model.KitSectionPart
import com.gunpla.mate.model.KitStructure
import com.gunpla.mate.services.build.KitStructureResolver
import com.gunpla.mate.services.network.MediaUrlResolver
import com.gunpla.mate.services.storage.ProgressSnapshot
import com.gunpla.mate.theme.GunplaRadius
import com.gunpla.mate.theme.GunplaSpacing
import com.gunpla.mate.theme.LocalGunplaPalette
import com.gunpla.mate.utils.OverlayBounds
import com.gunpla.mate.utils.ViewportGeometry
import com.gunpla.mate.utils.ZoomSpec
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val RESET_ANIM_DURATION_MS = 220
private const val FOCUS_ANIM_DURATION_MS = 280
private const val SHEET_HEIGHT_FRACTION = 0.88f

private val CANVAS_BG_DARK = Color(0xFF05080B)
private val CANVAS_BG_LIGHT = Color(0xFFE9EDF2)
private val LEGEND_SCRIM_BG = Color(0xD9090D12)
private val TOAST_SCRIM_BG = Color(0xE00F172A)
private val SIBLING_BADGE_BG = Color(0xFFB45309)

private val FOCUSED_FILL_COLOR = Color(0x33EF4444)
private val FOCUSED_HALO_DARK = Color(0xE6FFFFFF)
private val FOCUSED_HALO_LIGHT = Color(0xCC0F172A)
private val SIBLING_FILL_COLOR = Color(0x2EF59E0B)
private val CUT_FILL_COLOR = Color(0x2410B981)

private data class RunnerOverlayRect(
    val key: String,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val partId: String,
    val label: String,
    val isFocused: Boolean,
    val isCut: Boolean
)

@Composable
fun RunnerLocatorSheet(
    kitId: String,
    runner: KitRunner,
    allPartsOnRunner: List<KitSectionPart>,
    contextPartIds: List<String>,
    initialFocusPartId: String,
    structure: KitStructure?,
    snapshot: ProgressSnapshot,
    hapticsEnabled: Boolean,
    onTogglePartCut: (String) -> Boolean,
    onClose: () -> Unit
) {
    val p = LocalGunplaPalette.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val mediaResolver = MediaUrlResolver.default
    val zoomSpec = ZoomSpec.RUNNER

    var focusedPartId by remember(runner.id, initialFocusPartId) {
        mutableStateOf(
            when {
                initialFocusPartId.isNotEmpty() -> initialFocusPartId
                contextPartIds.isNotEmpty() -> contextPartIds.first()
                allPartsOnRunner.isNotEmpty() -> allPartsOnRunner.first().id
                else -> ""
            }
        )
    }
    var showAllOnRunner by remember(runner.id) { mutableStateOf(contextPartIds.isEmpty()) }
    var statusHint by remember { mutableStateOf("") }

    var vpW by remember { mutableFloatStateOf(0f) }
    var vpH by remember { mutableFloatStateOf(0f) }
    var natW by remember(runner.id) {
        mutableFloatStateOf((runner.imageWidth?.takeIf { it > 0 } ?: 1).toFloat())
    }
    var natH by remember(runner.id) {
        mutableFloatStateOf((runner.imageHeight?.takeIf { it > 0 } ?: 1).toFloat())
    }
    var imgLoading by remember(runner.id) { mutableStateOf(true) }
    var imgError by remember(runner.id) { mutableStateOf(false) }
    var autoFocused by remember(runner.id) { mutableStateOf(false) }

    val scaleAnim = remember { Animatable(zoomSpec.minScale) }
    val panXAnim = remember { Animatable(0f) }
    val panYAnim = remember { Animatable(0f) }

    // Threshold boolean prevents recomposing RunnerLocatorSheet on every intermediate pinch-zoom frame
    val isZoomedIn by remember {
        derivedStateOf { scaleAnim.value > zoomSpec.headerResetThreshold }
    }

    val cutSet = snapshot.getCutSet(kitId)
    val runnerStats = remember(structure, runner.id, cutSet) {
        KitStructureResolver.computeRunnerStats(structure, runner.id, cutSet)
    }
    val displayParts = remember(showAllOnRunner, contextPartIds, allPartsOnRunner) {
        if (showAllOnRunner || contextPartIds.isEmpty()) {
            allPartsOnRunner
        } else {
            val idSet = contextPartIds.toHashSet()
            allPartsOnRunner.filter { it.id in idSet }.ifEmpty { allPartsOnRunner }
        }
    }
    val focusedPart = remember(allPartsOnRunner, displayParts, focusedPartId) {
        allPartsOnRunner.firstOrNull { it.id == focusedPartId } ?: displayParts.firstOrNull()
    }
    val runnerImageUrl = remember(runner.imagePath, runner.fullImagePath) {
        mediaResolver.resolveRunnerImageUrl(runner.imagePath, runner.fullImagePath)
    }

    fun partCode(part: KitSectionPart): String {
        return KitStructureResolver.formatPartCode(runner.label, part.label)
    }

    fun resetZoom(animated: Boolean = true) {
        scope.launch {
            if (animated) {
                launch { scaleAnim.animateTo(zoomSpec.minScale, tween(RESET_ANIM_DURATION_MS)) }
                launch { panXAnim.animateTo(0f, tween(RESET_ANIM_DURATION_MS)) }
                launch { panYAnim.animateTo(0f, tween(RESET_ANIM_DURATION_MS)) }
            } else {
                scaleAnim.snapTo(zoomSpec.minScale)
                panXAnim.snapTo(0f)
                panYAnim.snapTo(0f)
            }
        }
    }

    fun focusOnPart(partId: String, animated: Boolean = true) {
        focusedPartId = partId
        val target = allPartsOnRunner.firstOrNull { it.id == partId } ?: return
        val rg = target.runnerRegions.firstOrNull() ?: return
        if (vpW <= 0f || vpH <= 0f || natW <= 1f) return
        val transform = ViewportGeometry.computeFocusTransform(
            normX = rg.x,
            normY = rg.y,
            normW = rg.w,
            normH = rg.h,
            viewportW = vpW,
            viewportH = vpH,
            naturalW = natW,
            naturalH = natH,
            spec = zoomSpec
        )
        scope.launch {
            if (animated) {
                launch { scaleAnim.animateTo(transform.scale, tween(FOCUS_ANIM_DURATION_MS)) }
                launch { panXAnim.animateTo(transform.panX, tween(FOCUS_ANIM_DURATION_MS)) }
                launch { panYAnim.animateTo(transform.panY, tween(FOCUS_ANIM_DURATION_MS)) }
            } else {
                scaleAnim.snapTo(transform.scale)
                panXAnim.snapTo(transform.panX)
                panYAnim.snapTo(transform.panY)
            }
        }
    }

    LaunchedEffect(vpW, vpH, natW, natH, imgLoading) {
        if (!autoFocused && !imgLoading && vpW > 0f && vpH > 0f && natW > 1f && focusedPartId.isNotEmpty()) {
            autoFocused = true
            focusOnPart(focusedPartId, animated = true)
        }
    }

    val overlays = remember(displayParts, focusedPartId, cutSet, vpW, vpH, natW, natH, runner.label) {
        if (vpW <= 0f || vpH <= 0f || natW <= 1f) {
            emptyList()
        } else {
            val fit = ViewportGeometry.computeFitRect(vpW, vpH, natW, natH)
            val list = ArrayList<RunnerOverlayRect>(displayParts.size + 4)
            // Pass 0 draws non-focused parts; Pass 1 draws focused part on top
            for (pass in 0..1) {
                for (part in displayParts) {
                    val isFocused = part.id == focusedPartId
                    if ((pass == 0 && isFocused) || (pass == 1 && !isFocused)) continue
                    val cut = part.id in cutSet
                    val code = partCode(part)
                    for (rIdx in part.runnerRegions.indices) {
                        val rg = part.runnerRegions[rIdx]
                        val projected = ViewportGeometry.projectNormalizedRect(
                            normX = rg.x,
                            normY = rg.y,
                            normW = rg.w,
                            normH = rg.h,
                            fitRect = fit,
                            minSizePx = zoomSpec.minBoxSizePx
                        )
                        list.add(
                            RunnerOverlayRect(
                                key = "${part.id}_$rIdx",
                                x = projected.x,
                                y = projected.y,
                                w = projected.width,
                                h = projected.height,
                                partId = part.id,
                                label = code,
                                isFocused = isFocused,
                                isCut = cut
                            )
                        )
                    }
                }
            }
            list
        }
    }

    val overlayBounds = remember(overlays) {
        overlays.map { OverlayBounds(it.x, it.y, it.w, it.h, it.isFocused) }
    }

    val siblingDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f) }
    val touchSlopPx = with(density) { 8.dp.toPx() }
    val badgeLiftPx = with(density) { 19.dp.toPx() }
    val boxCornerPx = with(density) { 3.dp.toPx() }
    val checkPillSizePx = with(density) { 13.dp.toPx() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(SHEET_HEIGHT_FRACTION)
            .background(p.card)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = GunplaSpacing.lg, vertical = GunplaSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "板件 ${runner.label}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(GunplaRadius.sm))
                        .background(p.navy)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
                Column {
                    val allDone = runnerStats.remaining == 0 && runnerStats.total > 0
                    Text(
                        text = if (allDone) "本盒已清空"
                        else "本盒剩 ${runnerStats.remaining} / ${runnerStats.total} 件",
                        style = TextStyle(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (allDone) p.emeraldText else p.textPrimary,
                            fontFeatureSettings = "tnum"
                        )
                    )
                    if (!runner.color.isNullOrBlank()) {
                        Text(runner.color, fontSize = 11.sp, color = p.textSecondary)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .height(GunplaSpacing.touchMin)
                    .clip(CircleShape)
                    .background(p.surfaceSubtle)
                    .border(1.dp, p.border, CircleShape)
                    .clickable {
                        if (scaleAnim.value > zoomSpec.headerResetThreshold) resetZoom()
                        else if (focusedPartId.isNotEmpty()) focusOnPart(focusedPartId)
                    }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.FitScreen, contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(16.dp))
                Text(
                    text = if (isZoomedIn) "全图" else "聚焦",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = p.textPrimary
                )
            }

            Box(
                modifier = Modifier
                    .size(GunplaSpacing.touchMin)
                    .clip(CircleShape)
                    .background(p.surfaceSubtle)
                    .semantics { contentDescription = "关闭板件定位弹窗" }
                    .clickable { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(18.dp))
            }
        }

        // Mode toggles
        if (contextPartIds.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = GunplaSpacing.lg)
                    .padding(bottom = GunplaSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
            ) {
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(if (!showAllOnRunner) p.navy else p.surfaceSubtle)
                        .clickable {
                            showAllOnRunner = false
                            focusOnPart(contextPartIds.first(), animated = true)
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "当前步骤/部位 (${contextPartIds.size})",
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (!showAllOnRunner) Color.White else p.textSecondary,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(if (showAllOnRunner) p.navy else p.surfaceSubtle)
                        .clickable {
                            showAllOnRunner = true
                            resetZoom()
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "显示全板件 (${allPartsOnRunner.size})",
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (showAllOnRunner) Color.White else p.textSecondary,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }
        }

        // Completion banner
        if (runnerStats.total > 0 && runnerStats.remaining == 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = GunplaSpacing.lg)
                    .padding(bottom = GunplaSpacing.sm)
                    .clip(RoundedCornerShape(GunplaRadius.md))
                    .background(p.emeraldSoft)
                    .padding(horizontal = GunplaSpacing.md, vertical = GunplaSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = p.emeraldText, modifier = Modifier.size(18.dp))
                Text(
                    text = "板件 ${runner.label} 零件已全部剪完，可以收起来啦",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = p.emeraldText
                )
            }
        }

        // Interactive Runner Photo Canvas (zero recompositions during pinch-zoom/pan)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .background(if (p.isDark) CANVAS_BG_DARK else CANVAS_BG_LIGHT)
                .onSizeChanged { size ->
                    vpW = size.width.toFloat()
                    vpH = size.height.toFloat()
                }
                .pointerInput(vpW, vpH, natW, natH, overlays, focusedPartId, hapticsEnabled) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scaleAnim.value > zoomSpec.doubleTapResetThreshold) resetZoom()
                            else if (focusedPartId.isNotEmpty()) focusOnPart(focusedPartId)
                        },
                        onTap = { tapOffset ->
                            val hitIdx = ViewportGeometry.hitTestOverlay(
                                tapX = tapOffset.x,
                                tapY = tapOffset.y,
                                viewportW = vpW,
                                viewportH = vpH,
                                scale = scaleAnim.value,
                                panX = panXAnim.value,
                                panY = panYAnim.value,
                                overlays = overlayBounds,
                                touchSlopViewportPx = touchSlopPx
                            )
                            if (hitIdx in overlays.indices) {
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                statusHint = ""
                                focusOnPart(overlays[hitIdx].partId, animated = true)
                            }
                        }
                    )
                }
                .pointerInput(vpW, vpH, natW, natH) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = ViewportGeometry.clampScale(scaleAnim.value * zoom, zoomSpec)
                        val fit = ViewportGeometry.computeFitRect(vpW, vpH, natW, natH)
                        val clamped = ViewportGeometry.clampPan(
                            rawPanX = panXAnim.value + pan.x,
                            rawPanY = panYAnim.value + pan.y,
                            scale = nextScale,
                            fitRect = fit,
                            viewportW = vpW,
                            viewportH = vpH,
                            spec = zoomSpec
                        )
                        scope.launch {
                            scaleAnim.snapTo(nextScale)
                            panXAnim.snapTo(clamped.x)
                            panYAnim.snapTo(clamped.y)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scaleAnim.value
                        scaleY = scaleAnim.value
                        translationX = panXAnim.value
                        translationY = panYAnim.value
                    }
            ) {
                if (runnerImageUrl.isNotEmpty() && !imgError) {
                    AsyncImage(
                        model = runnerImageUrl,
                        contentDescription = "板件 ${runner.label}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                        onSuccess = { state ->
                            imgLoading = false
                            val sz = state.painter.intrinsicSize
                            if (sz.width > 0f && sz.height > 0f) {
                                natW = sz.width
                                natH = sz.height
                            }
                        },
                        onError = {
                            imgLoading = false
                            imgError = true
                        }
                    )
                }

                // Hardware-accelerated single-layer overlay drawing (Deuteranopia-safe geometry)
                val focusedColor = p.accentHighlight
                val cutColor = p.emerald
                val siblingColor = p.amberStroke
                val haloColor = if (p.isDark) FOCUSED_HALO_DARK else FOCUSED_HALO_LIGHT

                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (overlays.isEmpty()) return@Canvas
                    val currentScale = scaleAnim.value
                    val strokeFactor = max(1f, currentScale * zoomSpec.strokeScaleDamping)
                    val densityPx = this.density

                    val focusedStrokePx = (2.6f * densityPx) / strokeFactor
                    val haloStrokePx = (4.6f * densityPx) / strokeFactor
                    val siblingStrokePx = (2.0f * densityPx) / strokeFactor
                    val cutStrokePx = (1.8f * densityPx) / strokeFactor

                    val focusedStroke = Stroke(width = focusedStrokePx)
                    val haloStroke = Stroke(width = haloStrokePx)
                    val siblingDashStroke = Stroke(width = siblingStrokePx, pathEffect = siblingDashEffect)
                    val cutStroke = Stroke(width = cutStrokePx)
                    val cornerRadius = CornerRadius(boxCornerPx / strokeFactor, boxCornerPx / strokeFactor)
                    val checkPillSize = checkPillSizePx / strokeFactor
                    val checkLineStrokePx = (1.6f * densityPx) / strokeFactor

                    for (i in overlays.indices) {
                        val ov = overlays[i]
                        val topLeft = Offset(ov.x, ov.y)
                        val rectSize = Size(ov.w, ov.h)
                        when {
                            ov.isFocused -> {
                                drawRoundRect(
                                    color = FOCUSED_FILL_COLOR,
                                    topLeft = topLeft,
                                    size = rectSize,
                                    cornerRadius = cornerRadius
                                )
                                drawRoundRect(
                                    color = haloColor,
                                    topLeft = topLeft,
                                    size = rectSize,
                                    cornerRadius = cornerRadius,
                                    style = haloStroke
                                )
                                drawRoundRect(
                                    color = focusedColor,
                                    topLeft = topLeft,
                                    size = rectSize,
                                    cornerRadius = cornerRadius,
                                    style = focusedStroke
                                )
                                // L-shaped corner reticle ticks for Deuteranopia shape distinction
                                val tickLen = min(min(ov.w, ov.h) * 0.28f, (10f * densityPx) / strokeFactor)
                                val tickStroke = focusedStrokePx * 1.35f
                                val x0 = ov.x
                                val y0 = ov.y
                                val x1 = ov.x + ov.w
                                val y1 = ov.y + ov.h
                                drawLine(focusedColor, Offset(x0, y0), Offset(x0 + tickLen, y0), tickStroke, StrokeCap.Round)
                                drawLine(focusedColor, Offset(x0, y0), Offset(x0, y0 + tickLen), tickStroke, StrokeCap.Round)
                                drawLine(focusedColor, Offset(x1, y0), Offset(x1 - tickLen, y0), tickStroke, StrokeCap.Round)
                                drawLine(focusedColor, Offset(x1, y0), Offset(x1, y0 + tickLen), tickStroke, StrokeCap.Round)
                                drawLine(focusedColor, Offset(x0, y1), Offset(x0 + tickLen, y1), tickStroke, StrokeCap.Round)
                                drawLine(focusedColor, Offset(x0, y1), Offset(x0, y1 - tickLen), tickStroke, StrokeCap.Round)
                                drawLine(focusedColor, Offset(x1, y1), Offset(x1 - tickLen, y1), tickStroke, StrokeCap.Round)
                                drawLine(focusedColor, Offset(x1, y1), Offset(x1, y1 - tickLen), tickStroke, StrokeCap.Round)
                            }

                            ov.isCut -> {
                                drawRoundRect(
                                    color = CUT_FILL_COLOR,
                                    topLeft = topLeft,
                                    size = rectSize,
                                    cornerRadius = cornerRadius
                                )
                                drawRoundRect(
                                    color = cutColor,
                                    topLeft = topLeft,
                                    size = rectSize,
                                    cornerRadius = cornerRadius,
                                    style = cutStroke
                                )
                                // In full-runner overview where sibling text labels are collapsed,
                                // draw a crisp corner check badge so cut parts never rely on green color alone
                                if (showAllOnRunner) {
                                    val pillX = (ov.x + ov.w - checkPillSize).coerceAtLeast(ov.x)
                                    val pillY = ov.y
                                    drawRoundRect(
                                        color = cutColor,
                                        topLeft = Offset(pillX, pillY),
                                        size = Size(checkPillSize, checkPillSize),
                                        cornerRadius = CornerRadius(checkPillSize * 0.3f, checkPillSize * 0.3f)
                                    )
                                    val cx1 = pillX + checkPillSize * 0.24f
                                    val cy1 = pillY + checkPillSize * 0.52f
                                    val cx2 = pillX + checkPillSize * 0.44f
                                    val cy2 = pillY + checkPillSize * 0.72f
                                    val cx3 = pillX + checkPillSize * 0.78f
                                    val cy3 = pillY + checkPillSize * 0.30f
                                    drawLine(Color.White, Offset(cx1, cy1), Offset(cx2, cy2), checkLineStrokePx, StrokeCap.Round)
                                    drawLine(Color.White, Offset(cx2, cy2), Offset(cx3, cy3), checkLineStrokePx, StrokeCap.Round)
                                }
                            }

                            else -> {
                                drawRoundRect(
                                    color = SIBLING_FILL_COLOR,
                                    topLeft = topLeft,
                                    size = rectSize,
                                    cornerRadius = cornerRadius
                                )
                                drawRoundRect(
                                    color = siblingColor,
                                    topLeft = topLeft,
                                    size = rectSize,
                                    cornerRadius = cornerRadius,
                                    style = siblingDashStroke
                                )
                            }
                        }
                    }
                }

                // Single-line floating badges scaled exclusively in GPU draw phase
                overlays.forEach { ov ->
                    if (ov.isFocused || !showAllOnRunner) {
                        val badgeBg = when {
                            ov.isFocused -> p.accentHighlight
                            ov.isCut -> p.emerald
                            else -> SIBLING_BADGE_BG
                        }
                        val labelOffsetY = (ov.y - badgeLiftPx).coerceAtLeast(4f)
                        Row(
                            modifier = Modifier
                                .offset { IntOffset(ov.x.roundToInt(), labelOffsetY.roundToInt()) }
                                .graphicsLayer {
                                    val inv = 1f / max(1f, scaleAnim.value * zoomSpec.badgeScaleDamping)
                                    scaleX = inv
                                    scaleY = inv
                                    transformOrigin = TransformOrigin(0f, 1f)
                                }
                                .clip(RoundedCornerShape(3.dp))
                                .background(badgeBg)
                                .border(0.75.dp, Color(0x66FFFFFF), RoundedCornerShape(3.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            when {
                                ov.isCut -> {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(9.dp))
                                }
                                ov.isFocused -> {
                                    Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = Color.White, modifier = Modifier.size(9.dp))
                                }
                            }
                            Text(
                                text = ov.label,
                                style = TextStyle(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    fontFeatureSettings = "tnum"
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            if (imgLoading && !imgError) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(color = p.accentHighlight, modifier = Modifier.size(32.dp), strokeWidth = 3.dp)
                    Text("正在加载板件高清图...", fontSize = 12.sp, color = p.textSecondary)
                }
            }
            if (imgError || runnerImageUrl.isEmpty()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Layers, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(32.dp))
                    Text("该板件暂无实拍定位图", fontSize = 13.sp, color = p.textSecondary)
                }
            }

            // Deuteranopia-safe Legend (pairs color with distinct geometry / icon)
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(GunplaSpacing.md)
                    .clip(CircleShape)
                    .background(LEGEND_SCRIM_BG)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendCue(
                    color = p.accentHighlight,
                    label = "当前零件",
                    kind = LegendCueKind.FOCUSED_RETICLE
                )
                LegendCue(
                    color = p.amberStroke,
                    label = "同板件待剪",
                    kind = LegendCueKind.DASHED_OUTLINE
                )
                LegendCue(
                    color = p.emerald,
                    label = "已剪",
                    kind = LegendCueKind.CUT_CHECK
                )
            }

            if (statusHint.isNotEmpty()) {
                Text(
                    text = statusHint,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(GunplaSpacing.md)
                        .clip(CircleShape)
                        .background(TOAST_SCRIM_BG)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // Bottom Thumb-Zone Dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.dockBg)
                .border(width = 1.dp, color = p.border, shape = RoundedCornerShape(0.dp))
                .navigationBarsPadding()
                .padding(top = GunplaSpacing.sm, bottom = GunplaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = GunplaSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
            ) {
                displayParts.forEach { part ->
                    val isFocused = part.id == focusedPartId
                    val isCut = part.id in cutSet
                    Row(
                        modifier = Modifier
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isFocused -> p.accent
                                    isCut -> p.emeraldSoft
                                    else -> p.surfaceSubtle
                                }
                            )
                            .border(1.dp, if (isFocused) p.accent else p.border, CircleShape)
                            .clickable {
                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                statusHint = ""
                                focusOnPart(part.id, animated = true)
                            }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isCut) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (isFocused) Color.White else p.emeraldText,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = partCode(part),
                            style = TextStyle(
                                fontSize = 13.sp,
                                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    isFocused -> Color.White
                                    isCut -> p.emeraldText
                                    else -> p.textPrimary
                                },
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                }
            }

            if (focusedPart != null) {
                val isFocusedCut = focusedPart.id in cutSet
                val thumbUrl = remember(focusedPart.previewImagePath) {
                    mediaResolver.resolvePartPreviewUrl(focusedPart.previewImagePath)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = GunplaSpacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.md)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(GunplaRadius.md))
                            .background(p.surfaceSubtle)
                            .border(1.dp, p.border, RoundedCornerShape(GunplaRadius.md)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (thumbUrl.isNotEmpty()) {
                            AsyncImage(
                                model = thumbUrl,
                                contentDescription = partCode(focusedPart),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(56.dp)
                            )
                        } else {
                            Icon(Icons.Rounded.Layers, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(22.dp))
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = partCode(focusedPart),
                                style = TextStyle(
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = p.textPrimary,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                            if (focusedPart.quantity > 1) {
                                Text(
                                    text = "×${focusedPart.quantity}",
                                    style = TextStyle(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = p.amber,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(p.amberSoft)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = if (isFocusedCut) "已标记剪下" else "点选图中虚线框可切换同板件零件",
                            fontSize = 12.sp,
                            color = p.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier
                            .height(GunplaSpacing.dockButtonH)
                            .clip(CircleShape)
                            .background(if (isFocusedCut) p.emeraldSoft else p.accent)
                            .clickable {
                                val nowCut = onTogglePartCut(focusedPart.id)
                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (!nowCut) {
                                    statusHint = "已撤销 ${partCode(focusedPart)}"
                                } else {
                                    val nextUncut = displayParts.firstOrNull { candidate ->
                                        candidate.id != focusedPart.id && candidate.id !in cutSet
                                    }
                                    if (runnerStats.remaining <= 1 && runnerStats.total > 0) {
                                        statusHint = "板件 ${runner.label} 已全部剪完，可以收走"
                                        resetZoom()
                                    } else if (nextUncut != null) {
                                        statusHint = "已自动定位下一件：${partCode(nextUncut)}"
                                        focusOnPart(nextUncut.id, animated = true)
                                    } else {
                                        statusHint = "当前筛选的板件 ${runner.label} 零件已全部剪完"
                                    }
                                }
                            }
                            .padding(horizontal = GunplaSpacing.lg),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = if (isFocusedCut) p.emeraldText else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isFocusedCut) "已剪下 · 撤销" else "标记已剪",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isFocusedCut) p.emeraldText else Color.White
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

private enum class LegendCueKind {
    FOCUSED_RETICLE,
    DASHED_OUTLINE,
    CUT_CHECK
}

@Composable
private fun LegendCue(color: Color, label: String, kind: LegendCueKind) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        when (kind) {
            LegendCueKind.FOCUSED_RETICLE -> {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(color)
                        .border(1.dp, Color.White, RoundedCornerShape(3.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = Color.White, modifier = Modifier.size(8.dp))
                }
            }

            LegendCueKind.DASHED_OUTLINE -> {
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .border(1.5.dp, color, RoundedCornerShape(2.dp))
                )
            }

            LegendCueKind.CUT_CHECK -> {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(color),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(9.dp))
                }
            }
        }
        Text(label, fontSize = 11.sp, color = Color.White)
    }
}

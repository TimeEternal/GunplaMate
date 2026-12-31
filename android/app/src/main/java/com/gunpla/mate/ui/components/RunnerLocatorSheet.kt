package com.gunpla.mate.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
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
import com.gunpla.mate.services.network.VedaApiService
import com.gunpla.mate.services.storage.ProgressSnapshot
import com.gunpla.mate.theme.GunplaRadius
import com.gunpla.mate.theme.GunplaSpacing
import com.gunpla.mate.theme.LocalGunplaPalette
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class RunnerOverlayRect(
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

    val scaleAnim = remember { Animatable(1f) }
    val panXAnim = remember { Animatable(0f) }
    val panYAnim = remember { Animatable(0f) }

    val runnerStats = snapshot.getRunnerStats(kitId, structure, runner.id)
    val displayParts = remember(showAllOnRunner, contextPartIds, allPartsOnRunner) {
        if (showAllOnRunner || contextPartIds.isEmpty()) {
            allPartsOnRunner
        } else {
            val idSet = contextPartIds.toSet()
            allPartsOnRunner.filter { it.id in idSet }.ifEmpty { allPartsOnRunner }
        }
    }
    val focusedPart = allPartsOnRunner.firstOrNull { it.id == focusedPartId } ?: displayParts.firstOrNull()
    val runnerImageUrl = VedaApiService.instance.getMediaUrl(runner.imagePath ?: runner.fullImagePath, "kit-images", 0)

    fun partCode(part: KitSectionPart): String {
        return if (runner.label.isNotEmpty()) "${runner.label}-${part.label}" else part.label
    }

    fun fitRect(): Triple<Float, Float, Pair<Float, Float>> {
        if (vpW <= 0f || vpH <= 0f || natW <= 0f || natH <= 0f) {
            return Triple(0f, 0f, vpW to vpH)
        }
        val vpRatio = vpW / vpH
        val imgRatio = natW / natH
        return if (imgRatio > vpRatio) {
            val fitH = vpW / imgRatio
            Triple(0f, (vpH - fitH) / 2f, vpW to fitH)
        } else {
            val fitW = vpH * imgRatio
            Triple((vpW - fitW) / 2f, 0f, fitW to vpH)
        }
    }

    fun clampOffset(tx: Float, ty: Float, scale: Float): Pair<Float, Float> {
        val (_, _, wh) = fitRect()
        val maxX = maxOf(0f, (wh.first * scale - vpW) / 2f + 120f)
        val maxY = maxOf(0f, (wh.second * scale - vpH) / 2f + 120f)
        return tx.coerceIn(-maxX, maxX) to ty.coerceIn(-maxY, maxY)
    }

    fun resetZoom(animated: Boolean = true) {
        scope.launch {
            if (animated) {
                launch { scaleAnim.animateTo(1f, tween(220)) }
                launch { panXAnim.animateTo(0f, tween(220)) }
                launch { panYAnim.animateTo(0f, tween(220)) }
            } else {
                scaleAnim.snapTo(1f)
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
        val (fx, fy, wh) = fitRect()
        val cx = fx + (rg.x + rg.w / 2f) * wh.first
        val cy = fy + (rg.y + rg.h / 2f) * wh.second
        val targetScale = 2.25f
        val (tx, ty) = clampOffset((vpW / 2f - cx) * targetScale, (vpH / 2f - cy) * targetScale, targetScale)
        scope.launch {
            if (animated) {
                launch { scaleAnim.animateTo(targetScale, tween(280)) }
                launch { panXAnim.animateTo(tx, tween(280)) }
                launch { panYAnim.animateTo(ty, tween(280)) }
            } else {
                scaleAnim.snapTo(targetScale)
                panXAnim.snapTo(tx)
                panYAnim.snapTo(ty)
            }
        }
    }

    LaunchedEffect(vpW, vpH, natW, natH, imgLoading) {
        if (!autoFocused && !imgLoading && vpW > 0f && vpH > 0f && natW > 1f && focusedPartId.isNotEmpty()) {
            autoFocused = true
            focusOnPart(focusedPartId, animated = true)
        }
    }

    val overlays = remember(displayParts, focusedPartId, snapshot.version, vpW, vpH, natW, natH) {
        if (vpW <= 0f || vpH <= 0f || natW <= 1f) emptyList()
        else {
            val (fx, fy, wh) = fitRect()
            val list = mutableListOf<RunnerOverlayRect>()
            for (pass in 0..1) {
                for (part in displayParts) {
                    val isFocused = part.id == focusedPartId
                    if ((pass == 0 && isFocused) || (pass == 1 && !isFocused)) continue
                    val cut = snapshot.isPartCut(kitId, part.id)
                    for (rg in part.runnerRegions) {
                        list.add(
                            RunnerOverlayRect(
                                x = fx + rg.x * wh.first,
                                y = fy + rg.y * wh.second,
                                w = maxOf(28f, rg.w * wh.first),
                                h = maxOf(28f, rg.h * wh.second),
                                partId = part.id,
                                label = partCode(part),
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.88f)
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
                    Text(
                        text = if (runnerStats.remaining == 0 && runnerStats.total > 0) "本盒已清空"
                        else "本盒剩 ${runnerStats.remaining} / ${runnerStats.total} 件",
                        style = TextStyle(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (runnerStats.remaining == 0 && runnerStats.total > 0) p.emeraldText else p.textPrimary,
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
                        if (scaleAnim.value > 1.15f) resetZoom()
                        else if (focusedPartId.isNotEmpty()) focusOnPart(focusedPartId)
                    }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.FitScreen, contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(16.dp))
                Text(if (scaleAnim.value > 1.15f) "全图" else "聚焦", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = p.textPrimary)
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

        // Interactive Runner Photo Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .background(if (p.isDark) Color(0xFF05080B) else Color(0xFFE9EDF2))
                .onSizeChanged { size ->
                    vpW = size.width.toFloat()
                    vpH = size.height.toFloat()
                }
                .pointerInput(vpW, vpH, natW, natH, focusedPartId) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scaleAnim.value > 1.2f) resetZoom()
                            else if (focusedPartId.isNotEmpty()) focusOnPart(focusedPartId)
                        }
                    )
                }
                .pointerInput(vpW, vpH, natW, natH) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scaleAnim.value * zoom).coerceIn(1f, 4.5f)
                        val (nx, ny) = clampOffset(panXAnim.value + pan.x, panYAnim.value + pan.y, nextScale)
                        scope.launch {
                            scaleAnim.snapTo(nextScale)
                            panXAnim.snapTo(nx)
                            panYAnim.snapTo(ny)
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

                // Boxes
                val strokeFactor = maxOf(1f, scaleAnim.value * 0.6f)
                overlays.forEach { ov ->
                    val borderColor = when {
                        ov.isFocused -> p.accentHighlight
                        ov.isCut -> p.emerald
                        else -> p.amberStroke
                    }
                    val fillColor = when {
                        ov.isFocused -> Color(0x33EF4444)
                        ov.isCut -> Color(0x2410B981)
                        else -> Color(0x2EF59E0B)
                    }
                    val borderWidth = (if (ov.isFocused) 2.5f else if (ov.isCut) 1.5f else 2f) / strokeFactor
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(ov.x.roundToInt(), ov.y.roundToInt()) }
                            .size(
                                width = with(density) { ov.w.toDp() },
                                height = with(density) { ov.h.toDp() }
                            )
                            .background(fillColor, RoundedCornerShape(3.dp))
                            .border(borderWidth.dp, borderColor, RoundedCornerShape(3.dp))
                            .clickable {
                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                statusHint = ""
                                focusOnPart(ov.partId, animated = true)
                            }
                    )
                }

                // Single-line sibling labels (never wrap inside narrow box!)
                val invScale = 1f / maxOf(1f, scaleAnim.value * 0.65f)
                overlays.forEach { ov ->
                    if (ov.isFocused || !showAllOnRunner) {
                        val badgeBg = when {
                            ov.isFocused -> p.accentHighlight
                            ov.isCut -> p.emerald
                            else -> Color(0xFFB45309)
                        }
                        val labelOffsetY = (ov.y - with(density) { 18.dp.toPx() }).coerceAtLeast(4f)
                        Row(
                            modifier = Modifier
                                .offset { IntOffset(ov.x.roundToInt(), labelOffsetY.roundToInt()) }
                                .graphicsLayer {
                                    scaleX = invScale
                                    scaleY = invScale
                                    transformOrigin = TransformOrigin(0f, 1f)
                                }
                                .clip(RoundedCornerShape(3.dp))
                                .background(badgeBg)
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (ov.isCut) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(8.dp))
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

            // Legend
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(GunplaSpacing.md)
                    .clip(CircleShape)
                    .background(Color(0xD9090D12))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(p.accentHighlight, "当前零件")
                LegendDot(p.amberStroke, "同板件待剪")
                LegendDot(p.emerald, "已剪")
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
                        .background(Color(0xE00F172A))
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
                    val isCut = snapshot.isPartCut(kitId, part.id)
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
                val isFocusedCut = snapshot.isPartCut(kitId, focusedPart.id)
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
                        val thumbUrl = VedaApiService.instance.getMediaUrl(focusedPart.previewImagePath, "kit-images", 0)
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
                            text = if (isFocusedCut) "已标记剪下" else "点选图中橙框可切换同板件零件",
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
                                        candidate.id != focusedPart.id && !snapshot.isPartCut(kitId, candidate.id)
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

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Text(label, fontSize = 11.sp, color = Color.White)
    }
}

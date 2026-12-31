package com.gunpla.mate.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.gunpla.mate.model.ManualStepRegion
import com.gunpla.mate.theme.GunplaSpacing
import com.gunpla.mate.theme.LocalGunplaPalette
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class FitRectPx(val x: Float, val y: Float, val w: Float, val h: Float)

private fun computeFitRect(vpW: Float, vpH: Float, natW: Float, natH: Float): FitRectPx {
    if (vpW <= 0f || vpH <= 0f || natW <= 0f || natH <= 0f) {
        return FitRectPx(0f, 0f, vpW, vpH)
    }
    val vpRatio = vpW / vpH
    val imgRatio = natW / natH
    return if (imgRatio > vpRatio) {
        val fitH = vpW / imgRatio
        FitRectPx(0f, (vpH - fitH) / 2f, vpW, fitH)
    } else {
        val fitW = vpH * imgRatio
        FitRectPx((vpW - fitW) / 2f, 0f, fitW, vpH)
    }
}

@Composable
fun ZoomableManualView(
    imageUrl: String,
    highlightRegion: ManualStepRegion? = null,
    hintText: String = "双指缩放 / 双击放大",
    showHint: Boolean = false,
    modifier: Modifier = Modifier
) {
    val p = LocalGunplaPalette.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var vpW by remember { mutableFloatStateOf(0f) }
    var vpH by remember { mutableFloatStateOf(0f) }
    var natW by remember { mutableFloatStateOf(1f) }
    var natH by remember { mutableFloatStateOf(1f) }
    var isLoading by remember(imageUrl) { mutableStateOf(true) }
    var loadFailed by remember(imageUrl) { mutableStateOf(false) }
    var retryKey by remember(imageUrl) { mutableIntStateOf(0) }

    val scaleAnim = remember { Animatable(1f) }
    val panXAnim = remember { Animatable(0f) }
    val panYAnim = remember { Animatable(0f) }

    LaunchedEffect(imageUrl) {
        scaleAnim.snapTo(1f)
        panXAnim.snapTo(0f)
        panYAnim.snapTo(0f)
    }

    fun clampOffset(tx: Float, ty: Float, scale: Float): Pair<Float, Float> {
        val fit = computeFitRect(vpW, vpH, natW, natH)
        val maxX = maxOf(0f, (fit.w * scale - vpW) / 2f + 80f)
        val maxY = maxOf(0f, (fit.h * scale - vpH) / 2f + 80f)
        return tx.coerceIn(-maxX, maxX) to ty.coerceIn(-maxY, maxY)
    }

    fun resetZoom() {
        scope.launch {
            launch { scaleAnim.animateTo(1f, tween(220)) }
            launch { panXAnim.animateTo(0f, tween(220)) }
            launch { panYAnim.animateTo(0f, tween(220)) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(if (p.isDark) Color(0xFF0D1219) else Color.White)
            .onSizeChanged { size ->
                vpW = size.width.toFloat()
                vpH = size.height.toFloat()
            }
            .pointerInput(vpW, vpH, natW, natH, highlightRegion) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scaleAnim.value > 1.2f) {
                            resetZoom()
                        } else {
                            val targetScale = 2.2f
                            val fit = computeFitRect(vpW, vpH, natW, natH)
                            val (tx, ty) = if (highlightRegion != null) {
                                val cx = fit.x + (highlightRegion.x + highlightRegion.w / 2f) * fit.w
                                val cy = fit.y + (highlightRegion.y + highlightRegion.h / 2f) * fit.h
                                clampOffset((vpW / 2f - cx) * targetScale, (vpH / 2f - cy) * targetScale, targetScale)
                            } else {
                                0f to 0f
                            }
                            scope.launch {
                                launch { scaleAnim.animateTo(targetScale, tween(260)) }
                                launch { panXAnim.animateTo(tx, tween(260)) }
                                launch { panYAnim.animateTo(ty, tween(260)) }
                            }
                        }
                    }
                )
            }
            .pointerInput(vpW, vpH, natW, natH) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val nextScale = (scaleAnim.value * zoom).coerceIn(1f, 4f)
                    val (nx, ny) = if (nextScale > 1.02f) {
                        clampOffset(panXAnim.value + pan.x, panYAnim.value + pan.y, nextScale)
                    } else {
                        0f to 0f
                    }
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
            if (imageUrl.isNotEmpty() && !loadFailed) {
                AsyncImage(
                    model = if (retryKey == 0) imageUrl else "$imageUrl?r=$retryKey",
                    contentDescription = "说明书图纸",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                    onLoading = {
                        isLoading = true
                        loadFailed = false
                    },
                    onSuccess = { state ->
                        isLoading = false
                        loadFailed = false
                        val sz = state.painter.intrinsicSize
                        if (sz.width > 0f && sz.height > 0f) {
                            natW = sz.width
                            natH = sz.height
                        }
                    },
                    onError = {
                        isLoading = false
                        loadFailed = true
                    }
                )
            }

            if (highlightRegion != null && !loadFailed && vpW > 0f && vpH > 0f && natW > 1f) {
                val fit = computeFitRect(vpW, vpH, natW, natH)
                val bx = fit.x + highlightRegion.x * fit.w
                val by = fit.y + highlightRegion.y * fit.h
                val bw = maxOf(16f, highlightRegion.w * fit.w)
                val bh = maxOf(16f, highlightRegion.h * fit.h)
                Box(
                    modifier = Modifier
                        .offset { IntOffset(bx.roundToInt(), by.roundToInt()) }
                        .size(
                            width = with(density) { bw.toDp() },
                            height = with(density) { bh.toDp() }
                        )
                        .background(Color(0x29EF4444), RoundedCornerShape(4.dp))
                        .border(2.5.dp, p.accentHighlight, RoundedCornerShape(4.dp))
                )
            }
        }

        if (isLoading && !loadFailed && imageUrl.isNotEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
            ) {
                CircularProgressIndicator(color = p.accentHighlight, modifier = Modifier.size(30.dp), strokeWidth = 3.dp)
                Text("正在加载图纸...", fontSize = 12.sp, color = p.textSecondary)
            }
        }

        if (loadFailed || imageUrl.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = null,
                    tint = p.textMuted,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = if (loadFailed) "图纸加载失败，请检查网络" else "暂无可用图纸",
                    fontSize = 13.sp,
                    color = p.textSecondary
                )
                if (loadFailed) {
                    Row(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(CircleShape)
                            .background(p.accent)
                            .clickable {
                                loadFailed = false
                                isLoading = true
                                retryKey++
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Text("重试", fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        if (scaleAnim.value > 1.06f) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(GunplaSpacing.md)
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(Color(0xC70F172A))
                    .clickable { resetZoom() }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FitScreen,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Text("复位", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Color.White)
            }
        } else if (showHint && !isLoading && !loadFailed) {
            Text(
                text = hintText,
                fontSize = 12.sp,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(GunplaSpacing.md)
                    .clip(CircleShape)
                    .background(Color(0xD90F172A))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }
    }
}

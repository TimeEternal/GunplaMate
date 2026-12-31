package com.gunpla.mate.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.gunpla.mate.model.KitManualPage
import com.gunpla.mate.model.KitManualStep
import com.gunpla.mate.model.ManualStepRegion
import com.gunpla.mate.theme.GunplaRadius
import com.gunpla.mate.theme.GunplaSpacing
import com.gunpla.mate.theme.LocalGunplaPalette

@Composable
fun ManualPageSheet(
    title: String,
    imageUrl: String,
    highlightRegion: ManualStepRegion?,
    onClose: () -> Unit
) {
    val p = LocalGunplaPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.9f)
            .background(p.card)
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = GunplaSpacing.lg, vertical = GunplaSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = p.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(GunplaSpacing.touchMin)
                    .clip(CircleShape)
                    .background(p.surfaceSubtle)
                    .semantics { contentDescription = "关闭原页预览" }
                    .clickable { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(18.dp))
            }
        }
        ZoomableManualView(
            imageUrl = imageUrl,
            highlightRegion = highlightRegion,
            hintText = "红框处为当前步骤位置 · 双指缩放",
            showHint = true,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )
    }
}

@Composable
fun StepPickerSheet(
    isStepMode: Boolean,
    steps: List<KitManualStep>,
    pages: List<KitManualPage>,
    currentStepIndex: Int,
    currentPageIndex: Int,
    onSelectStep: (Int) -> Unit,
    onSelectPage: (Int) -> Unit,
    onClose: () -> Unit
) {
    val p = LocalGunplaPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.75f)
            .background(p.card)
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = GunplaSpacing.lg, vertical = GunplaSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isStepMode) "快速跳转步骤（共 ${steps.size} 步）" else "选择说明书页码（共 ${pages.size} 页）",
                style = TextStyle(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.textPrimary,
                    fontFeatureSettings = "tnum"
                ),
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(GunplaSpacing.touchMin)
                    .clip(CircleShape)
                    .background(p.surfaceSubtle)
                    .semantics { contentDescription = "关闭跳转弹窗" }
                    .clickable { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(18.dp))
            }
        }

        if (isStepMode) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                contentPadding = PaddingValues(horizontal = GunplaSpacing.lg, vertical = GunplaSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(GunplaSpacing.sm),
                modifier = Modifier.weight(1f)
            ) {
                itemsIndexed(steps, key = { idx, st -> "${st.id}_$idx" }) { idx, st ->
                    val active = idx == currentStepIndex
                    Column(
                        modifier = Modifier
                            .height(52.dp)
                            .clip(RoundedCornerShape(GunplaRadius.md))
                            .background(if (active) p.accent else p.surfaceSubtle)
                            .border(1.dp, if (active) p.accent else p.border, RoundedCornerShape(GunplaRadius.md))
                            .clickable { onSelectStep(idx) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "${st.stepNumber ?: (idx + 1)}",
                            style = TextStyle(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.White else p.textPrimary,
                                fontFeatureSettings = "tnum"
                            )
                        )
                        val count = st.manualParts?.size ?: 0
                        Text(
                            text = if (count > 0) "${count}件" else "组装",
                            fontSize = 10.sp,
                            color = if (active) Color.White else p.textSecondary
                        )
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(horizontal = GunplaSpacing.lg, vertical = GunplaSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.md),
                verticalArrangement = Arrangement.spacedBy(GunplaSpacing.md),
                modifier = Modifier.weight(1f)
            ) {
                itemsIndexed(pages, key = { idx, pg -> "${pg.id}_$idx" }) { idx, pg ->
                    val active = idx == currentPageIndex
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.clickable { onSelectPage(idx) }
                    ) {
                        AsyncImage(
                            model = pg.thumbnailUrl,
                            contentDescription = "第 ${pg.pageNumber ?: (idx + 1)} 页",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.72f)
                                .clip(RoundedCornerShape(GunplaRadius.sm))
                                .border(
                                    width = if (active) 2.5.dp else 1.dp,
                                    color = if (active) p.accentHighlight else p.border,
                                    shape = RoundedCornerShape(GunplaRadius.sm)
                                )
                        )
                        Text(
                            text = "第 ${pg.pageNumber ?: (idx + 1)} 页",
                            style = TextStyle(
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) p.accentHighlight else p.textSecondary,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                }
            }
        }
    }
}

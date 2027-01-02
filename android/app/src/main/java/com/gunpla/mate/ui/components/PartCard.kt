package com.gunpla.mate.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.gunpla.mate.model.ResolvedPartItem
import com.gunpla.mate.services.network.MediaUrlResolver
import com.gunpla.mate.theme.GunplaRadius
import com.gunpla.mate.theme.GunplaSpacing
import com.gunpla.mate.theme.LocalGunplaPalette

@Composable
fun PartCard(
    item: ResolvedPartItem,
    isCut: Boolean,
    isLeftHanded: Boolean,
    hapticsEnabled: Boolean,
    runnerRemaining: Int = -1,
    onLocate: (ResolvedPartItem) -> Unit,
    onToggleCut: (ResolvedPartItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalGunplaPalette.current
    val haptic = LocalHapticFeedback.current
    val canLocate = !item.part.runnerId.isNullOrEmpty()
    val previewUrl = remember(item.part.previewImagePath) {
        MediaUrlResolver.default.resolvePartPreviewUrl(item.part.previewImagePath)
    }

    val checkButton: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(if (isCut) p.emerald else p.surfaceSubtle)
                .border(
                    width = if (isCut) 0.dp else 1.5.dp,
                    color = if (isCut) p.emerald else p.border,
                    shape = CircleShape
                )
                .semantics {
                    contentDescription = if (isCut) "取消标记已剪 ${item.displayCode}" else "标记已剪 ${item.displayCode}"
                }
                .clickable {
                    if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleCut(item)
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = if (isCut) Color.White else p.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    val locateButton: @Composable () -> Unit = {
        if (canLocate) {
            Row(
                modifier = Modifier
                    .height(GunplaSpacing.touchMin)
                    .clip(CircleShape)
                    .background(if (isCut) p.surfaceSubtle else p.accentSoft)
                    .border(
                        width = 1.dp,
                        color = if (isCut) p.border else p.accentSoft,
                        shape = CircleShape
                    )
                    .semantics { contentDescription = "在板件图上定位 ${item.displayCode}" }
                    .clickable {
                        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onLocate(item)
                    }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MyLocation,
                    contentDescription = null,
                    tint = if (isCut) p.textSecondary else p.accentHighlight,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "定位",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isCut) p.textSecondary else p.accentHighlight
                )
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (isCut) 0.78f else 1f)
            .clip(RoundedCornerShape(GunplaRadius.lg))
            .background(if (isCut) p.surfaceSubtle else p.card)
            .border(1.dp, p.border, RoundedCornerShape(GunplaRadius.lg))
            .padding(horizontal = GunplaSpacing.md, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
    ) {
        if (isLeftHanded) {
            checkButton()
            locateButton()
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(enabled = canLocate) {
                    if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onLocate(item)
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(GunplaRadius.md))
                    .background(p.surfaceSubtle)
                    .border(1.dp, p.border, RoundedCornerShape(GunplaRadius.md)),
                contentAlignment = Alignment.Center
            ) {
                if (previewUrl.isNotEmpty()) {
                    AsyncImage(
                        model = previewUrl,
                        contentDescription = item.displayCode,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(64.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = p.textMuted,
                        modifier = Modifier.size(24.dp)
                    )
                }
                if (isCut) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(Color(0x3D047857))
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.displayCode,
                        style = TextStyle(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isCut) p.textMuted else p.textPrimary,
                            textDecoration = if (isCut) TextDecoration.LineThrough else TextDecoration.None,
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1
                    )
                    if (item.quantity > 1) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(p.amberSoft)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = p.amber,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "需剪 ${item.quantity} 件",
                                style = TextStyle(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = p.amber,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }
                    }
                    if (isCut) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(p.emeraldSoft)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = p.emeraldText,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "已剪",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = p.emeraldText
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (item.runnerLabel.isNotEmpty()) {
                        Text(
                            text = "板件 ${item.runnerLabel}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = p.steel,
                            modifier = Modifier
                                .clip(RoundedCornerShape(GunplaRadius.sm))
                                .background(p.steelSoft)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (runnerRemaining >= 0) {
                        Text(
                            text = if (runnerRemaining == 0) "该板件已清空" else "剩 $runnerRemaining 件",
                            style = TextStyle(
                                fontSize = 12.sp,
                                color = if (runnerRemaining == 0) p.emeraldText else p.textSecondary,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                }

                val noteText = item.part.note?.trim().orEmpty()
                if (noteText.isNotEmpty()) {
                    Text(
                        text = noteText,
                        fontSize = 12.sp,
                        color = p.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (!isLeftHanded) {
            locateButton()
            checkButton()
        }
    }
}

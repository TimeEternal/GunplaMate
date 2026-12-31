package com.gunpla.mate.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.gunpla.mate.theme.GunplaRadius
import com.gunpla.mate.theme.GunplaSpacing
import com.gunpla.mate.theme.LocalGunplaPalette

@Composable
private fun rememberSkeletonAlpha(): Float {
    val transition = rememberInfiniteTransition(label = "skeletonPulse")
    val alpha by transition.animateFloat(
        initialValue = 0.48f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 680),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeletonAlpha"
    )
    return alpha
}

@Composable
fun KitCardSkeleton(modifier: Modifier = Modifier) {
    val p = LocalGunplaPalette.current
    val alpha = rememberSkeletonAlpha()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(alpha)
            .clip(RoundedCornerShape(GunplaRadius.lg))
            .background(p.card)
            .border(1.dp, p.border, RoundedCornerShape(GunplaRadius.lg))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(p.skeleton)
        )
        Column(
            modifier = Modifier.padding(GunplaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.36f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(GunplaRadius.sm))
                    .background(p.skeleton)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .height(16.dp)
                    .clip(RoundedCornerShape(GunplaRadius.sm))
                    .background(p.skeleton)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.56f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(GunplaRadius.sm))
                    .background(p.skeleton)
            )
        }
    }
}

@Composable
fun PartCardSkeleton(modifier: Modifier = Modifier) {
    val p = LocalGunplaPalette.current
    val alpha = rememberSkeletonAlpha()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(alpha)
            .clip(RoundedCornerShape(GunplaRadius.lg))
            .background(p.card)
            .border(1.dp, p.border, RoundedCornerShape(GunplaRadius.lg))
            .padding(GunplaSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(GunplaRadius.md))
                .background(p.skeleton)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.42f)
                    .height(16.dp)
                    .clip(RoundedCornerShape(GunplaRadius.sm))
                    .background(p.skeleton)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.68f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(GunplaRadius.sm))
                    .background(p.skeleton)
            )
        }
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(p.skeleton)
        )
    }
}

@Composable
fun WorkbenchSkeleton(modifier: Modifier = Modifier) {
    val p = LocalGunplaPalette.current
    val alpha = rememberSkeletonAlpha()
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = GunplaSpacing.lg, vertical = GunplaSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(GunplaSpacing.md)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.42f)
                .alpha(alpha)
                .clip(RoundedCornerShape(GunplaRadius.lg))
                .background(p.skeleton)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(GunplaSpacing.sm)) {
            Box(
                modifier = Modifier
                    .width(84.dp)
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(p.skeleton)
            )
            Box(
                modifier = Modifier
                    .width(76.dp)
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(p.skeleton)
            )
        }
        PartCardSkeleton()
        PartCardSkeleton()
        SpacerFill()
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.SpacerFill() {
    Box(modifier = Modifier.weight(0.18f))
}

package com.gunpla.mate.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class GunplaPalette(
    val isDark: Boolean,
    val bg: Color,
    val card: Color,
    val elevated: Color,
    val surfaceSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val border: Color,
    val navy: Color,
    val accent: Color,
    val accentHighlight: Color,
    val accentSoft: Color,
    val amber: Color,
    val amberStroke: Color,
    val amberSoft: Color,
    val emerald: Color,
    val emeraldText: Color,
    val emeraldSoft: Color,
    val steel: Color,
    val steelSoft: Color,
    val dockBg: Color,
    val skeleton: Color
)

// Precision Swiss Workbench (Light) — WCAG >= 4.5:1 verified
val LightGunplaPalette = GunplaPalette(
    isDark = false,
    bg = Color(0xFFF8FAFC),
    card = Color(0xFFFFFFFF),
    elevated = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFF1F3F5),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
    border = Color(0xFFE4E7EB),
    navy = Color(0xFF1E3A5F),
    accent = Color(0xFFDC2626),
    accentHighlight = Color(0xFFDC2626),
    accentSoft = Color(0xFFFEF2F2),
    amber = Color(0xFFB45309),
    amberStroke = Color(0xFFF59E0B),
    amberSoft = Color(0xFFFEF3C7),
    emerald = Color(0xFF047857),
    emeraldText = Color(0xFF047857),
    emeraldSoft = Color(0xFFECFDF5),
    steel = Color(0xFF1D4ED8),
    steelSoft = Color(0xFFEFF6FF),
    dockBg = Color(0xFFFFFFFF),
    skeleton = Color(0xFFE2E8F0)
)

// OLED Cutting-Mat Night Mode (Dark)
val DarkGunplaPalette = GunplaPalette(
    isDark = true,
    bg = Color(0xFF090D12),
    card = Color(0xFF121821),
    elevated = Color(0xFF1A2230),
    surfaceSubtle = Color(0xFF161E29),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFF94A3B8),
    textMuted = Color(0xFF64748B),
    border = Color(0xFF263244),
    navy = Color(0xFF1E3A5F),
    accent = Color(0xFFDC2626),
    accentHighlight = Color(0xFFEF4444),
    accentSoft = Color(0xFF35181B),
    amber = Color(0xFFFCD34D),
    amberStroke = Color(0xFFF59E0B),
    amberSoft = Color(0xFF2E220D),
    emerald = Color(0xFF10B981),
    emeraldText = Color(0xFF34D399),
    emeraldSoft = Color(0xFF0F2922),
    steel = Color(0xFF60A5FA),
    steelSoft = Color(0xFF16253E),
    dockBg = Color(0xFF0E141C),
    skeleton = Color(0xFF1E293B)
)

object GunplaSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val touchMin = 44.dp
    val dockButtonH = 48.dp
}

object GunplaRadius {
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
}

val LocalGunplaPalette = staticCompositionLocalOf { LightGunplaPalette }

@Composable
fun GunplaMateTheme(
    isDark: Boolean,
    content: @Composable () -> Unit
) {
    val palette = if (isDark) DarkGunplaPalette else LightGunplaPalette
    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            secondary = palette.navy,
            background = palette.bg,
            surface = palette.card,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            outline = palette.border
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            secondary = palette.navy,
            background = palette.bg,
            surface = palette.card,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            outline = palette.border
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(LocalGunplaPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}

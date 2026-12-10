package com.example.ui.theme

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.core.database.ThemeMode

@Immutable
data class VanijyaGlassColors(
    val isDark: Boolean,
    val isAmoled: Boolean,
    val bgGradientStart: Color,
    val bgGradientMid: Color,
    val bgGradientEnd: Color,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val glowTertiary: Color,
    val cardFill: Color,
    val elevatedFill: Color,
    val borderStart: Color,
    val borderEnd: Color,
    val subtleSurface: Color,
    val reduceGlassEffects: Boolean = false
) {
    val backgroundGradientStart: Color get() = bgGradientStart
    val backgroundGradientMid: Color get() = bgGradientMid
    val backgroundGradientEnd: Color get() = bgGradientEnd
    val glowTopStart: Color get() = glowPrimary
    val glowTopEnd: Color get() = glowSecondary
    val glowBottomCenter: Color get() = glowTertiary
    val cardFillElevated: Color get() = elevatedFill
    val borderGradientStart: Color get() = borderStart
    val borderGradientEnd: Color get() = borderEnd
    val pillFill: Color get() = subtleSurface
    val subtleDivider: Color get() = borderEnd
    val shadowColor: Color get() = if (isDark) Color(0x55000000) else Color(0x1F1E293B)

    val statusVioletText: Color get() = if (isDark) StatusVioletTextDark else StatusVioletTextLight
    val statusBlueText: Color get() = if (isDark) StatusBlueTextDark else StatusBlueTextLight
    val statusEmeraldText: Color get() = if (isDark) StatusEmeraldTextDark else StatusEmeraldTextLight
    val statusGoldText: Color get() = if (isDark) StatusGoldTextDark else StatusGoldTextLight
    val statusRedText: Color get() = if (isDark) StatusRedTextDark else StatusRedTextLight
    val statusCoralText: Color get() = if (isDark) StatusCoralTextDark else StatusCoralTextLight
    val statusAmberText: Color get() = if (isDark) StatusAmberTextDark else StatusAmberTextLight
}

val LocalVanijyaGlass = staticCompositionLocalOf {
    VanijyaGlassColors(
        isDark = true,
        isAmoled = false,
        bgGradientStart = DarkBackground,
        bgGradientMid = DarkGradientMid,
        bgGradientEnd = DarkGradientEnd,
        glowPrimary = Color(0xFF4F46E5).copy(alpha = 0.28f),
        glowSecondary = EmeraldPrimary.copy(alpha = 0.20f),
        glowTertiary = AmberSale.copy(alpha = 0.14f),
        cardFill = GlassFillDark,
        elevatedFill = GlassFillDarkElevated,
        borderStart = GlassBorderDarkStart,
        borderEnd = GlassBorderDarkEnd,
        subtleSurface = Color(0x1FFFFFFF),
        reduceGlassEffects = false
    )
}

private val LightColorScheme = lightColorScheme(
    primary = VioletPrimary,
    onPrimary = BrandOnDarkSurface,
    primaryContainer = VioletSoftContainerLight,
    onPrimaryContainer = IndigoDeep,
    secondary = EmeraldPrimary,
    onSecondary = BrandOnDarkSurface,
    secondaryContainer = EmeraldContainerLight,
    onSecondaryContainer = Color(0xFF053826),
    tertiary = GoldPrimary,
    onTertiary = Color(0xFF281B00),
    tertiaryContainer = GoldContainerLight,
    onTertiaryContainer = Color(0xFF3A2800),
    error = CoralError,
    onError = BrandOnDarkSurface,
    errorContainer = CoralContainerLight,
    onErrorContainer = Color(0xFF4A0E0E),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceDim = Color(0xFFE8ECF4),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F9FC),
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerHigh = Color(0xFFEAEFF7),
    surfaceContainerHighest = Color(0xFFE2E8F0),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFCBD5E1),
    inverseSurface = Color(0xFF1F2430),
    inverseOnSurface = Color(0xFFF8FAFC),
    inversePrimary = Color(0xFF93C5FD)
)

private val DarkColorScheme = darkColorScheme(
    primary = VioletBright,
    onPrimary = Color(0xFF140C3D),
    primaryContainer = VioletSoftContainerDark,
    onPrimaryContainer = Color(0xFFE5DEFF),
    secondary = EmeraldBright,
    onSecondary = Color(0xFF003824),
    secondaryContainer = EmeraldContainerDark,
    onSecondaryContainer = Color(0xFFB5F7DC),
    tertiary = GoldBright,
    onTertiary = Color(0xFF3B2800),
    tertiaryContainer = GoldContainerDark,
    onTertiaryContainer = Color(0xFFFFE4A8),
    error = CoralBright,
    onError = Color(0xFF470A0A),
    errorContainer = CoralContainerDark,
    onErrorContainer = Color(0xFFFFD8D8),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceDim = Color(0xFF0B0E20),
    surfaceBright = Color(0xFF252D54),
    surfaceContainerLowest = Color(0xFF090C1C),
    surfaceContainerLow = Color(0xFF121731),
    surfaceContainer = Color(0xFF161C3A),
    surfaceContainerHigh = Color(0xFF1D2448),
    surfaceContainerHighest = Color(0xFF252E5A),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFF3B4578),
    inverseSurface = Color(0xFFF1F5F9),
    inverseOnSurface = Color(0xFF111827),
    inversePrimary = Color(0xFF2563EB)
)

private val AmoledColorScheme = DarkColorScheme.copy(
    background = AmoledBackground,
    onBackground = DarkOnSurface,
    surface = AmoledSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = AmoledSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceDim = Color(0xFF000000),
    surfaceBright = Color(0xFF1A203C),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF070A16),
    surfaceContainer = Color(0xFF0C1022),
    surfaceContainerHigh = Color(0xFF121830),
    surfaceContainerHighest = Color(0xFF192140),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFF2D355E),
    inverseSurface = Color(0xFFE5E7EB),
    inverseOnSurface = Color(0xFF090D16),
    inversePrimary = Color(0xFF1D4ED8)
)

val VanijyaShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VanijyaTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    reduceGlassEffects: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val autoReduceGlass = remember(context) {
        val isLowRam = runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.isLowRamDevice == true
        }.getOrDefault(false)
        isLowRam || Build.VERSION.SDK_INT < Build.VERSION_CODES.S
    }
    val effectiveReduceGlass = reduceGlassEffects || autoReduceGlass

    val systemDark = isSystemInDarkTheme()
    val effectiveMode = when (themeMode) {
        ThemeMode.SYSTEM -> if (systemDark) ThemeMode.DARK else ThemeMode.LIGHT
        else -> themeMode
    }

    val colorScheme = when (effectiveMode) {
        ThemeMode.LIGHT -> LightColorScheme
        ThemeMode.DARK -> DarkColorScheme
        ThemeMode.AMOLED -> AmoledColorScheme
        ThemeMode.SYSTEM -> LightColorScheme
    }

    val glassColors = when (effectiveMode) {
        ThemeMode.LIGHT -> VanijyaGlassColors(
            isDark = false,
            isAmoled = false,
            bgGradientStart = LightBackground,
            bgGradientMid = LightGradientMid,
            bgGradientEnd = LightGradientEnd,
            glowPrimary = Color(0xFF93C5FD).copy(alpha = if (effectiveReduceGlass) 0.16f else 0.44f),
            glowSecondary = Color(0xFF6EE7B7).copy(alpha = if (effectiveReduceGlass) 0.12f else 0.38f),
            glowTertiary = Color(0xFFFDE68A).copy(alpha = if (effectiveReduceGlass) 0.10f else 0.30f),
            cardFill = if (effectiveReduceGlass) ReducedGlassFillLight else GlassFillLight,
            elevatedFill = if (effectiveReduceGlass) ReducedGlassFillLightElevated else GlassFillLightElevated,
            borderStart = GlassBorderLightStart,
            borderEnd = GlassBorderLightEnd,
            subtleSurface = if (effectiveReduceGlass) LightSurfaceVariant else Color(0xB3FFFFFF),
            reduceGlassEffects = effectiveReduceGlass
        )
        ThemeMode.AMOLED -> VanijyaGlassColors(
            isDark = true,
            isAmoled = true,
            bgGradientStart = AmoledBackground,
            bgGradientMid = AmoledBackground,
            bgGradientEnd = AmoledBackground,
            glowPrimary = VioletPrimary.copy(alpha = if (effectiveReduceGlass) 0.06f else 0.16f),
            glowSecondary = EmeraldPrimary.copy(alpha = if (effectiveReduceGlass) 0.04f else 0.12f),
            glowTertiary = AmberSale.copy(alpha = if (effectiveReduceGlass) 0.03f else 0.08f),
            cardFill = if (effectiveReduceGlass) ReducedGlassFillAmoled else GlassFillAmoled,
            elevatedFill = if (effectiveReduceGlass) ReducedGlassFillAmoledElevated else Color(0x33141B38),
            borderStart = GlassBorderAmoledStart,
            borderEnd = GlassBorderAmoledEnd,
            subtleSurface = if (effectiveReduceGlass) AmoledSurfaceVariant else Color(0x26FFFFFF),
            reduceGlassEffects = effectiveReduceGlass
        )
        else -> VanijyaGlassColors(
            isDark = true,
            isAmoled = false,
            bgGradientStart = DarkBackground,
            bgGradientMid = DarkGradientMid,
            bgGradientEnd = DarkGradientEnd,
            glowPrimary = Color(0xFF4F46E5).copy(alpha = if (effectiveReduceGlass) 0.12f else 0.32f),
            glowSecondary = EmeraldPrimary.copy(alpha = if (effectiveReduceGlass) 0.08f else 0.22f),
            glowTertiary = AmberSale.copy(alpha = if (effectiveReduceGlass) 0.06f else 0.16f),
            cardFill = if (effectiveReduceGlass) ReducedGlassFillDark else GlassFillDark,
            elevatedFill = if (effectiveReduceGlass) ReducedGlassFillDarkElevated else GlassFillDarkElevated,
            borderStart = GlassBorderDarkStart,
            borderEnd = GlassBorderDarkEnd,
            subtleSurface = if (effectiveReduceGlass) DarkSurfaceVariant else Color(0x29FFFFFF),
            reduceGlassEffects = effectiveReduceGlass
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            runCatching {
                val window = (view.context as? Activity)?.window ?: return@SideEffect
                val controller = WindowCompat.getInsetsController(window, view)
                val isLight = effectiveMode == ThemeMode.LIGHT
                controller.isAppearanceLightStatusBars = isLight
                controller.isAppearanceLightNavigationBars = isLight
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = VanijyaShapes
    ) {
        CompositionLocalProvider(
            LocalVanijyaGlass provides glassColors,
            LocalContentColor provides colorScheme.onSurface
        ) {
            content()
        }
    }
}

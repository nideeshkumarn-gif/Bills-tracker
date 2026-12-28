package com.billstracker.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.billstracker.app.settings.Palette
import com.billstracker.app.settings.Settings
import com.billstracker.app.settings.ThemeMode
import androidx.compose.foundation.shape.RoundedCornerShape

/** Companion accent used for gradients, derived per palette. */
private fun accentFor(p: Palette): Color = when (p) {
    Palette.INDIGO -> Color(0xFF9B5DE5)
    Palette.EMERALD -> Color(0xFF14B8A6)
    Palette.SUNSET -> Color(0xFFE83F6F)
    Palette.OCEAN -> Color(0xFF22C1C3)
    Palette.ROSE -> Color(0xFFF59E0B)
}

private fun lightScheme(p: Palette): ColorScheme {
    val seed = Color(p.seed)
    val accent = accentFor(p)
    val bg = lerp(Color.White, seed, 0.03f)
    return lightColorScheme(
        primary = seed,
        onPrimary = Color.White,
        primaryContainer = lerp(Color.White, seed, 0.16f),
        onPrimaryContainer = lerp(seed, Color.Black, 0.55f),
        secondary = lerp(seed, Color(0xFF5F6368), 0.5f),
        onSecondary = Color.White,
        secondaryContainer = lerp(Color.White, seed, 0.10f),
        onSecondaryContainer = lerp(seed, Color.Black, 0.6f),
        tertiary = accent,
        onTertiary = Color.White,
        tertiaryContainer = lerp(Color.White, accent, 0.16f),
        onTertiaryContainer = lerp(accent, Color.Black, 0.6f),
        background = bg,
        onBackground = Color(0xFF1B1B21),
        surface = bg,
        onSurface = Color(0xFF1B1B21),
        surfaceVariant = lerp(Color.White, seed, 0.08f),
        onSurfaceVariant = Color(0xFF5C5C68),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = lerp(Color.White, seed, 0.04f),
        surfaceContainer = lerp(Color.White, seed, 0.06f),
        surfaceContainerHigh = lerp(Color.White, seed, 0.09f),
        surfaceContainerHighest = lerp(Color.White, seed, 0.12f),
        outline = Color(0xFF8E8E9A),
        outlineVariant = lerp(Color.White, seed, 0.18f),
    )
}

private fun darkScheme(p: Palette): ColorScheme {
    val seed = lerp(Color(p.seed), Color.White, 0.35f)
    val accent = lerp(accentFor(p), Color.White, 0.25f)
    val bg = lerp(Color(0xFF0F0F14), Color(p.seed), 0.05f)
    return darkColorScheme(
        primary = seed,
        onPrimary = lerp(Color(p.seed), Color.Black, 0.7f),
        primaryContainer = lerp(bg, Color(p.seed), 0.45f),
        onPrimaryContainer = lerp(seed, Color.White, 0.7f),
        secondary = lerp(seed, Color(0xFFB0B0BA), 0.5f),
        onSecondary = Color(0xFF1B1B21),
        secondaryContainer = lerp(bg, Color(p.seed), 0.25f),
        onSecondaryContainer = Color(0xFFE6E6F0),
        tertiary = accent,
        onTertiary = Color(0xFF1B1B21),
        tertiaryContainer = lerp(bg, accentFor(p), 0.4f),
        onTertiaryContainer = Color(0xFFF2F2F8),
        background = bg,
        onBackground = Color(0xFFE6E6EE),
        surface = bg,
        onSurface = Color(0xFFE6E6EE),
        surfaceVariant = lerp(bg, Color(p.seed), 0.14f),
        onSurfaceVariant = Color(0xFFB4B4C0),
        surfaceContainerLowest = Color(0xFF0A0A0E),
        surfaceContainerLow = lerp(bg, Color(p.seed), 0.06f),
        surfaceContainer = lerp(bg, Color(p.seed), 0.09f),
        surfaceContainerHigh = lerp(bg, Color(p.seed), 0.13f),
        surfaceContainerHighest = lerp(bg, Color(p.seed), 0.17f),
        outline = Color(0xFF7A7A86),
        outlineVariant = lerp(bg, Color(p.seed), 0.25f),
    )
}

private val AppTypography = Typography().let { t ->
    t.copy(
        displaySmall = t.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

val AmountStyle = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)

@Composable
fun BillsTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val scheme = when {
        settings.dynamicColor && Build.VERSION.SDK_INT >= 31 ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkScheme(settings.palette)
        else -> lightScheme(settings.palette)
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes) {
        // Text and icons are black unless a Surface or Scaffold says otherwise, and the PIN and first-run screens use neither.
        CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
    }
}

/** Hero gradient colors for the current theme. */
@Composable
fun heroGradient(): List<Color> {
    val c = MaterialTheme.colorScheme
    return listOf(c.primary, lerp(c.primary, c.tertiary, 0.85f))
}

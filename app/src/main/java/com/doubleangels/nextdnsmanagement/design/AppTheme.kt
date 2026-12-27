package com.doubleangels.nextdnsmanagement.design

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import com.doubleangels.nextdnsmanagement.design.color.ContrastLevel
import com.doubleangels.nextdnsmanagement.design.color.DarkHigh
import com.doubleangels.nextdnsmanagement.design.color.DarkMedium
import com.doubleangels.nextdnsmanagement.design.color.DarkStandard
import com.doubleangels.nextdnsmanagement.design.color.LightHigh
import com.doubleangels.nextdnsmanagement.design.color.LightMedium
import com.doubleangels.nextdnsmanagement.design.color.LightStandard
import com.doubleangels.nextdnsmanagement.design.color.StatusColors
import com.doubleangels.nextdnsmanagement.design.color.StatusPalette

/** The fallback scheme for a mode and contrast level, used when dynamic colour is off. */
fun fallbackScheme(dark: Boolean, contrast: ContrastLevel): ColorScheme = when (contrast) {
    ContrastLevel.Standard -> if (dark) DarkStandard else LightStandard
    ContrastLevel.Medium -> if (dark) DarkMedium else LightMedium
    ContrastLevel.High -> if (dark) DarkHigh else LightHigh
}

/**
 * Rounder than the Material baseline, as Material 3 Expressive suggests: cards and sheets
 * read as soft, friendly surfaces, and small controls stay compact.
 */
val AppShapes: Shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

/** Text styles beyond the Material type scale. */
@Immutable
data class AppTextStyles(
    /** Domains, IDs and endpoints: monospace, so look-alike characters stand apart. */
    val mono: TextStyle,
    val monoSmall: TextStyle,
)

val LocalStatusColors = staticCompositionLocalOf<StatusColors> { error("AppTheme is missing") }
val LocalAppTextStyles = staticCompositionLocalOf<AppTextStyles> { error("AppTheme is missing") }

/** True when the user turned animations off. Components skip motion that only decorates. */
val LocalReducedMotion = staticCompositionLocalOf { false }

/** Shortcuts to the app's own theme values, next to [MaterialTheme]. */
object AppTheme {
    val status: StatusColors
        @Composable @ReadOnlyComposable get() = LocalStatusColors.current

    val text: AppTextStyles
        @Composable @ReadOnlyComposable get() = LocalAppTextStyles.current

    val reducedMotion: Boolean
        @Composable @ReadOnlyComposable get() = LocalReducedMotion.current
}

/**
 * The app theme. Dynamic colour is the default (minSdk 33 always has it).
 * With dynamic colour off, the fallback scheme follows the system contrast
 * setting on Android 14+. Status roles are derived from whichever scheme is in
 * use, so they match the wallpaper and keep WCAG AA contrast.
 *
 * [contrast] and [reducedMotion] can be fixed for previews and screenshot tests.
 */
@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    contrast: ContrastLevel = rememberSystemContrast(),
    reducedMotion: Boolean = rememberReducedMotion(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    // Material You: every main colour comes from the wallpaper.
    val wallpaper = when {
        dynamicColor && darkTheme -> dynamicDarkColorScheme(context)
        dynamicColor -> dynamicLightColorScheme(context)
        else -> fallbackScheme(darkTheme, contrast)
    }
    val status = remember(wallpaper, darkTheme, contrast) {
        StatusPalette.build(wallpaper.primary, wallpaper.surface, darkTheme, contrast)
    }
    // Except red: errors use the same contrast-checked red as blocked queries, on any wallpaper.
    val scheme = remember(wallpaper, status) {
        wallpaper.copy(
            error = status.blocked.color,
            onError = status.blocked.onColor,
            errorContainer = status.blocked.container,
            onErrorContainer = status.blocked.onContainer,
        )
    }
    val typography = remember { appTypography() }
    val textStyles = remember(typography) {
        AppTextStyles(
            // Domains and addresses use the system font, with even-width digits so they line up.
            mono = typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            monoSmall = typography.bodySmall.copy(fontFeatureSettings = "tnum"),
        )
    }
    // An explicit, visible selection colour. Issue #666: selected text was covered by a black square.
    val selection = remember(scheme) {
        TextSelectionColors(handleColor = scheme.primary, backgroundColor = scheme.primary.copy(alpha = 0.4f))
    }
    MaterialExpressiveTheme(
        colorScheme = scheme,
        typography = typography,
        shapes = AppShapes,
        // Springy, slightly overshooting motion. "Remove animations" still turns it off system-wide.
        motionScheme = if (reducedMotion) MotionScheme.standard() else MotionScheme.expressive(),
    ) {
        CompositionLocalProvider(
            LocalStatusColors provides status,
            LocalAppTextStyles provides textStyles,
            LocalReducedMotion provides reducedMotion,
            LocalTextSelectionColors provides selection,
            content = content,
        )
    }
}

/** The system contrast level on Android 14+, updated live. Standard elsewhere and in previews. */
@Composable
fun rememberSystemContrast(): ContrastLevel {
    val context = LocalContext.current
    if (LocalInspectionMode.current || Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return ContrastLevel.Standard
    val manager = remember(context) { context.getSystemService<UiModeManager>() } ?: return ContrastLevel.Standard
    var level by remember(manager) { mutableStateOf(ContrastLevel.fromSystem(manager.contrast)) }
    DisposableEffect(manager) {
        val listener = UiModeManager.ContrastChangeListener { level = ContrastLevel.fromSystem(it) }
        manager.addContrastChangeListener(context.mainExecutor, listener)
        onDispose { manager.removeContrastChangeListener(listener) }
    }
    return level
}

/** True when "Remove animations" is on, which sets the animator duration scale to 0. */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    if (LocalInspectionMode.current) return false
    return remember(context) { animatorScale(context) == 0f }
}

private fun animatorScale(context: Context): Float =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

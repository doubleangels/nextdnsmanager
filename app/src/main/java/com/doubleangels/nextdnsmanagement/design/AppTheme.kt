package com.doubleangels.nextdnsmanagement.design

import androidx.compose.ui.unit.sp
import android.app.UiModeManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.BorderStroke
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
import com.doubleangels.nextdnsmanagement.design.color.BlueDarkStandard
import com.doubleangels.nextdnsmanagement.design.color.BlueLightStandard
import com.doubleangels.nextdnsmanagement.design.color.BlueDarkMedium
import com.doubleangels.nextdnsmanagement.design.color.BlueLightMedium
import com.doubleangels.nextdnsmanagement.design.color.BlueDarkHigh
import com.doubleangels.nextdnsmanagement.design.color.BlueLightHigh
import com.doubleangels.nextdnsmanagement.design.color.SlateDarkStandard
import com.doubleangels.nextdnsmanagement.design.color.SlateLightStandard
import com.doubleangels.nextdnsmanagement.design.color.SlateDarkMedium
import com.doubleangels.nextdnsmanagement.design.color.SlateLightMedium
import com.doubleangels.nextdnsmanagement.design.color.SlateDarkHigh
import com.doubleangels.nextdnsmanagement.design.color.SlateLightHigh
import com.doubleangels.nextdnsmanagement.design.color.EmeraldDarkStandard
import com.doubleangels.nextdnsmanagement.design.color.EmeraldLightStandard
import com.doubleangels.nextdnsmanagement.design.color.EmeraldDarkMedium
import com.doubleangels.nextdnsmanagement.design.color.EmeraldLightMedium
import com.doubleangels.nextdnsmanagement.design.color.EmeraldDarkHigh
import com.doubleangels.nextdnsmanagement.design.color.EmeraldLightHigh
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.design.color.StatusColors
import com.doubleangels.nextdnsmanagement.design.color.StatusPalette

/** The fixed palettes offered when dynamic colour is off, each from one seed colour. */
enum class ThemeSeed(val seed: Color, @androidx.annotation.StringRes val label: Int) {
    /** Crisp and authoritative, the default. */
    NetworkBlue(Color(0xFF0061A4), R.string.seed_network_blue),

    /** An understated steel, easy on the eyes. */
    TerminalSlate(Color(0xFF3A5A78), R.string.seed_terminal_slate),

    /** A calm, security-minded green. */
    ShieldEmerald(Color(0xFF146C43), R.string.seed_shield_emerald),
    ;

    companion object {
        fun fromName(name: String?): ThemeSeed = entries.firstOrNull { it.name == name } ?: NetworkBlue
    }
}

/** The fallback scheme for a seed, mode and contrast level, used when dynamic colour is off. */
fun fallbackScheme(dark: Boolean, contrast: ContrastLevel, seed: ThemeSeed = ThemeSeed.NetworkBlue): ColorScheme = when (seed) {
    ThemeSeed.NetworkBlue -> when (contrast) {
        ContrastLevel.Standard -> if (dark) BlueDarkStandard else BlueLightStandard
        ContrastLevel.Medium -> if (dark) BlueDarkMedium else BlueLightMedium
        ContrastLevel.High -> if (dark) BlueDarkHigh else BlueLightHigh
    }
    ThemeSeed.TerminalSlate -> when (contrast) {
        ContrastLevel.Standard -> if (dark) SlateDarkStandard else SlateLightStandard
        ContrastLevel.Medium -> if (dark) SlateDarkMedium else SlateLightMedium
        ContrastLevel.High -> if (dark) SlateDarkHigh else SlateLightHigh
    }
    ThemeSeed.ShieldEmerald -> when (contrast) {
        ContrastLevel.Standard -> if (dark) EmeraldDarkStandard else EmeraldLightStandard
        ContrastLevel.Medium -> if (dark) EmeraldDarkMedium else EmeraldLightMedium
        ContrastLevel.High -> if (dark) EmeraldDarkHigh else EmeraldLightHigh
    }
}

/**
 * Rounder than the Material baseline, as Material 3 Expressive suggests: cards and sheets
 * read as soft, friendly surfaces, and small controls stay compact.
 */
val AppShapes: Shapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    // Inline tags such as record types and blocklist names.
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    // Metric cards, dialogs and grouped settings.
    large = RoundedCornerShape(20.dp),
    // Hero and chart cards.
    extraLarge = RoundedCornerShape(28.dp),
)

/** Light, dark, or whatever the system uses. */
enum class ThemeMode {
    System, Light, Dark;

    companion object {
        fun fromName(name: String?): ThemeMode = entries.firstOrNull { it.name == name } ?: System
    }
}

/** The look the user picked in App Settings. */
@Immutable
data class ThemeSettings(
    val mode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = true,
    val pureBlack: Boolean = false,
    val seed: ThemeSeed = ThemeSeed.NetworkBlue,
)

/**
 * Black canvas for OLED screens. Cards stay a step lighter and get a hairline outline
 * ([LocalCardOutline]), so their edges stay crisp on black.
 */
internal fun ColorScheme.pureBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color(0xFF080A0C),
    surfaceContainerLow = Color(0xFF111418),
    surfaceDim = Color.Black,
)

/** The hairline around cards on a pure black canvas, or null on every other canvas. */
val LocalCardOutline = staticCompositionLocalOf<BorderStroke?> { null }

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

    /** The hairline cards draw on a pure black canvas, null otherwise. */
    val cardOutline: BorderStroke?
        @Composable @ReadOnlyComposable get() = LocalCardOutline.current
}

/**
 * The app theme. Dynamic colour is the default (minSdk 33 always has it).
 * With dynamic colour off, the fallback scheme follows the system contrast
 * setting on Android 14+. Status roles are derived from whichever scheme is in
 * use, so they match the wallpaper and keep WCAG AA contrast.
 *
 * [pureBlack] turns the dark canvas black for OLED screens.
 *
 * [contrast] and [reducedMotion] can be fixed for previews and screenshot tests.
 */
@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    pureBlack: Boolean = false,
    seed: ThemeSeed = ThemeSeed.NetworkBlue,
    contrast: ContrastLevel = rememberSystemContrast(),
    reducedMotion: Boolean = rememberReducedMotion(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    // Material You: every main colour comes from the wallpaper.
    val base = when {
        dynamicColor && darkTheme -> dynamicDarkColorScheme(context)
        dynamicColor -> dynamicLightColorScheme(context)
        else -> fallbackScheme(darkTheme, contrast, seed)
    }
    val wallpaper = remember(base, darkTheme, pureBlack) { if (darkTheme && pureBlack) base.pureBlack() else base }
    val status = remember(wallpaper, darkTheme, contrast) {
        StatusPalette.build(wallpaper.primary, wallpaper.surface, darkTheme, contrast, wallpaper.tertiary)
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
            // Domains, addresses and IDs: JetBrains Mono, 13.5sp, with a slashed zero.
            mono = typography.bodyMedium.copy(fontFamily = AppMono, fontSize = 13.5.sp, lineHeight = 19.sp, fontFeatureSettings = "zero"),
            monoSmall = typography.bodySmall.copy(fontFamily = AppMono, fontSize = 12.sp, lineHeight = 16.sp, fontFeatureSettings = "zero"),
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
            LocalCardOutline provides if (darkTheme && pureBlack) BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.25f)) else null,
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

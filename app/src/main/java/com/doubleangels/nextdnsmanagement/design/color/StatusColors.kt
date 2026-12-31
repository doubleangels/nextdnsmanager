package com.doubleangels.nextdnsmanagement.design.color

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sign

/** The contrast settings of Android 14+ (`UiModeManager.getContrast`), and the fallback schemes generated for each. */
enum class ContrastLevel(internal val text: Double, internal val ui: Double) {
    Standard(text = 4.5, ui = 3.0),
    Medium(text = 6.0, ui = 3.0),
    High(text = 7.0, ui = 4.5),
    ;

    companion object {
        /** Maps the system value, from -1 to 1, the way Material maps it to its three schemes. */
        fun fromSystem(value: Float): ContrastLevel = when {
            value >= 2f / 3 -> High
            value >= 1f / 3 -> Medium
            else -> Standard
        }
    }
}

/** One status: a strong colour with its text colour, and a container with its text colour. */
@Immutable
data class StatusRole(val color: Color, val onColor: Color, val container: Color, val onContainer: Color)

/**
 * Colour roles for query status. Every screen reads these instead of
 * hardcoding colours, and every use pairs the colour with an icon or a word.
 */
@Immutable
data class StatusColors(
    val blocked: StatusRole,
    val allowed: StatusRole,
    val neutral: StatusRole,
    /** Unencrypted DNS, failed queries, and paused or degraded protection. */
    val warning: StatusRole,
    /** Answers a DNS rewrite gave. Built on the scheme's tertiary hue. */
    val rewritten: StatusRole,
    /** Queries sent on through a relay, such as iCloud Private Relay. Teal. */
    val relayed: StatusRole,
)

/**
 * Builds the status roles for a scheme. Green is turned up to 15° toward the
 * scheme's primary hue (the Material harmonisation rule), so it sits well with
 * any wallpaper colour. Amber turns 8° at most, so it never reads as green or red, and blocked turns 4° at most: it must read as red on every
 * wallpaper, never as pink or orange. Lightness is then pushed until every text
 * pair meets [ContrastLevel.text] and every strong colour stands out from the
 * surface by [ContrastLevel.ui]. WCAG AA holds by construction, for fallback
 * and dynamic schemes alike.
 */
internal object StatusPalette {

    private const val BLOCKED_HUE = 27.0
    private const val ALLOWED_HUE = 145.0
    private const val MAX_SHIFT = 15.0
    private const val BLOCKED_MAX_SHIFT = 4.0
    private const val WARNING_HUE = 70.0
    private const val WARNING_MAX_SHIFT = 8.0
    private const val RELAYED_HUE = 205.0

    fun build(primary: Color, surface: Color, dark: Boolean, level: ContrastLevel, tertiary: Color = primary): StatusColors {
        val primaryHue = ColorMath.toOklch(primary.toArgb()).h
        val tertiaryHue = ColorMath.toOklch(tertiary.toArgb()).h
        val surfaceArgb = surface.toArgb()
        return StatusColors(
            blocked = role(harmonize(BLOCKED_HUE, primaryHue, BLOCKED_MAX_SHIFT), 0.21, surfaceArgb, dark, level),
            allowed = role(harmonize(ALLOWED_HUE, primaryHue), 0.15, surfaceArgb, dark, level),
            neutral = role(primaryHue, 0.025, surfaceArgb, dark, level),
            warning = role(harmonize(WARNING_HUE, primaryHue, WARNING_MAX_SHIFT), 0.15, surfaceArgb, dark, level),
            rewritten = role(tertiaryHue, 0.10, surfaceArgb, dark, level),
            relayed = role(harmonize(RELAYED_HUE, primaryHue), 0.10, surfaceArgb, dark, level),
        )
    }

    fun harmonize(hue: Double, toward: Double, maxShift: Double = MAX_SHIFT): Double {
        val delta = ColorMath.hueDelta(hue, toward)
        val shift = min(abs(delta) * 0.5, maxShift) * sign(delta)
        return (hue + shift + 360) % 360
    }

    private fun role(hue: Double, chroma: Double, surface: Int, dark: Boolean, level: ContrastLevel): StatusRole {
        val containerChroma = chroma * 0.35
        // Starting points, then lightness moves away from the partner until contrast is met.
        val on = if (dark) ColorMath.fromOklch(0.25, chroma * 0.4, hue) else WHITE
        val color = solve(if (dark) 0.80 else 0.52, chroma, hue, step = if (dark) STEP else -STEP) { c ->
            ColorMath.contrast(c, on) >= level.text && ColorMath.contrast(c, surface) >= level.ui
        }
        val container = ColorMath.fromOklch(if (dark) 0.36 else 0.93, containerChroma, hue)
        val onContainer = solve(if (dark) 0.92 else 0.32, chroma * 0.6, hue, step = if (dark) STEP else -STEP) { c ->
            ColorMath.contrast(c, container) >= level.text
        }
        return StatusRole(Color(color), Color(on), Color(container), Color(onContainer))
    }

    /** Moves lightness by [step] until [ok] holds. Ends at black or white, which always qualify here. */
    private fun solve(start: Double, chroma: Double, hue: Double, step: Double, ok: (Int) -> Boolean): Int {
        var l = start
        while (true) {
            val candidate = ColorMath.fromOklch(l, chroma, hue)
            if (ok(candidate) || l <= 0.0 || l >= 1.0) return candidate
            l = (l + step).coerceIn(0.0, 1.0)
        }
    }

    private const val STEP = 0.01
    private const val WHITE = 0xFFFFFFFF.toInt()
}

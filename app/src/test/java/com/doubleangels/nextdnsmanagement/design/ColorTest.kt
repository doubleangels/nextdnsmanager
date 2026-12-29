package com.doubleangels.nextdnsmanagement.design

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.doubleangels.nextdnsmanagement.design.color.ColorMath
import com.doubleangels.nextdnsmanagement.design.color.ContrastLevel
import com.doubleangels.nextdnsmanagement.design.color.StatusColors
import com.doubleangels.nextdnsmanagement.design.color.StatusPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ColorTest {

    private fun contrast(a: Color, b: Color) = ColorMath.contrast(a.toArgb(), b.toArgb())

    private fun assertContrast(what: String, a: Color, b: Color, min: Double) {
        val ratio = contrast(a, b)
        assertTrue("$what is %.2f:1, needs %.1f:1".format(ratio, min), ratio >= min - 0.005)
    }

    private fun assertStatus(what: String, status: StatusColors, surface: Color, level: ContrastLevel) {
        for ((name, role) in listOf("blocked" to status.blocked, "allowed" to status.allowed, "neutral" to status.neutral)) {
            assertContrast("$what $name on", role.onColor, role.color, level.text)
            assertContrast("$what $name onContainer", role.onContainer, role.container, level.text)
            assertContrast("$what $name against surface", role.color, surface, level.ui)
        }
    }

    @Test
    fun wcagContrastAndOklchRoundTrip() {
        assertEquals(21.0, ColorMath.contrast(0xFFFFFFFF.toInt(), 0xFF000000.toInt()), 0.01)
        assertEquals(1.0, ColorMath.contrast(0xFF007BFF.toInt(), 0xFF007BFF.toInt()), 0.0001)
        for (argb in listOf(0xFF007BFF, 0xFFD93025, 0xFF1E8E3E, 0xFF808080, 0xFFFFFFFF, 0xFF000000).map { it.toInt() }) {
            val c = ColorMath.toOklch(argb)
            assertEquals(Integer.toHexString(argb), argb, ColorMath.fromOklch(c.l, c.c, c.h))
        }
        // Out of gamut chroma is reduced, not wrapped.
        val clipped = ColorMath.fromOklch(0.9, 0.4, 145.0)
        assertTrue(ColorMath.toOklch(clipped).c < 0.4)
    }

    @Test
    fun harmonizationMovesAtMost15DegreesTowardThePrimary() {
        // Red toward blue: the short way round is backwards through 0, capped at 15 degrees.
        assertEquals(12.0, StatusPalette.harmonize(27.0, 260.0), 0.001)
        // Blocked stays red: 4° at most, even toward a blue primary.
        assertEquals(23.0, StatusPalette.harmonize(27.0, 260.0, 4.0), 0.001)
        // Close hues move halfway.
        assertEquals(30.0, StatusPalette.harmonize(27.0, 33.0), 0.001)
        assertEquals(352.5, StatusPalette.harmonize(5.0, 340.0), 0.001)
        for (primary in 0 until 360 step 7) {
            val shifted = StatusPalette.harmonize(145.0, primary.toDouble())
            assertTrue(abs(ColorMath.hueDelta(145.0, shifted)) <= 15.0001)
        }
    }

    @Test
    fun fallbackSchemesMeetTheirContrastLevel() {
        for (seed in ThemeSeed.entries) for (level in ContrastLevel.entries) {
            for (dark in listOf(false, true)) {
                val s = fallbackScheme(dark, level, seed)
                val what = "$seed ${if (dark) "dark" else "light"} $level"
                // Material guarantees 4.5:1 for standard and medium schemes and 7:1 for high.
                val min = if (level == ContrastLevel.High) 7.0 else 4.5
                schemePairs(s).forEach { (name, pair) -> assertContrast("$what $name", pair.first, pair.second, min) }
                assertStatus(what, StatusPalette.build(s.primary, s.surface, dark, level), s.surface, level)
            }
        }
    }

    @Test
    fun eachPaletteKeepsItsSeedHue() {
        for (seed in ThemeSeed.entries) {
            val wanted = ColorMath.toOklch(seed.seed.toArgb())
            for (dark in listOf(false, true)) {
                val primary = ColorMath.toOklch(fallbackScheme(dark, ContrastLevel.Standard, seed).primary.toArgb())
                assertTrue("$seed primary hue stays on its seed", ColorMath.hueNear(primary.h, wanted.h, 10.0))
            }
        }
    }

    /** Stands in for dynamic colour: every wallpaper hue, light and dark, at every contrast level. */
    @Test
    fun statusRolesHoldForAnyWallpaperColour() {
        val lightSurface = Color(0xFFFCF8FB)
        val darkSurface = Color(0xFF131316)
        for (hue in 0 until 360 step 5) {
            for (chroma in listOf(0.02, 0.08, 0.15)) {
                val primary = Color(ColorMath.fromOklch(0.55, chroma, hue.toDouble()))
                for (level in ContrastLevel.entries) {
                    assertStatus("hue $hue light $level", StatusPalette.build(primary, lightSurface, false, level), lightSurface, level)
                    assertStatus("hue $hue dark $level", StatusPalette.build(primary, darkSurface, true, level), darkSurface, level)
                }
            }
        }
    }

    @Test
    fun blockedStaysRedAndAllowedStaysGreen() {
        for (hue in 0 until 360 step 10) {
            val primary = Color(ColorMath.fromOklch(0.55, 0.12, hue.toDouble()))
            val status = StatusPalette.build(primary, Color.White, false, ContrastLevel.Standard)
            assertTrue(ColorMath.hueNear(ColorMath.toOklch(status.blocked.color.toArgb()).h, 27.0, 16.0))
            assertTrue(ColorMath.hueNear(ColorMath.toOklch(status.allowed.color.toArgb()).h, 145.0, 16.0))
        }
    }

    @Test
    fun systemContrastMapping() {
        assertEquals(ContrastLevel.Standard, ContrastLevel.fromSystem(-1f))
        assertEquals(ContrastLevel.Standard, ContrastLevel.fromSystem(0f))
        assertEquals(ContrastLevel.Medium, ContrastLevel.fromSystem(0.5f))
        assertEquals(ContrastLevel.High, ContrastLevel.fromSystem(1f))
    }

    private fun schemePairs(s: ColorScheme): List<Pair<String, Pair<Color, Color>>> = listOf(
        "onPrimary" to (s.onPrimary to s.primary),
        "onPrimaryContainer" to (s.onPrimaryContainer to s.primaryContainer),
        "onSecondary" to (s.onSecondary to s.secondary),
        "onSecondaryContainer" to (s.onSecondaryContainer to s.secondaryContainer),
        "onTertiary" to (s.onTertiary to s.tertiary),
        "onTertiaryContainer" to (s.onTertiaryContainer to s.tertiaryContainer),
        "onError" to (s.onError to s.error),
        "onErrorContainer" to (s.onErrorContainer to s.errorContainer),
        "onSurface" to (s.onSurface to s.surface),
        "onSurfaceVariant" to (s.onSurfaceVariant to s.surface),
        "onSurface on highest container" to (s.onSurface to s.surfaceContainerHighest),
    )
}

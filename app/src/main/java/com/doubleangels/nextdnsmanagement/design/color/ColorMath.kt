package com.doubleangels.nextdnsmanagement.design.color

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The small amount of colour science the status roles need: OKLCH for
 * perceptual lightness and hue, and WCAG 2 contrast ratios. Colours are
 * opaque ARGB ints, so this runs in plain JVM tests.
 */
internal object ColorMath {

    data class Oklch(val l: Double, val c: Double, val h: Double)

    fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    fun luminance(argb: Int): Double {
        val r = linear(((argb shr 16) and 0xFF) / 255.0)
        val g = linear(((argb shr 8) and 0xFF) / 255.0)
        val b = linear((argb and 0xFF) / 255.0)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fun toOklch(argb: Int): Oklch {
        val r = linear(((argb shr 16) and 0xFF) / 255.0)
        val g = linear(((argb shr 8) and 0xFF) / 255.0)
        val b = linear((argb and 0xFF) / 255.0)
        val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        val okL = 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s
        val okA = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s
        val okB = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
        val hue = Math.toDegrees(atan2(okB, okA)).let { if (it < 0) it + 360 else it }
        return Oklch(okL, sqrt(okA * okA + okB * okB), hue)
    }

    /** The closest sRGB colour: chroma is reduced until the colour fits the gamut. */
    fun fromOklch(l: Double, c: Double, h: Double): Int {
        if (inGamut(l, c, h)) return pack(l, c, h)
        var lo = 0.0
        var hi = c
        repeat(24) {
            val mid = (lo + hi) / 2
            if (inGamut(l, mid, h)) lo = mid else hi = mid
        }
        return pack(l, lo, h)
    }

    /** Signed shortest rotation from [from] to [to], in degrees. */
    fun hueDelta(from: Double, to: Double): Double = ((to - from + 540) % 360) - 180

    private fun linear(c: Double): Double = if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

    private fun gamma(c: Double): Double = if (c <= 0.0031308) 12.92 * c else 1.055 * c.pow(1 / 2.4) - 0.055

    private fun linearRgb(l: Double, c: Double, h: Double): DoubleArray {
        val rad = Math.toRadians(h)
        val a = c * cos(rad)
        val b = c * sin(rad)
        val l1 = (l + 0.3963377774 * a + 0.2158037573 * b).pow(3)
        val m1 = (l - 0.1055613458 * a - 0.0638541728 * b).pow(3)
        val s1 = (l - 0.0894841775 * a - 1.2914855480 * b).pow(3)
        return doubleArrayOf(
            4.0767416621 * l1 - 3.3077115913 * m1 + 0.2309699292 * s1,
            -1.2684380046 * l1 + 2.6097574011 * m1 - 0.3413193965 * s1,
            -0.0041960863 * l1 - 0.7034186147 * m1 + 1.7076147010 * s1,
        )
    }

    private fun inGamut(l: Double, c: Double, h: Double): Boolean =
        linearRgb(l, c, h).all { it >= -EPSILON && it <= 1 + EPSILON }

    private fun pack(l: Double, c: Double, h: Double): Int {
        val rgb = linearRgb(l, c, h).map { (gamma(it.coerceIn(0.0, 1.0)) * 255 + 0.5).toInt().coerceIn(0, 255) }
        return (0xFF shl 24) or (rgb[0] shl 16) or (rgb[1] shl 8) or rgb[2]
    }

    private const val EPSILON = 1e-7

    /** True when two hues are within [degrees] of each other. */
    fun hueNear(a: Double, b: Double, degrees: Double): Boolean = abs(hueDelta(a, b)) <= degrees
}

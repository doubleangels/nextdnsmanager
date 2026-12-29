package com.doubleangels.nextdnsmanagement.design

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.doubleangels.nextdnsmanagement.R

/**
 * Google Sans Flex for the interface. Scripts it lacks, such as Japanese and Chinese,
 * fall back to the system font glyph by glyph.
 */
val AppSans = FontFamily(
    Font(R.font.google_sans_flex_regular, FontWeight.Normal),
    Font(R.font.google_sans_flex_medium, FontWeight.Medium),
    Font(R.font.google_sans_flex_semibold, FontWeight.SemiBold),
    Font(R.font.google_sans_flex_bold, FontWeight.Bold),
)

/** JetBrains Mono for domains, addresses, IDs and keys: monospaced, with a slashed zero. */
val AppMono = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
)

/**
 * The design spec's type scale. Hero numbers are 32sp SemiBold with even-width digits, so
 * live counters do not shift sideways; titles are Medium; card and section anchors are
 * 15sp SemiBold; metadata is 12.5sp with even-width digits; chips and pills are 12sp Medium.
 */
fun appTypography(): Typography {
    val base = Typography()
    fun TextStyle.set(size: TextUnit, line: TextUnit, weight: FontWeight, tracking: Double? = null, features: String? = null) = copy(
        fontFamily = AppSans,
        fontSize = size,
        lineHeight = line,
        fontWeight = weight,
        letterSpacing = tracking?.em ?: letterSpacing,
        fontFeatureSettings = features ?: fontFeatureSettings,
    )
    fun TextStyle.sans() = copy(fontFamily = AppSans)
    val tnum = "tnum"
    return base.copy(
        displayLarge = base.displayLarge.set(57.sp, 64.sp, FontWeight.SemiBold, -0.02, tnum),
        displayMedium = base.displayMedium.set(45.sp, 52.sp, FontWeight.SemiBold, -0.015, tnum),
        displaySmall = base.displaySmall.set(32.sp, 38.sp, FontWeight.SemiBold, -0.01, tnum),
        headlineLarge = base.headlineLarge.set(30.sp, 36.sp, FontWeight.SemiBold, -0.01, tnum),
        headlineMedium = base.headlineMedium.set(26.sp, 32.sp, FontWeight.Medium, -0.005),
        headlineSmall = base.headlineSmall.set(22.sp, 28.sp, FontWeight.Medium),
        titleLarge = base.titleLarge.set(20.sp, 26.sp, FontWeight.Medium),
        titleMedium = base.titleMedium.set(15.sp, 20.sp, FontWeight.SemiBold, 0.0),
        titleSmall = base.titleSmall.set(14.sp, 20.sp, FontWeight.SemiBold, 0.005),
        bodyLarge = base.bodyLarge.set(16.sp, 22.sp, FontWeight.Normal),
        bodyMedium = base.bodyMedium.set(14.sp, 20.sp, FontWeight.Normal),
        bodySmall = base.bodySmall.set(12.5.sp, 17.sp, FontWeight.Normal, features = tnum),
        labelLarge = base.labelLarge.set(14.sp, 20.sp, FontWeight.Medium),
        labelMedium = base.labelMedium.set(12.sp, 16.sp, FontWeight.Medium, 0.0167),
        labelSmall = base.labelSmall.sans(),
        // Emphasized styles carry a screen's key numbers and headings: one step heavier.
        displayLargeEmphasized = base.displayLarge.set(57.sp, 64.sp, FontWeight.Bold, -0.02, tnum),
        displayMediumEmphasized = base.displayMedium.set(45.sp, 52.sp, FontWeight.Bold, -0.015, tnum),
        displaySmallEmphasized = base.displaySmall.set(32.sp, 38.sp, FontWeight.Bold, -0.01, tnum),
        headlineLargeEmphasized = base.headlineLarge.set(32.sp, 38.sp, FontWeight.SemiBold, -0.01, tnum),
        headlineMediumEmphasized = base.headlineMedium.set(26.sp, 32.sp, FontWeight.SemiBold, -0.005, tnum),
        headlineSmallEmphasized = base.headlineSmall.set(22.sp, 28.sp, FontWeight.SemiBold),
        titleLargeEmphasized = base.titleLarge.set(20.sp, 26.sp, FontWeight.SemiBold),
        titleMediumEmphasized = base.titleMedium.set(15.sp, 20.sp, FontWeight.Bold, 0.0),
        titleSmallEmphasized = base.titleSmall.set(14.sp, 20.sp, FontWeight.Bold),
        labelLargeEmphasized = base.labelLarge.set(14.sp, 20.sp, FontWeight.SemiBold),
        labelMediumEmphasized = base.labelMedium.set(12.sp, 16.sp, FontWeight.SemiBold, 0.0167),
        labelSmallEmphasized = base.labelSmall.copy(fontFamily = AppSans, fontWeight = FontWeight.SemiBold),
        bodyLargeEmphasized = base.bodyLarge.set(16.sp, 22.sp, FontWeight.Medium),
        bodyMediumEmphasized = base.bodyMedium.set(14.sp, 20.sp, FontWeight.Medium),
        bodySmallEmphasized = base.bodySmall.set(12.5.sp, 17.sp, FontWeight.Medium, features = tnum),
    )
}

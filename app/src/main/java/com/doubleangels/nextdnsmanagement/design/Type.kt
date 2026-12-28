package com.doubleangels.nextdnsmanagement.design

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em

/**
 * The system font (Roboto Flex or the device maker's font) for every style, so the app
 * reads like the rest of the phone and covers every script. Headings and numbers get
 * heavier weights and slightly tighter tracking.
 */
fun appTypography(): Typography {
    val base = Typography()
    fun TextStyle.brand(weight: FontWeight, tracking: Double? = null) =
        copy(fontWeight = weight, letterSpacing = tracking?.em ?: letterSpacing)
    // Big numbers use even-width digits, so live counters do not shift sideways.
    fun TextStyle.figures(weight: FontWeight, tracking: Double) = brand(weight, tracking).copy(fontFeatureSettings = "tnum")
    return base.copy(
        displayLarge = base.displayLarge.figures(FontWeight.ExtraBold, -0.02),
        displayMedium = base.displayMedium.figures(FontWeight.ExtraBold, -0.02),
        displaySmall = base.displaySmall.figures(FontWeight.Bold, -0.015),
        headlineLarge = base.headlineLarge.figures(FontWeight.Bold, -0.01),
        headlineMedium = base.headlineMedium.figures(FontWeight.Bold, -0.01),
        headlineSmall = base.headlineSmall.brand(FontWeight.Bold),
        titleLarge = base.titleLarge.brand(FontWeight.Bold),
        titleMedium = base.titleMedium.brand(FontWeight.SemiBold, 0.0),
        titleSmall = base.titleSmall.brand(FontWeight.Bold, 0.005),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        labelMedium = base.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        // Emphasized styles, used for the numbers and headings that carry a screen.
        displayLargeEmphasized = base.displayLarge.figures(FontWeight.ExtraBold, -0.025),
        displayMediumEmphasized = base.displayMedium.figures(FontWeight.ExtraBold, -0.025),
        displaySmallEmphasized = base.displaySmall.figures(FontWeight.ExtraBold, -0.02),
        headlineLargeEmphasized = base.headlineLarge.figures(FontWeight.ExtraBold, -0.015),
        headlineMediumEmphasized = base.headlineMedium.figures(FontWeight.ExtraBold, -0.015),
        headlineSmallEmphasized = base.headlineSmall.brand(FontWeight.ExtraBold, -0.01),
        titleLargeEmphasized = base.titleLarge.brand(FontWeight.ExtraBold),
        titleMediumEmphasized = base.titleMedium.brand(FontWeight.Bold, 0.0),
        titleSmallEmphasized = base.titleSmall.brand(FontWeight.ExtraBold),
        labelLargeEmphasized = base.labelLarge.copy(fontWeight = FontWeight.Bold),
        labelMediumEmphasized = base.labelMedium.copy(fontWeight = FontWeight.Bold),
        labelSmallEmphasized = base.labelSmall.copy(fontWeight = FontWeight.Bold),
        bodyLargeEmphasized = base.bodyLarge.copy(fontWeight = FontWeight.Medium),
        bodyMediumEmphasized = base.bodyMedium.copy(fontWeight = FontWeight.Medium),
        bodySmallEmphasized = base.bodySmall.copy(fontWeight = FontWeight.Medium),
    )
}

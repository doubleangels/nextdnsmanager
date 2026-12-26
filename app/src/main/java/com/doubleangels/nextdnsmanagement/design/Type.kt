package com.doubleangels.nextdnsmanagement.design

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import com.doubleangels.nextdnsmanagement.R

/**
 * Plus Jakarta Sans (SIL OFL 1.1, licence in assets/licenses) for display, headline and title
 * styles: a rounder, warmer voice for the app. Body and label text stay on the system font,
 * which reads best at small sizes and covers every script. Glyphs the font lacks (Japanese,
 * Chinese) fall back to the system font per character.
 */
private fun jakarta(weight: Int) = Font(
    R.font.plus_jakarta_sans,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val BrandFont: FontFamily = FontFamily(jakarta(400), jakarta(500), jakarta(600), jakarta(700), jakarta(800))

/** The Material type scale with the brand font and tighter, heavier headings. */
fun appTypography(): Typography {
    val base = Typography()
    fun TextStyle.brand(weight: FontWeight, tracking: Double? = null) =
        copy(fontFamily = BrandFont, fontWeight = weight, letterSpacing = tracking?.em ?: letterSpacing)
    return base.copy(
        displayLarge = base.displayLarge.brand(FontWeight.ExtraBold, -0.02),
        displayMedium = base.displayMedium.brand(FontWeight.ExtraBold, -0.02),
        displaySmall = base.displaySmall.brand(FontWeight.Bold, -0.015),
        headlineLarge = base.headlineLarge.brand(FontWeight.Bold, -0.01),
        headlineMedium = base.headlineMedium.brand(FontWeight.Bold, -0.01),
        headlineSmall = base.headlineSmall.brand(FontWeight.Bold),
        titleLarge = base.titleLarge.brand(FontWeight.Bold),
        titleMedium = base.titleMedium.brand(FontWeight.SemiBold, 0.0),
        titleSmall = base.titleSmall.brand(FontWeight.Bold, 0.005),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        labelMedium = base.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        // Emphasized styles, used for the numbers and headings that carry a screen.
        displayLargeEmphasized = base.displayLarge.brand(FontWeight.ExtraBold, -0.025),
        displayMediumEmphasized = base.displayMedium.brand(FontWeight.ExtraBold, -0.025),
        displaySmallEmphasized = base.displaySmall.brand(FontWeight.ExtraBold, -0.02),
        headlineLargeEmphasized = base.headlineLarge.brand(FontWeight.ExtraBold, -0.015),
        headlineMediumEmphasized = base.headlineMedium.brand(FontWeight.ExtraBold, -0.015),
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

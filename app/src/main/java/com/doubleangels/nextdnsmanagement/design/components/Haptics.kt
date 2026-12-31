package com.doubleangels.nextdnsmanagement.design.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * The app's haptic vocabulary: confirm a rule change, refuse a failure, tick a copy,
 * snap at a swipe's commit point. Each follows the system's touch feedback setting.
 */
@Immutable
class Haptics internal constructor(private val view: View) {
    /** A Block, Allow or switch took effect. */
    fun confirm() = view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)

    /** An error, an invalid domain or a refused key. */
    fun reject() = view.performHapticFeedback(HapticFeedbackConstants.REJECT)

    /** Something was copied. */
    fun tick() = view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)

    /** A scrub crossed into the next chart bucket. Android 13 gets a lighter clock tick. */
    fun segment() = view.performHapticFeedback(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK,
    )

    /** A long press opened a menu. */
    fun longPress() = view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)

    /** A swipe crossed the point where letting go acts. Android 13 has no such constant, so it gets a click. */
    fun threshold() = view.performHapticFeedback(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE else HapticFeedbackConstants.CONTEXT_CLICK,
    )
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}

/** The copy tick, for code that holds a [View] rather than [Haptics]. */
fun View.copyTick() = performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)

package com.doubleangels.nextdnsmanagement.design.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import com.doubleangels.nextdnsmanagement.design.AppTheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The rule a jump from a query or a domain should point out: a blocklist or native
 * tracking ID, or a domain whose list entry should light up. The screen that holds it
 * scrolls it into view and pulses it twice, then clears it.
 */
object Highlight {
    val target = MutableStateFlow<String?>(null)

    /** The highlight key a log reason points at, or null when its section has no row for it. */
    fun keyOf(reasonId: String, domain: String?): String? {
        val id = reasonId.lowercase()
        return when {
            id == "denylist" || id == "allowlist" -> domain
            ':' in id -> id.substringAfter(':')
            else -> null
        }
    }

    /** True when [key], a row's ID or list entry, is what [target] points at: the same, or a parent domain of it. */
    fun matches(key: String, target: String?): Boolean {
        if (target == null) return false
        val k = key.lowercase().removePrefix("*.")
        val t = target.lowercase()
        return t == k || t.endsWith(".$k")
    }
}

/**
 * Wraps a row that a jump may point at. When [Highlight.target] names it, the row comes into
 * view and pulses twice in the primary colour. With animations off, it shows once and fades.
 */
@Composable
fun HighlightBox(key: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val target by Highlight.target.collectAsStateWithLifecycle()
    val hit = Highlight.matches(key, target)
    val pulse = remember { Animatable(0f) }
    val requester = remember { BringIntoViewRequester() }
    val color = MaterialTheme.colorScheme.primary
    val reduced = AppTheme.reducedMotion
    LaunchedEffect(hit) {
        if (!hit) return@LaunchedEffect
        requester.bringIntoView()
        repeat(if (reduced) 1 else 2) {
            pulse.animateTo(1f, tween(320))
            pulse.animateTo(0f, tween(480))
        }
        Highlight.target.value = null
    }
    Box(
        modifier
            .bringIntoViewRequester(requester)
            .drawWithContent {
                drawContent()
                if (pulse.value > 0f) drawRect(color.copy(alpha = 0.24f * pulse.value))
            },
    ) { content() }
}

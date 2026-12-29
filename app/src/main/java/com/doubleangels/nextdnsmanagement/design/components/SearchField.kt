package com.doubleangels.nextdnsmanagement.design.components

import kotlinx.coroutines.flow.drop
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.doubleangels.nextdnsmanagement.R

/**
 * A docked search bar: a full pill on the container colour, with a search icon and a
 * clear button once there is text. It never takes focus by itself.
 */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    inputTransformation: InputTransformation? = null,
) {
    val focus = LocalFocusManager.current
    // The field owns its text state, so typing never races the screen's copy. A change
    // from the screen, such as a saved filter, is written back into it.
    val state = rememberTextFieldState(value)
    val latest by rememberUpdatedState(onValueChange)
    LaunchedEffect(value) {
        if (state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(value)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.drop(1).collect { if (it != value) latest(it) }
    }
    TextField(
        state = state,
        inputTransformation = inputTransformation,
        placeholder = { Text(placeholder, maxLines = 1) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = {
            if (state.text.isNotEmpty()) {
                IconButton(onClick = { state.clearText() }) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.hub_search_clear))
                }
            }
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = { focus.clearFocus() },
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
    )
}

/**
 * Turns a pasted link into its hostname as it lands in the field, so `https://foo.bar/path`
 * reads `foo.bar`. Typed text, which has no scheme, passes untouched.
 */
object PastedUrlToHost : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val text = toString()
        val host = hostOfPastedUrl(text)
        if (host != text) replace(0, length, host)
    }
}

/**
 * The hostname of a pasted link, such as `foo.bar` from `https://user@foo.bar:8443/a?b`.
 * Anything that is not a link comes back as typed.
 */
fun hostOfPastedUrl(text: String): String {
    val scheme = text.indexOf("://")
    if (scheme < 0) return text
    val rest = text.substring(scheme + 3)
    val authority = rest.substringBefore('/').substringBefore('?').substringBefore('#')
    return authority.substringAfterLast('@').substringBefore(':').ifEmpty { text }
}

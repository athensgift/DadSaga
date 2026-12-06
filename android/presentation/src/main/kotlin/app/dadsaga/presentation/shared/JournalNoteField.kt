package app.dadsaga.presentation.shared

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.style
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter

private const val NOTE_MIN_LINES = 2
private const val NOTE_MAX_LINES = 6

/**
 * The dad's own words on an entry (ADR-0103 §9): several lines, Return a new line, "Hide keyboard" while it is
 * focused. Never offered to autofill (ADR-0097 §7). Each change goes to [JournalActions.noteChanged].
 *
 * While it is focused, the whole field is brought above the keyboard each time the keyboard moves, not only the
 * cursor's line, which is all a text field brings into view by itself.
 *
 * @param fill its ground, unlike the sheet's: the quest sheet's background, the boss sheet's surface.
 * @param placeholder its prompt while empty; a first's page says the note is optional (ADR-0104 §2).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun JournalNoteField(
    note: String,
    actions: JournalActions,
    fill: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    placeholder: LocalizedText = Strings.whatToRemember,
) {
    // Not saveable: the unsaved note stays in memory, and the view model carries it over a rotation (ADR-0103, Risks).
    val state = remember { TextFieldState(note) }
    val currentActions by rememberUpdatedState(actions)
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { currentActions.noteChanged(it) }
    }
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val wholeField = remember { BringIntoViewRequester() }
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    LaunchedEffect(focused) {
        if (focused) {
            // Read outside the composition: the keyboard's slide doesn't redraw the field on every frame.
            snapshotFlow { ime.getBottom(density) }.filter { it > 0 }.collectLatest { wholeField.bringIntoView() }
        }
    }
    TextField(
        state = state,
        modifier =
            modifier
                .fillMaxWidth()
                .withoutAutofillMenuItem()
                .bringIntoViewRequester(wholeField)
                .onFocusChanged { focused = it.isFocused },
        readOnly = !enabled,
        textStyle = DSFont.body.style,
        placeholder = { Text(placeholder.text()) },
        trailingIcon =
            if (focused) {
                {
                    IconButton(onClick = { focus.clearFocus() }) {
                        Icon(
                            painterResource(R.drawable.symbol_keyboard_hide),
                            contentDescription = Strings.hideKeyboard.text(),
                        )
                    }
                }
            } else {
                null
            },
        inputTransformation = NotForAutofill,
        lineLimits =
            TextFieldLineLimits.MultiLine(
                minHeightInLines = NOTE_MIN_LINES,
                maxHeightInLines = NOTE_MAX_LINES,
            ),
        shape = DSShape.card,
        colors =
            TextFieldDefaults.colors(
                focusedContainerColor = fill,
                unfocusedContainerColor = fill,
                disabledContainerColor = fill,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
                focusedTextColor = DSColor.textPrimary,
                unfocusedTextColor = DSColor.textPrimary,
            ),
    )
}

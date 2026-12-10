@file:OptIn(ExperimentalMaterial3Api::class)

package app.dadsaga.presentation.shared

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.localization.Strings
import java.util.concurrent.atomic.AtomicBoolean

/**
 * A sheet that hides with its animation once [shown] goes `null`, then leaves the composition: [content] gets the
 * value last shown, whether it is still open, and what to call once it is gone. A new [identity] is a new sheet.
 */
@Composable
internal fun <T : Any> HidingSheet(
    shown: T?,
    identity: (T) -> Any,
    content: @Composable (drawn: T, isOpen: Boolean, onGone: () -> Unit) -> Unit,
) {
    // The value last shown, drawn while it hides after the view model closed it.
    var last by remember { mutableStateOf<T?>(null) }
    LaunchedEffect(shown) { if (shown != null) last = shown }
    val drawn = shown ?: last ?: return
    key(identity(drawn)) { content(drawn, shown != null) { last = null } }
}

/**
 * "Discard the changes you just made?" while it shows (ADR-0103 §10): Discard closes (or goes back), Keep editing, Back
 * or a tap outside keep the sheet. Save only where the entry is recorded already, so saving records nothing
 * (ADR-0104 §8, ADR-0105 §5); `null` [onSave] offers none. Save can't be tapped while a photo loads ([canSave]).
 */
internal class DiscardQuestion(
    val onDiscard: () -> Unit,
    val onKeepEditing: () -> Unit,
    val onSave: (() -> Unit)? = null,
    val canSave: Boolean = false,
)

/**
 * The sheet home's cards and the timeline's editor open in (ADR-0099 §5, ADR-0105 §4): a Material modal bottom sheet,
 * full height. While it saves ([isSaving]) nothing closes it: not a swipe, Back, the scrim nor its own close button.
 * With unsaved work ([hasUnsavedChanges]) each of those asks first, through [onDismiss] (ADR-0103 §10).
 *
 * @param isOpen `false` while it hides after the view model closed it: nothing vetoes that.
 * @param onDismiss a way out: the view model closes the sheet, or asks first.
 * @param onBack Back's own action, which the scrim and a swipe don't take (a new first's page goes back to the grid,
 *   ADR-0104 §8); `null` for Back as the other ways out.
 * @param viewer the photos [content] asked to open, for the sheet's one viewer (ADR-0103 §12).
 * @param question the unsaved-changes question, while it shows.
 * @param content the sheet's body, given how to open the viewer.
 */
@Suppress("LongParameterList") // The sheet's state, its ways out, its viewer, its question and its body.
@Composable
internal fun GuardedSheet(
    isOpen: Boolean,
    isSaving: Boolean,
    hasUnsavedChanges: Boolean,
    onDismiss: () -> Unit,
    onGone: () -> Unit,
    containerColor: Color,
    photos: PhotoLoader,
    viewer: (PhotoViewerRequest) -> PhotoViewerContent,
    question: DiscardQuestion?,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.(onOpen: (PhotoViewerRequest) -> Unit) -> Unit,
) {
    // A closed sheet may close while a save goes on; it is hiding, which nothing should veto.
    val saving = isSaving && isOpen
    val unsaved = isOpen && hasUnsavedChanges
    val back = onBack.takeIf { isOpen }
    val state = rememberGuardedSheetState(saving, unsaved, onDismiss)
    val wasHiding = remember { AtomicBoolean(false) }
    LaunchedEffect(isOpen) {
        if (!isOpen) {
            wasHiding.set(true)
            state.hide()
            onGone()
        } else if (wasHiding.getAndSet(false)) {
            // A link opened the same card again while its sheet was hiding (ADR-0113 §5).
            state.show()
        }
    }
    var viewing by rememberPhotoViewerRequest()
    ModalBottomSheet(
        onDismissRequest = { if (isOpen) onDismiss() else onGone() },
        sheetState = state,
        sheetGesturesEnabled = !saving,
        containerColor = containerColor,
        properties =
            ModalBottomSheetProperties(
                // With unsaved work Back is the sheet's own handler below, not a predictive close the veto would
                // leave half drawn (Material 3 1.5.0 doesn't animate a vetoed Back gesture back).
                shouldDismissOnBackPress = !saving && !unsaved && back == null,
                shouldDismissOnClickOutside = !saving,
            ),
        // The drag handle already sits below the status bar at full height: the content takes no top inset again.
        contentWindowInsets = {
            WindowInsets.safeDrawing.only(
                WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
            )
        },
    ) {
        // Back where the sheet's own dismissal doesn't take it; while it saves Back does nothing.
        BackHandler(enabled = unsaved && !saving && back == null, onBack = onDismiss)
        BackHandler(enabled = back != null && !saving) { back?.invoke() }
        content { viewing = it }
    }
    // A link closes the sheet under an open photo: the viewer goes with it.
    viewing?.takeIf { isOpen }?.let { request ->
        PhotoViewer(viewer(request), photos, onClose = { viewing = null })
    }
    if (isOpen) question?.let { DiscardChangesDialog(it) }
}

/**
 * The sheet's state, which says no to Hidden while it saves, and asks (the question) when something would be lost.
 * Material 3 1.5.0 asks this before every way the dad closes the sheet: a swipe's settle, the scrim, the drag handle's
 * action and Back (`hide()` asks it too). So the veto is where the question starts (ADR-0103, D8).
 */
@Composable
private fun rememberGuardedSheetState(
    saving: Boolean,
    unsaved: Boolean,
    onDismiss: () -> Unit,
): SheetState {
    val savingNow by rememberUpdatedState(saving)
    val unsavedNow by rememberUpdatedState(unsaved)
    val dismiss by rememberUpdatedState(onDismiss)
    return rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        confirmValueChange = { target ->
            val vetoed = target == SheetValue.Hidden && (savingNow || unsavedNow)
            if (vetoed && !savingNow) dismiss()
            !vetoed
        },
    )
}

@Composable
internal fun DiscardChangesDialog(question: DiscardQuestion) {
    AlertDialog(
        onDismissRequest = question.onKeepEditing,
        title = { Text(Strings.discardChangesQuestion.text()) },
        confirmButton = {
            Row {
                TextButton(onClick = question.onDiscard) { Text(Strings.discard.text()) }
                question.onSave?.let { save ->
                    TextButton(
                        onClick = {
                            question.onKeepEditing()
                            save()
                        },
                        enabled = question.canSave,
                    ) { Text(Strings.save.text()) }
                }
            }
        },
        dismissButton = { TextButton(onClick = question.onKeepEditing) { Text(Strings.keepEditing.text()) } },
    )
}

/**
 * A sheet's top row: its one way out at the start (iOS's `Button(role: .close)` in the cancellation place, or a back
 * arrow), then the inline title as a heading when it has one. It waits while the sheet saves.
 */
@Composable
internal fun SheetTopRow(
    @DrawableRes icon: Int,
    label: String,
    title: String?,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = DSSpacing.s.dp),
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClick, enabled = enabled) {
            Icon(painterResource(icon), contentDescription = label)
        }
        title?.let {
            Text(
                it,
                Modifier.weight(1f).semantics { heading() },
                style = DSFont.headline.style,
                color = DSColor.textPrimary,
            )
        }
    }
}

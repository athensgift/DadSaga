package app.dadsaga.presentation.shared

import androidx.compose.foundation.text.contextmenu.data.TextContextMenuKeys
import androidx.compose.foundation.text.contextmenu.modifier.filterTextContextMenuComponents
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentDataType
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDataType
import androidx.compose.ui.semantics.semantics

/*
 * Keeping the family out of autofill (ADR-0097 §7, §14). Compose marks every text field as text for autofill, with or
 * without a `contentType`, and every toggleable as a toggle, and tells the phone's autofill service when one gets
 * focus: that starts a fill request, which carries every such node on the screen with its value, the children's names
 * among them. A node marked as no data starts none, and a field's menu offers no "Autofill". The Android client has
 * no field a service should fill, so each of its fields and toggles is marked.
 */

/**
 * A text field's input transformation that leaves the text as typed and marks the field as no data for autofill. Its
 * semantics are applied after the field's own, so its mark is the one that stays.
 */
internal object NotForAutofill : InputTransformation {
    override fun TextFieldBuffer.transformInput() = Unit

    override fun SemanticsPropertyReceiver.applySemantics() {
        contentDataType = ContentDataType.None
    }
}

/**
 * Leaves out the text field's own "Autofill" menu item, which asks the service to fill whatever the mark says: the
 * request would carry every field on the screen with its text.
 */
internal fun Modifier.withoutAutofillMenuItem(): Modifier =
    filterTextContextMenuComponents { it.key != TextContextMenuKeys.AutofillKey }

/**
 * Marks this node as no data for autofill. Before `toggleable` in the chain: a node's semantics are applied from the
 * last modifier to the first, so the first one's mark is the one that stays.
 */
internal fun Modifier.notForAutofill(): Modifier = semantics { contentDataType = ContentDataType.None }

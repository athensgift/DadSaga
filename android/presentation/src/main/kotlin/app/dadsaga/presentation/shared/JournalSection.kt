package app.dadsaga.presentation.shared

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.IconLabel
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R

/**
 * A sheet's note and photos (ADR-0103 §9), iOS's `JournalSection`: folded to one "Note or photos (optional)" button
 * until the dad opens it, nothing asked for (ADR-0006). It starts open when the draft has something, so a rotation or
 * the camera's return keeps it open. Everything in it waits while the sheet saves.
 *
 * @param entry the card's title, in each photo's label.
 * @param fill the note's ground, unlike the sheet's.
 * @param onOpen a photo tapped: the sheet's viewer opens at it.
 */
@Composable
internal fun JournalSection(
    journal: JournalDraft,
    entry: LocalizedText,
    loader: PhotoLoader,
    actions: JournalActions,
    fill: Color,
    enabled: Boolean,
    onOpen: (PhotoViewerRequest) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isOpen by rememberSaveable { mutableStateOf(journal.hasUnsavedChanges) }
    Column(modifier.fillMaxWidth()) {
        if (!isOpen) {
            FilledTonalButton(onClick = { isOpen = true }, Modifier.fillMaxWidth(), enabled = enabled) {
                IconLabel(
                    Strings.noteOrPhotosOptional.text(),
                    painterResource(R.drawable.symbol_edit_square),
                    LocalContentColor.current,
                    font = DSFont.body,
                )
            }
        }
        AnimatedVisibility(isOpen) {
            Column(verticalArrangement = Arrangement.spacedBy(DSSpacing.m.dp)) {
                JournalNoteField(journal.note, actions, fill, enabled)
                JournalPhotosField(journal, entry, loader, actions, enabled, onOpen)
            }
        }
    }
}

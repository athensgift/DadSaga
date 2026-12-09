package app.dadsaga.presentation.family

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.AdaptiveStack
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.text

/**
 * The children removed from the family, by name only: no figure, date or count (iOS's `RemovedChildrenCard`, ADR-0065
 * §4, ADR-0108 §8). Each can be brought back while the family has room, or deleted for good after a calm question.
 */
@Composable
internal fun RemovedChildrenCard(
    form: FamilyForm,
    actions: FamilyActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(DSShape.card)
            .background(DSColor.surface)
            .padding(DSSpacing.m.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
    ) {
        Text(
            Strings.removedFromTheFamily.text(),
            Modifier.semantics { heading() },
            style = DSFont.headline.style,
            color = DSColor.textPrimary,
        )
        Text(Strings.removedChildKept.text(), style = DSFont.caption.style, color = DSColor.textSecondary)
        form.removed.forEach { row ->
            HorizontalDivider()
            RemovedChild(row, form, actions)
        }
        if (form.isFamilyFull) {
            Text(Strings.familyFull.text(), style = DSFont.caption.style, color = DSColor.textSecondary)
        }
    }
}

/**
 * One removed child: the name, then "Bring back" (gone while the family is full) and "Delete for good", side by side
 * or, at the accessibility text sizes, stacked. TalkBack hears each named for the child.
 */
@Composable
private fun RemovedChild(
    row: RemovedChildRow,
    form: FamilyForm,
    actions: FamilyActions,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp)) {
        Text(row.name, style = DSFont.headline.style, color = DSColor.textPrimary)
        val bringBackLabel = row.bringBackLabel.text()
        val deleteLabel = row.deleteLabel.text()
        AdaptiveStack(DSSpacing.s.dp) {
            if (!form.isFamilyFull) {
                FilledTonalButton(
                    onClick = { actions.bringBack(row.id) },
                    modifier = Modifier.semantics { contentDescription = bringBackLabel },
                    enabled = form.canBringBack,
                ) { Text(Strings.bringBack.text()) }
            }
            FilledTonalButton(
                onClick = { actions.requestDeletion(row.id) },
                modifier = Modifier.semantics { contentDescription = deleteLabel },
                enabled = !form.isSaving,
            ) { Text(Strings.deleteForGood.text(), color = MaterialTheme.colorScheme.error) }
        }
    }
}

/** "Delete … for good?", naming the child and nothing else: no count of what goes (ADR-0065 §4, ADR-0006). */
@Composable
internal fun DeletionDialog(
    prompt: DeletionPrompt,
    actions: FamilyActions,
) {
    AlertDialog(
        onDismissRequest = actions::cancelDeletion,
        title = { Text(prompt.title.text()) },
        text = { Text(prompt.message.text()) },
        confirmButton = {
            TextButton(onClick = { actions.confirmDeletion(prompt.id) }) {
                Text(Strings.deleteForGood.text(), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = actions::cancelDeletion) { Text(Strings.cancel.text()) } },
    )
}

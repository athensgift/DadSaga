package app.dadsaga.presentation.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.localization.Strings

/**
 * A child's look on their card in "My family", iOS's `ChildLookEditor`: a row closed at first, with the child as drawn
 * now, which TalkBack skips, and a menu for each part of the look under it (ADR-0131 §8). Closed, it is only its name:
 * nothing points to it. Whether it is open is kept across a recreation, with its child: the card is keyed by the id.
 */
@Composable
internal fun ChildLookEditor(
    section: ChildLookSection,
    child: ChildCardState,
    onSelect: (part: String, option: String) -> Unit,
) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    Column {
        DisclosureHeader(Strings.look, isOpen, { isOpen = it }, DSFont.body)
        // The page's column animates its size.
        if (isOpen) {
            Box(
                Modifier.fillMaxWidth().padding(vertical = DSSpacing.s.dp),
                contentAlignment = Alignment.Center,
            ) {
                CompanionFigure(child.companion, child.gender, child.skin, child.features, FIGURE_SIZE.dp)
            }
            LookMenuRows(section.rows, onSelect)
        }
    }
}

/** iOS's 120 pt. */
private const val FIGURE_SIZE = 120

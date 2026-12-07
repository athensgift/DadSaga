package app.dadsaga.presentation.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dadsaga.application.HomeOverview
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.localization.LocalizedText
import java.util.UUID

/** A child's segment in the picker. */
data class ChildTab(
    val id: UUID,
    val name: LocalizedText,
)

/** Who home and the map are about, read from one overview: the same picker on both (ADR-0106 §2). */
object ChildChoiceMaker {
    /** One tab per child, or none for a single child, whom no picker is shown for. */
    fun tabs(overview: HomeOverview): List<ChildTab> {
        val children = overview.profile.children
        return if (children.size > 1) children.map { ChildTab(it.id, LocalizedText.Verbatim(it.name)) } else emptyList()
    }

    /** "Νίκος · 10 μηνών": the child's name and age. */
    fun line(overview: HomeOverview): LocalizedText =
        LocalizedText.Joined(
            listOf(LocalizedText.Verbatim(overview.child.name), SagaTexts.age(overview.adventure.age)),
        )
}

/** Whose world and quests show: one segment per child, the name on one line, then the chosen child's name and age. */
@Composable
fun ChildPicker(
    tabs: List<ChildTab>,
    selectedID: UUID,
    selectedLine: LocalizedText?,
    onSelect: (UUID) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.padding(bottom = DSSpacing.s.dp * 2),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
    ) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { index, tab ->
                SegmentedButton(
                    selected = tab.id == selectedID,
                    onClick = { onSelect(tab.id) },
                    shape = SegmentedButtonDefaults.itemShape(index, tabs.size),
                    // No check mark: the selection's fill says it, and the names keep the room.
                    icon = {},
                    label = { Text(tab.name.text(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }
        selectedLine?.let {
            Text(it.text(), style = DSFont.subheadline.style, color = DSColor.textSecondary)
        }
    }
}

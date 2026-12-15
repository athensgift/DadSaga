package app.dadsaga.presentation.shared

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The parts of a look, one menu under the other: the dad's on "Your hero", a child's on "My family". */
@Composable
internal fun LookMenuRows(
    rows: List<LookRow>,
    onSelect: (part: String, option: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        rows.forEachIndexed { index, row ->
            if (index > 0) RowDivider()
            MenuRow(
                title = row.title,
                options = row.options,
                selectedID = row.selectedID,
                onSelect = { option -> onSelect(row.part, option) },
            )
        }
    }
}

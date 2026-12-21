package app.dadsaga.presentation.shared

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.dadsaga.localization.Strings
import java.time.LocalDate

/**
 * "When did it happen?" on a quest's or a boss's sheet and on the timeline's editor (ADR-0147), iOS's `EntryDateRow`:
 * [day] inside [window], today unless the dad picks another.
 */
@Composable
internal fun EntryDateRow(
    window: EntryDateWindow,
    day: LocalDate,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    DateRow(
        Strings.whenDidItHappen.text(),
        day,
        window.latestDay,
        onPick,
        modifier,
        earliestDay = window.earliestDay,
        enabled = enabled,
    )
}

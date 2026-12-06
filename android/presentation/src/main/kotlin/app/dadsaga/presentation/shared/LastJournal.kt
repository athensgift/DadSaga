package app.dadsaga.presentation.shared

import app.dadsaga.localization.LocalizedText

/**
 * The newest note or photos the dad left on a card with this child, shown again on its sheet (ADR-0103 §9).
 *
 * @property title "Last time (Nov 3) you wrote:" over a note, "Last time (Nov 3)" over photos alone.
 * @property note what he wrote, or `null`.
 * @property photoIDs in his order, the first the cover.
 */
data class LastJournal(
    val title: LocalizedText,
    val note: String?,
    val photoIDs: List<String>,
)

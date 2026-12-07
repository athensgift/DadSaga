package app.dadsaga.presentation.shared

import java.time.LocalDate

/** What a first's page does, on home's sheet and in the timeline's editor alike (ADR-0104 §2, ADR-0105 §4). */
interface MomentPageActions : JournalActions {
    /** A day chosen in a first's date row: it wins over every photo's. */
    fun setMomentDay(day: LocalDate)

    /** Save on a first's page: records a new first with its note and photos, or changes a recorded one. */
    fun saveMoment()

    /** Delete, confirmed, on a recorded first's page: it goes with its note and photos. */
    fun deleteMoment()
}

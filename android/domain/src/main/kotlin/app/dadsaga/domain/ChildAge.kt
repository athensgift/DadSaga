package app.dadsaga.domain

/**
 * A child's age on a day (ADR-0053 §1): before the birth, or the completed Gregorian months since the birth day
 * (ADR-0048 §2). The one age every world, card, period and film is decided by.
 */
sealed interface ChildAge {
    /** The completed months, or `null` before the birth. */
    val months: Int?

    /** Not born yet, or a day before the birth day. */
    data object BeforeBirth : ChildAge {
        override val months: Int? get() = null
    }

    /** Completed months since the birth day; 0 on the birth day itself. */
    data class Months(
        override val months: Int,
    ) : ChildAge
}

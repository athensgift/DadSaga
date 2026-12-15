package app.dadsaga.domain

import java.util.UUID

enum class Gender(
    val rawValue: String,
) {
    BOY("boy"),
    GIRL("girl"),
}

/** Five skin tones, light to deep, the same scale emoji use. Applies to the dad and to every child. */
enum class SkinTone(
    val rawValue: String,
) {
    LIGHT("light"),
    MEDIUM_LIGHT("mediumLight"),
    MEDIUM("medium"),
    MEDIUM_DARK("mediumDark"),
    DARK("dark"),
}

/** One of the dad's companions. */
data class Child(
    /** Stable across edits, so progress recorded with this child stays linked to them. */
    val id: UUID = UUID.randomUUID(),
    val name: String,
    /**
     * The day the child was born, as the dad picked it: not a moment, so it doesn't move with the time zone. `null`
     * while the child is not born yet (ADR-0053 §1): no due date is kept.
     */
    val birthDay: CalendarDay?,
    val gender: Gender = Gender.BOY,
    val skinTone: SkinTone = SkinTone.MEDIUM_LIGHT,
    val look: ChildLook = ChildLook(),
) {
    val isBorn: Boolean get() = birthDay != null

    /**
     * The child's age on [day]: the one age rule for worlds, cards, periods and films (ADR-0048 §2, ADR-0053 §1).
     * Before the birth when there is no birth day or [day] is earlier; otherwise the completed Gregorian months.
     */
    fun age(day: CalendarDay): ChildAge {
        val birthDay = birthDay
        return if (birthDay == null ||
            birthDay > day
        ) {
            ChildAge.BeforeBirth
        } else {
            ChildAge.Months(birthDay.monthsUntil(day))
        }
    }

    /** The day the child turns [months] months old; `null` while not born. */
    fun day(atMonths: Int): CalendarDay? = birthDay?.addingMonths(atMonths)
}

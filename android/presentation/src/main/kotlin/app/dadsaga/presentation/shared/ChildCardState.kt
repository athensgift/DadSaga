package app.dadsaga.presentation.shared

import app.dadsaga.domain.CalendarDay
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.ChildFeatures
import app.dadsaga.heroart.ChildGender
import java.time.LocalDate
import java.util.UUID

/**
 * One child's card in the editor (ADR-0097 §3), shared by onboarding and My family: plain values and `:heroart`'s
 * enums, never Domain types.
 *
 * @property number "Child N", counted from one.
 * @property name the name as the view model last heard it: the screen owns the field's text, and starts it from this.
 * @property birthDay the day shown, or the day the date dialog starts at before birth.
 * @property companion how the child is drawn today.
 */
data class ChildCardState(
    val id: UUID,
    val number: Int,
    val name: String,
    val isBorn: Boolean,
    val birthDay: LocalDate,
    val gender: ChildGender,
    val skin: AvatarSkin,
    val features: ChildFeatures,
    val companion: CompanionStage,
) {
    companion object {
        /** The card of [draft], the [number]th child, on [today]. */
        fun of(
            draft: ChildDraft,
            number: Int,
            today: CalendarDay,
        ): ChildCardState =
            ChildCardState(
                id = draft.id,
                number = number,
                name = draft.name,
                isBorn = draft.isBorn,
                birthDay = draft.birthDay.localDate,
                gender = draft.gender.childGender,
                skin = draft.skinTone.avatarSkin,
                features = draft.look.childFeatures,
                companion = CompanionStage.of(draft.child().age(today)),
            )
    }
}

/** The day as `java.time` has it, for the date dialog and the formats. */
val CalendarDay.localDate: LocalDate get() = LocalDate.of(year, month, day)

/** The day the date dialog gave, which `java.time` always holds. */
val LocalDate.calendarDay: CalendarDay
    get() = checkNotNull(CalendarDay.of(year, monthValue, dayOfMonth)) { "java.time gave no Gregorian day" }

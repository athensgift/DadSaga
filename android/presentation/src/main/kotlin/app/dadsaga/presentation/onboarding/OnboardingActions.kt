package app.dadsaga.presentation.onboarding

import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.ChildGender
import java.time.LocalDate
import java.util.UUID

/**
 * What a child's card does (ADR-0097 §3), the same in onboarding and My family (2.9a). Each names its child by id: a
 * card still drawn while it leaves may report after its child is gone, and that report is dropped.
 */
interface ChildEditorActions {
    fun setName(
        id: UUID,
        name: String,
    )

    /** "Not born yet" moved: [born] is its opposite. */
    fun setBorn(
        id: UUID,
        born: Boolean,
    )

    /** A day after today is ignored. */
    fun pickBirthDay(
        id: UUID,
        day: LocalDate,
    )

    fun setGender(
        id: UUID,
        gender: ChildGender,
    )

    fun setSkinTone(
        id: UUID,
        skin: AvatarSkin,
    )

    /** Never the only child. */
    fun removeChild(id: UUID)
}

/** What onboarding's screen does (ADR-0097 §2), so its device tests pass a recorder. */
interface OnboardingActions : ChildEditorActions {
    /** "Try again", after the catalog failed to load. */
    fun retry()

    /** The screen started again after a stop: today is read again. */
    fun onForeground()

    /** Up to four children. */
    fun addChild()

    fun setHasPartner(hasPartner: Boolean)

    /** Once every child has a name. */
    fun continueToHero()

    /** Back from the hero: the family and the hero are kept. */
    fun backToChildren()

    fun setDadSkin(skin: AvatarSkin)

    fun selectHero(id: String)

    /** "Start the adventure". */
    fun finish()
}

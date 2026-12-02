package app.dadsaga.presentation.onboarding

import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.presentation.shared.ChildEditorActions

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

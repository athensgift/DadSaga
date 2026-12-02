package app.dadsaga.presentation.onboarding

import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.HeroStyle
import app.dadsaga.localization.LocalizedText
import app.dadsaga.presentation.shared.ChildCardState
import java.time.LocalDate

/** Onboarding's two steps: the children, then the hero (ADR-0097 §3). */
enum class OnboardingStep { CHILDREN, HERO }

/** A hero class offered, in the catalog's order. Every one is a look only, and equally strong (ADR-0006). */
data class HeroOption(
    val id: String,
    val title: LocalizedText,
    val tagline: LocalizedText,
    val style: HeroStyle,
)

/**
 * What onboarding shows (ADR-0097 §3): plain values, `:heroart`'s enums and `java.time` days, never Domain types. The
 * fixed labels aren't here: the screen reads them from `Strings` where it draws them.
 */
sealed interface OnboardingViewState {
    /** The catalog is being read: the ground only. */
    data object Loading : OnboardingViewState

    /** The catalog didn't load. */
    data class Failed(
        val message: LocalizedText,
        val retry: LocalizedText,
    ) : OnboardingViewState

    /**
     * The form.
     *
     * @property latestBirthDay today, as last read: the latest day the date dialog offers.
     * @property error why the last save failed, until the next try or another hero.
     */
    data class Loaded(
        val step: OnboardingStep,
        val children: List<ChildCardState>,
        val canAddChild: Boolean,
        val canRemoveChild: Boolean,
        val canContinue: Boolean,
        val hasPartner: Boolean,
        val latestBirthDay: LocalDate,
        val heroes: List<HeroOption>,
        val dadSkin: AvatarSkin,
        val selectedHeroID: String?,
        val isSaving: Boolean,
        val error: LocalizedText?,
    ) : OnboardingViewState {
        val canFinish: Boolean get() = selectedHeroID != null && !isSaving
    }
}

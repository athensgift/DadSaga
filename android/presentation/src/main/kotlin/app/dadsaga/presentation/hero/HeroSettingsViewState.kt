package app.dadsaga.presentation.hero

import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.HeroFeatures
import app.dadsaga.localization.LocalizedText
import app.dadsaga.presentation.onboarding.HeroOption

/** "Your hero" (ADR-0108 §5): reading, failed, or the dad's hero, tone and look, each shown as he changes it. */
sealed interface HeroSettingsViewState {
    data object Loading : HeroSettingsViewState

    /** No profile, or the content failed to load. No "Try again", as iOS: going back and in reads again. */
    data class Failed(
        val message: LocalizedText,
    ) : HeroSettingsViewState

    /**
     * @property heroes every hero class, in the content's order.
     * @property skin the dad's skin tone, which the heroes and the preview are drawn with.
     * @property features the dad's look, which the heroes and the preview are drawn with.
     * @property looks "Your look": one row per part, in the Domain's order.
     * @property error the last save failed and the page went back to what is stored.
     */
    data class Loaded(
        val heroes: List<HeroOption>,
        val selectedHeroID: String,
        val skin: AvatarSkin,
        val features: HeroFeatures,
        val looks: List<LookRow>,
        val error: LocalizedText?,
    ) : HeroSettingsViewState
}

/**
 * One part of the look, iOS's `AppearanceRow`.
 *
 * @property part the part as the content names it: "hair", "hairColor", "beard" or "glasses".
 * @property options the content's names, in the content's order.
 */
data class LookRow(
    val part: String,
    val title: LocalizedText,
    val options: List<LookOption>,
    val selectedID: String,
)

data class LookOption(
    val id: String,
    val title: LocalizedText,
)

/** What "Your hero" does: each change shows and is stored at once (ADR-0044 §2). */
interface HeroSettingsActions {
    fun selectHero(id: String)

    fun setSkinTone(skin: AvatarSkin)

    /** [part] is a [LookRow.part] and [option] one of its options; anything else is ignored. */
    fun selectOption(
        part: String,
        option: String,
    )
}

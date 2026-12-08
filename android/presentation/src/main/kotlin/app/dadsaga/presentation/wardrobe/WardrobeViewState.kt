package app.dadsaga.presentation.wardrobe

import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.HeroFeatures
import app.dadsaga.heroart.HeroItem
import app.dadsaga.heroart.HeroStyle
import app.dadsaga.localization.LocalizedText
import app.dadsaga.presentation.shared.CardSymbol

/** The wardrobe (ADR-0108 §6): reading, failed, or what the hero has and wears. */
sealed interface WardrobeViewState {
    data object Loading : WardrobeViewState

    data class Failed(
        val message: LocalizedText,
    ) : WardrobeViewState

    /** @property error the last save failed, and the slot went back to what is stored. */
    data class Loaded(
        val content: WardrobeContent,
        val error: LocalizedText? = null,
    ) : WardrobeViewState
}

/**
 * The hero as he looks with the current choices, and a slot per skill he has an item for. No XP and nothing locked:
 * nothing hints at what the next title brings (ADR-0055 §8).
 *
 * @property gear what the hero wears with the current choices.
 * @property medals one per boss beaten.
 * @property emptyMessage set while the hero has nothing yet.
 */
data class WardrobeContent(
    val heroStyle: HeroStyle,
    val skin: AvatarSkin,
    val features: HeroFeatures,
    val gear: List<HeroItem>,
    val medals: Int,
    val slots: List<WardrobeSlot>,
    val emptyMessage: LocalizedText?,
)

/**
 * @property id the skill, as the content names it.
 * @property options Automatic, Nothing, then every item the hero has for the slot.
 */
data class WardrobeSlot(
    val id: String,
    val title: LocalizedText,
    val symbol: CardSymbol,
    val options: List<WardrobeOption>,
)

/**
 * @property detail e.g. "The best one", for Automatic.
 * @property item the item's drawing, for real items; `null` for Automatic and Nothing, and for a look not drawn.
 */
data class WardrobeOption(
    val id: String,
    val title: LocalizedText,
    val detail: LocalizedText?,
    val isSelected: Boolean,
    val item: HeroItem?,
)

/** What the wardrobe does. */
interface WardrobeActions {
    /** Wears [option] of [slot]; only an item the hero has can be chosen. */
    fun select(
        slot: String,
        option: String,
    )
}

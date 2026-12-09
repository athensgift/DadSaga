package app.dadsaga.presentation.settings

import app.dadsaga.presentation.family.FamilyViewModel
import app.dadsaga.presentation.hero.HeroSettingsViewModel
import app.dadsaga.presentation.wardrobe.WardrobeViewModel

/**
 * Settings (ADR-0108 §3, §4): the list, or the page pushed from it. The page is a value here, not a navigation
 * library's entry, so the tab keeps it across a tab switch and the Activity's recreation.
 *
 * @property page the page open over the list; `null`, the list.
 */
data class SettingsViewState(
    val page: SettingsPage? = null,
)

/** A page pushed from Settings, held by its own view model. */
sealed interface SettingsPage {
    data class Hero(
        val model: HeroSettingsViewModel,
    ) : SettingsPage

    data class Wardrobe(
        val model: WardrobeViewModel,
    ) : SettingsPage

    data class Family(
        val model: FamilyViewModel,
    ) : SettingsPage
}

/** The rows of "Hero & family", in iOS's order. */
enum class SettingsRow { HERO, WARDROBE, FAMILY }

/** What Settings does. */
interface SettingsActions {
    /** Opens [row]'s page; ignored while a page is open. */
    fun open(row: SettingsRow)

    fun closePage()
}

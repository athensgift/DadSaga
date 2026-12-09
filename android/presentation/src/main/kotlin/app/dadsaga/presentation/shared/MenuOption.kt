package app.dadsaga.presentation.shared

import app.dadsaga.localization.LocalizedText

/** One option of a [MenuRow]: its id and its title, in the language shown. */
data class MenuOption(
    val id: String,
    val title: LocalizedText,
)

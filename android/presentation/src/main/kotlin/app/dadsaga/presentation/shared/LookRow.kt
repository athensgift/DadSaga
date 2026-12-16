package app.dadsaga.presentation.shared

import app.dadsaga.localization.LocalizedText

/**
 * One part of a look, the dad's or a child's, iOS's `AppearanceRow`.
 *
 * @property part the part as the content names it: "hair" is the dad's, "childHair" a child's.
 * @property options the names its menu offers, in the order it shows them.
 */
data class LookRow(
    val part: String,
    val title: LocalizedText,
    val options: List<MenuOption>,
    val selectedID: String,
)

package app.dadsaga.presentation.shared

import app.dadsaga.domain.ChildLook
import app.dadsaga.domain.LookOption
import app.dadsaga.domain.LookPart
import app.dadsaga.heroart.ChildFeatures
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings

/** "Look" on a child's card in "My family", iOS's `ChildLookSection`: one menu per part of the look (ADR-0131 §8). */
data class ChildLookSection(
    val rows: List<LookRow>,
) {
    /** [look] with [option] of the menu [part]; `null` when the menu doesn't offer it. */
    fun choosing(
        option: String,
        part: String,
        look: ChildLook,
    ): ChildLook? {
        val row = rows.firstOrNull { it.part == part }
        val isOffered = row != null && row.options.any { it.id == option }
        val domainPart = ChildLook.Part.entries.firstOrNull { it.rawValue == part }
        if (!isOffered || domainPart == null) return null
        return look.choosing(option.takeIf { it != AUTOMATIC }, domainPart)
    }

    companion object {
        /** "Automatic", the app's word for not chosen: no id of the content's, and not the accessory's "none". */
        private const val AUTOMATIC = "automatic"

        /**
         * The rows in the Domain's part order, each listing the content's names in the content's order after
         * "Automatic". The glasses have no "Automatic": their "none" is the same thing. `null` for a child not born
         * yet, who has no look to choose.
         */
        fun of(
            options: List<LookOption>,
            look: ChildLook,
            stage: CompanionStage,
        ): ChildLookSection? {
            if (stage == CompanionStage.ON_THE_WAY) return null
            return ChildLookSection(
                ChildLook.Part.entries.map { part ->
                    val chosen = look.optionID(part)
                    val named = options.filter { it.part == LookPart.Child(part) }
                    val offered =
                        if (part == ChildLook.Part.HAIR) {
                            // A style chosen before the birth day changed stays in the menu that marks it.
                            named.filter { stage.canWear(it.id) || it.id == chosen }
                        } else {
                            named
                        }
                    LookRow(
                        part = part.rawValue,
                        title = part.title,
                        options =
                            listOfNotNull(
                                MenuOption(AUTOMATIC, Strings.automatic).takeIf { part != ChildLook.Part.GLASSES },
                            ) + offered.map { MenuOption(it.id, it.title.bilingual()) },
                        selectedID = chosen ?: AUTOMATIC,
                    )
                },
            )
        }

        /** Only hair depends on age, and only a baby's (ADR-0131 §2): `:heroart` draws the others as short on one. */
        private fun CompanionStage.canWear(hairID: String): Boolean =
            this != CompanionStage.BABY ||
                ChildLook().choosing(hairID, ChildLook.Part.HAIR)?.childFeatures?.hair in ChildFeatures.Hair.OF_A_BABY

        private val ChildLook.Part.title: LocalizedText
            get() =
                when (this) {
                    ChildLook.Part.HAIR -> Strings.hair
                    ChildLook.Part.HAIR_COLOR -> Strings.hairColour
                    ChildLook.Part.ACCESSORY -> Strings.hairAccessory
                    ChildLook.Part.GLASSES -> Strings.glasses
                }
    }
}

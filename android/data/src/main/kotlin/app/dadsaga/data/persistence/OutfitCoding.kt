package app.dadsaga.data.persistence

import app.dadsaga.domain.Outfit
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.Skill

/** How a wardrobe choice is stored: the Swift store's `OutfitCoding`. */
internal object OutfitCoding {
    private const val HIDDEN = "hidden"
    private const val ITEM_PREFIX = "item:"

    /** `null` for automatic, which is not stored. */
    fun encode(choice: OutfitChoice): String? =
        when (choice) {
            OutfitChoice.Automatic -> null
            OutfitChoice.Hidden -> HIDDEN
            is OutfitChoice.Item -> ITEM_PREFIX + choice.id
        }

    /** `null` for anything this version doesn't understand, which then counts as automatic. */
    fun decode(raw: String): OutfitChoice? =
        when {
            raw == HIDDEN -> OutfitChoice.Hidden
            raw.startsWith(ITEM_PREFIX) -> OutfitChoice.Item(raw.removePrefix(ITEM_PREFIX))
            else -> null
        }
}

/** The outfit the rows hold; a row of an unknown skill or choice is skipped, so that slot is automatic. */
internal fun readOutfit(rows: List<OutfitRecord>): Outfit =
    Outfit(
        rows
            .mapNotNull { row ->
                val skill = Skill.of(row.skill) ?: return@mapNotNull null
                val choice = OutfitCoding.decode(row.choice) ?: return@mapNotNull null
                skill to choice
            }.toMap(),
    )

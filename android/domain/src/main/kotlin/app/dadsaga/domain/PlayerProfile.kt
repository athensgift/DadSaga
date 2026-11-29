package app.dadsaga.domain

import java.util.UUID

/** Who is playing: the dad's hero and look, and his children (the companions). */
data class PlayerProfile(
    /**
     * Who this player is: made once at onboarding, or brought by a copy (ADR-0065 §5). Every entry this player records
     * carries it as its author.
     */
    val id: UUID,
    /** The children in the family, in the order the dad entered them. A child removed from the family is never here. */
    val children: List<Child>,
    val heroClassID: String,
    val dadSkinTone: SkinTone = SkinTone.MEDIUM_LIGHT,
    /** The dad's hair, beard and glasses (ADR-0044). Without a look, the standard one for his skin tone. */
    val dadAppearance: DadAppearance = DadAppearance.standard(dadSkinTone),
    /** "I have a partner" (ADR-0053 §4): shows the cards for the two of them. Yes unless he said no. */
    val hasPartner: Boolean = true,
    /**
     * The children removed from the family (ADR-0065 §4), in the order the dad entered them: in none of the family's
     * counts (the picker, siblings, the limit of four).
     */
    val removedChildren: List<Child> = emptyList(),
) {
    /** The child with [id], or the first child when [id] is `null` or not in the family. `null` without children. */
    fun child(id: UUID?): Child? = children.firstOrNull { it.id == id } ?: children.firstOrNull()

    companion object {
        /** The most children "My family" adds (`ProfileRules`). A family may hold more (ADR-0065 §4). */
        const val MAX_CHILDREN = 4
    }
}

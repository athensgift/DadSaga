package app.dadsaga.domain

/**
 * The facts about a family that decide who a card is for (ADR-0053 §4): what the dad answered, and the order the
 * children were born in. Never the child's development (ADR-0006 rule 3).
 */
data class FamilyFacts(
    val hasPartner: Boolean,
    /** Another child was born before this one; for a child not born yet, any born child. Twins have none. */
    val hasOlderSibling: Boolean,
    /** Another child was born after this one, or is on the way while this one is born. */
    val hasYoungerSibling: Boolean,
) {
    fun holds(audience: Audience): Boolean =
        when (audience) {
            Audience.PARTNER -> hasPartner
            Audience.OLDER_SIBLING -> hasOlderSibling
            Audience.YOUNGER_SIBLING -> hasYoungerSibling
        }

    /** Whether a card for [audiences] is for this family: every one listed must hold. */
    fun allows(audiences: Set<Audience>): Boolean = audiences.all(::holds)

    companion object {
        /** The facts for [child] in [profile]'s family. */
        fun of(
            profile: PlayerProfile,
            child: Child,
        ): FamilyFacts {
            val others = profile.children.filter { it.id != child.id }
            val born = child.birthDay
            return if (born != null) {
                FamilyFacts(
                    hasPartner = profile.hasPartner,
                    hasOlderSibling = others.any { other -> other.birthDay?.let { it < born } ?: false },
                    hasYoungerSibling = others.any { other -> other.birthDay?.let { it > born } ?: true },
                )
            } else {
                FamilyFacts(profile.hasPartner, hasOlderSibling = others.any { it.isBorn }, hasYoungerSibling = false)
            }
        }
    }
}

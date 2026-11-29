package app.dadsaga.application

import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildAge
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.FamilyFacts
import app.dadsaga.domain.UnlockRules
import app.dadsaga.domain.World

/** What the dad can play right now with one child: the child's age today and the family's facts (ADR-0053). */
data class Adventure(
    val age: ChildAge,
    /** Who the cards are for in this family (ADR-0053 §4). */
    val family: FamilyFacts,
    val currentWorld: World?,
    /** The worlds the child's age has reached. The others lie ahead, open all the same (ADR-0061 §3). */
    val reachedWorlds: List<World>,
    /**
     * No world fits this age (older than every world, or not born with no world before birth): nothing to play with
     * them yet.
     */
    val isBeyondContent: Boolean = false,
) {
    companion object {
        /** The child's adventure on [today]. */
        fun of(
            child: Child,
            family: FamilyFacts,
            catalog: ContentCatalog,
            today: CalendarDay,
        ): Adventure {
            val age = child.age(today)
            val isBeyondContent = UnlockRules.isBeyondContent(catalog, age)
            return Adventure(
                age = age,
                family = family,
                currentWorld = if (isBeyondContent) null else UnlockRules.currentWorld(catalog, age),
                reachedWorlds = UnlockRules.reachedWorlds(catalog, age),
                isBeyondContent = isBeyondContent,
            )
        }
    }
}

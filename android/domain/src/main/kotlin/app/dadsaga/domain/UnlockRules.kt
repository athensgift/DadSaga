package app.dadsaga.domain

/**
 * What age paces, and who a card is for (ADR-0019, ADR-0020, ADR-0053, ADR-0061). No world is locked: age sets the
 * current world and paces its cards, and the child's development never locks the dad out of anything.
 */
object UnlockRules {
    /** Every world the child has reached: a world before birth at every age, a world of months from its minimum age. */
    fun reachedWorlds(
        catalog: ContentCatalog,
        age: ChildAge,
    ): List<World> = catalog.worlds.filter { it.span.isReached(age) }

    /** The world the child is in right now: the last reached, by order. */
    fun currentWorld(
        catalog: ContentCatalog,
        age: ChildAge,
    ): World? = reachedWorlds(catalog, age).lastOrNull()

    /** Whether a world lies ahead of the child: his age hasn't reached it. It is open all the same (ADR-0061 §3). */
    fun isAhead(
        world: World,
        age: ChildAge,
    ): Boolean = !world.span.isReached(age)

    /**
     * True when no world fits this age: the child is older than every world, or not born yet and the content has no
     * world before birth. There is no content for this age yet.
     */
    fun isBeyondContent(
        catalog: ContentCatalog,
        age: ChildAge,
    ): Boolean {
        val months = age.months
        val spans = catalog.worlds.mapNotNull { it.span as? WorldSpan.Months }
        return when {
            months == null -> catalog.worlds.none { it.isBeforeBirth }
            spans.isEmpty() || spans.any { it.max == null } -> false
            else -> months > spans.maxOf { checkNotNull(it.max) }
        }
    }

    /**
     * The quests offered in one world: its own, then every evergreen quest from an earlier world (ADR-0020), each
     * offered to this child and family ([isOffered]). In a world ahead the age goes: every one of them is offered, as
     * if the child were at its end (ADR-0061 §3).
     */
    fun quests(
        world: World,
        catalog: ContentCatalog,
        age: ChildAge,
        family: FamilyFacts,
    ): List<Quest> {
        val ahead = isAhead(world, age)
        val offered =
            catalog.quests.filter { quest ->
                if (ahead) !quest.isRetired && family.allows(quest.onlyFor) else isOffered(quest, catalog, age, family)
            }
        return shown(world, catalog, offered, { it.worldID }, { it.isEvergreen })
    }

    /**
     * The bosses offered in one world: its own, then every evergreen boss from an earlier world (ADR-0053 §5), each
     * offered to this child and family. Situational bosses are included; home keeps them apart. In a world ahead the
     * age goes, as for quests.
     */
    fun bosses(
        world: World,
        catalog: ContentCatalog,
        age: ChildAge,
        family: FamilyFacts,
    ): List<BossFight> {
        val ahead = isAhead(world, age)
        val offered =
            catalog.bosses.filter { boss ->
                if (ahead) family.allows(boss.onlyFor) else isOffered(boss, catalog, age, family)
            }
        return shown(world, catalog, offered, { it.worldID }, { it.isEvergreen })
    }

    /**
     * Whether a quest is offered at all: not retired, reached at this age, and for this family. For a link from
     * outside, which comes from the current world.
     */
    fun isOffered(
        quest: Quest,
        catalog: ContentCatalog,
        age: ChildAge,
        family: FamilyFacts,
    ): Boolean =
        !quest.isRetired &&
            isReached(quest.minAgeMonths, quest.worldID, catalog, age) &&
            family.allows(quest.onlyFor)

    /** Whether a boss is offered at all: reached at this age, and for this family. */
    fun isOffered(
        boss: BossFight,
        catalog: ContentCatalog,
        age: ChildAge,
        family: FamilyFacts,
    ): Boolean = isReached(boss.minAgeMonths, boss.worldID, catalog, age) && family.allows(boss.onlyFor)

    /**
     * The firsts that can be captured at this age (ADR-0053 §3): before the birth only firsts before birth, after it
     * every first. Never a retired one.
     */
    fun firsts(
        catalog: ContentCatalog,
        age: ChildAge,
    ): List<FirstMoment> =
        catalog.firsts.filter { first ->
            !first.isRetired && (age != ChildAge.BeforeBirth || first.isBeforeBirth)
        }

    /**
     * The first day a first can be dated for this child (ADR-0053 §3): a first before birth any day, so `null`; every
     * other first from the birth day. Never after [today], for a child not born yet.
     */
    fun earliestDay(
        first: FirstMoment,
        child: Child,
        today: CalendarDay,
    ): CalendarDay? = if (first.isBeforeBirth) null else minOf(child.birthDay ?: today, today)

    /**
     * Whether a first's moment can be dated [day]: not before its earliest day. A moment already dated earlier
     * ([current]) keeps that day or any later one, so correcting its note never has to move it.
     */
    fun canDate(
        first: FirstMoment,
        day: CalendarDay,
        child: Child,
        today: CalendarDay,
        current: CalendarDay? = null,
    ): Boolean {
        val earliest = earliestDay(first, child, today) ?: return true
        return day >= minOf(earliest, current ?: earliest)
    }

    /** Before the birth, only the cards of a world before birth; after it, every card of its minimum age. */
    private fun isReached(
        minAgeMonths: Int,
        worldID: String,
        catalog: ContentCatalog,
        age: ChildAge,
    ): Boolean {
        val months = age.months ?: return catalog.world(worldID)?.isBeforeBirth == true
        return minAgeMonths <= months
    }

    /**
     * A world's own items, then the evergreen items of earlier worlds in world order. `sortedBy` is stable, as Swift's
     * `sorted(by:)` is, so two evergreen items of one world keep the content's order.
     */
    private fun <Item> shown(
        world: World,
        catalog: ContentCatalog,
        items: List<Item>,
        worldID: (Item) -> String,
        isEvergreen: (Item) -> Boolean,
    ): List<Item> {
        val order = catalog.worlds.associate { it.id to it.order }
        val own = items.filter { worldID(it) == world.id }
        val evergreen =
            items.filter { item ->
                val home = order[worldID(item)]
                isEvergreen(item) && home != null && home < world.order
            }
        return own + evergreen.sortedBy { order[worldID(it)] ?: 0 }
    }
}

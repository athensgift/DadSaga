package app.dadsaga.domain

/** What the hero has and what he wears (ADR-0055 §4). Gear comes only with titles (ADR-0060 §3). */
object GearRules {
    /**
     * [items] by slot, in skill order, and within a slot by the title that brings each, lowest first: the last in a
     * slot is the best. An item no title brings goes last, keyed as Swift's 64-bit `Int.max`, hence a `Long` key.
     * `sortedBy` is stable, as Swift's `sorted(by:)` is, so items of one title keep the order given.
     */
    fun ordered(
        items: List<GearItem>,
        catalog: ContentCatalog,
    ): List<GearItem> =
        Skill.entries.flatMap { skill ->
            items
                .filter { it.skill == skill }
                .sortedBy { catalog.titleBringing(it.id)?.order?.toLong() ?: Long.MAX_VALUE }
        }

    /**
     * What the hero wears: one item per slot at most, from [earned] in [ordered] order. Automatic slots wear the best;
     * a chosen item that is not earned (e.g. content changed) falls back to automatic, and one chosen before a rename
     * stays worn. Ordered by skill.
     */
    fun equipped(
        earned: List<GearItem>,
        outfit: Outfit = Outfit(),
    ): List<GearItem> =
        Skill.entries.mapNotNull { skill ->
            val best = earned.lastOrNull { it.skill == skill }
            when (val choice = outfit.choice(skill)) {
                OutfitChoice.Automatic -> best
                OutfitChoice.Hidden -> null
                is OutfitChoice.Item -> earned.firstOrNull { it.has(choice.id) && it.skill == skill } ?: best
            }
        }
}

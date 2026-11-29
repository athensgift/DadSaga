package app.dadsaga.domain

/** The dad's title and the gear it brings, from his entries and what the store kept (ADR-0055 §3, §4). Pure. */
@ConsistentCopyVisibility
data class DadStanding private constructor(
    /** The higher of the title his entries reach and the one kept. `null` only without titles in the content. */
    val title: DadTitle?,
    /** Every item his title and the titles below it bring, by slot, the best last in each ([GearRules.ordered]). */
    val gear: List<GearItem>,
    /** Set while his title is above the last one whose card he closed. */
    val news: TitleNews?,
    /**
     * The title to remember as the last card closed once an Undo has taken an entry back, when the progress is his
     * entries without it; `null` when the closed card stays as it is. Only a card closed for a title above the one he
     * still holds goes back, to that title. So a card closed for a title he still holds stays closed, and the card of
     * a title the Undo took comes again when a card reaches it (ADR-0055 §3).
     */
    val seenAfterUndo: DadTitle?,
    /**
     * The title the store should keep before an entry is deleted for good, or `null` when it already keeps it: the
     * title he holds, when keeping it raises the kept one ([KeptStanding.keeping]), so a kept title this version
     * doesn't know is never overwritten. Recording keeps nothing, so an Undo takes back the title the entry brought by
     * deleting it and nothing more.
     */
    val titleToKeep: DadTitle?,
) {
    companion object {
        fun of(
            progress: DadProgress,
            catalog: ContentCatalog,
            kept: KeptStanding,
        ): DadStanding {
            val reached = TitleRules.reached(progress.cardsDone, progress.totalXP, catalog.titles)
            val keptTitle = kept.titleID?.let(catalog::title)
            val title = listOfNotNull(reached, keptTitle).maxByOrNull { it.order }
            return make(title, catalog, kept)
        }

        /**
         * The dad as he was when a film's period ended (ADR-0055 §9): the title his entries then reach, and its gear.
         * [progress] holds only those entries.
         */
        fun asOf(
            progress: DadProgress,
            catalog: ContentCatalog,
        ): DadStanding {
            val title = TitleRules.reached(progress.cardsDone, progress.totalXP, catalog.titles)
            return make(title, catalog, KeptStanding(seenTitleID = title?.id))
        }

        private fun make(
            title: DadTitle?,
            catalog: ContentCatalog,
            kept: KeptStanding,
        ): DadStanding {
            val order = title?.order ?: -1
            val gear = GearRules.ordered(brought(catalog.titles.filter { it.order <= order }, catalog), catalog)
            val closed = kept.seenTitleID?.let(catalog::title)
            val seenAfterUndo = if (title != null && closed != null && closed.order > title.order) title else null
            val seen = closed ?: catalog.titles.firstOrNull()
            val news =
                if (title != null && seen != null && title.order > seen.order) {
                    val since = catalog.titles.filter { it.order > seen.order && it.order <= title.order }
                    TitleNews(title, brought(since, catalog))
                } else {
                    null
                }
            val titleToKeep = title?.takeUnless { kept.keeping(it.id, catalog).titleID == kept.titleID }
            return DadStanding(title, gear, news, seenAfterUndo, titleToKeep)
        }

        /** In title order, never by slot: the card's news lists gear as the titles bring it. */
        private fun brought(
            titles: List<DadTitle>,
            catalog: ContentCatalog,
        ): List<GearItem> = titles.sortedBy { it.order }.flatMap { it.gearIDs.mapNotNull(catalog::gearItem) }
    }
}

/** A title the dad hasn't seen the card for yet, and what the titles since his last card brought his hero. */
data class TitleNews(
    val title: DadTitle,
    /** Only items the hero didn't have before, in title order. */
    val gear: List<GearItem>,
)

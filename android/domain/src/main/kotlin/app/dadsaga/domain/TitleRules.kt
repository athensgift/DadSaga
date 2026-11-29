package app.dadsaga.domain

/** Which title the dad's cards and XP reach (ADR-0055 §1). */
object TitleRules {
    /**
     * The highest title, by order, whose cards and XP are both reached. `null` only when there are no titles. Of equal
     * orders, the first in [titles], as Swift's `max(by:)` keeps it; `maxByOrNull` documents the first too.
     */
    fun reached(
        cardsDone: Int,
        xp: Int,
        titles: List<DadTitle>,
    ): DadTitle? = titles.filter { it.minCards <= cardsDone && it.minXP <= xp }.maxByOrNull { it.order }
}

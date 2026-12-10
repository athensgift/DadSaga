package app.dadsaga.domain

import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/** A day worth a saga film: a birthday, or the child growing into the next world (ADR-0036). */
data class SagaOccasion(
    /** Stable, so an answer to the offer is remembered for this occasion only. */
    val id: String,
    val kind: Kind,
    val childID: UUID,
    /** The start of the day it happens. */
    val date: Instant,
    /** What the film offered for this occasion tells. */
    val period: SagaPeriod,
    /** The ids this occasion had before its world was renamed. */
    val formerIDs: List<String> = emptyList(),
) {
    sealed interface Kind {
        /** The child turned [years]. The film tells the year that ended. */
        data class Birthday(
            val years: Int,
        ) : Kind

        /** The child grew out of [left], by age. Never about quests or bosses done (ADR-0006). */
        data class NewWorld(
            val left: World,
        ) : Kind
    }

    /** [id] and [formerIDs]: an answer given under any of them still holds (ADR-0048 §5). */
    val answerIDs: Set<String> get() = formerIDs.toSet() + id

    /** On the same day a birthday comes before leaving a world: it is the day the dad expects a film for (ADR-0078). */
    internal val rank: Int
        get() =
            when (kind) {
                is Kind.Birthday -> 1
                is Kind.NewWorld -> 0
            }

    internal fun isAnswered(answered: Set<String>): Boolean = answerIDs.any(answered::contains)

    companion object {
        /** Whether [id] is an occasion of this child, so their answers can be forgotten with them (ADR-0078). */
        fun isID(
            id: String,
            childID: UUID,
        ): Boolean = id.startsWith(idPrefix(childID))

        /** Uppercase, as the Swift core's ids are (contract/README.md, "Ids, hashes and ties"). */
        internal fun idPrefix(childID: UUID): String = "${childID.uuidString}/"
    }
}

/**
 * When home may gently offer a film (ADR-0036, ADR-0006): from the occasion's day for [WINDOW_DAYS] days, only if the
 * family has an entry from that period with the child, whoever recorded it. Never a deadline: the offer just stops
 * showing.
 */
object SagaOccasions {
    private const val WINDOW_DAYS = 30

    /**
     * The one occasion to offer on [now]: the newest showing, and of two on one day the birthday (ADR-0078), unless the
     * dad has [answered] it. No other occasion takes the place of an answered one, so there is only ever one offer at a
     * time.
     */
    @Suppress("LongParameterList") // The Swift core's `latest(for:events:catalog:on:answered:timeZone:)`.
    fun latest(
        child: Child,
        events: List<ProgressEvent>,
        catalog: ContentCatalog,
        now: Instant,
        zone: ZoneId,
        answered: Set<String> = emptySet(),
    ): SagaOccasion? {
        val dates = SagaPeriod.entryDates(child, events, catalog)
        return occasions(child, catalog, now, zone)
            .filter { occasion ->
                // Days on the calendar, not hours: a clock change doesn't move the hour it closes.
                val closes = CalendarDay.of(occasion.date, zone).addingDays(WINDOW_DAYS).start(zone)
                val interval = occasion.period.interval(child, catalog, now, zone)
                occasion.date <= now && now < closes && interval != null && dates.any(interval::holds)
            }
            // The first of equals, as Swift's `max(by:)`.
            .maxWithOrNull(compareBy({ it.date }, { it.rank }))
            ?.takeUnless { it.isAnswered(answered) }
    }

    /**
     * The one occasion to offer a family on [now] (ADR-0037 §5): the newest of any child. On the same day children go
     * in family order, so twins are offered one after the other. An older occasion never takes the place of an
     * answered one, whichever child it belongs to.
     */
    @Suppress("LongParameterList") // The Swift core's `latest(forFamily:events:catalog:on:answered:timeZone:)`.
    fun latestForFamily(
        children: List<Child>,
        events: List<ProgressEvent>,
        catalog: ContentCatalog,
        now: Instant,
        zone: ZoneId,
        answered: Set<String> = emptySet(),
    ): SagaOccasion? {
        val newest = children.mapNotNull { latest(it, events, catalog, now, zone) }
        val date = newest.maxOfOrNull { it.date }
        return newest.firstOrNull { it.date == date && !it.isAnswered(answered) }
    }

    /**
     * Every birthday so far, and the end of every world: a world before birth ends on the birth day (ADR-0053 §2).
     * None before the birth.
     */
    private fun occasions(
        child: Child,
        catalog: ContentCatalog,
        now: Instant,
        zone: ZoneId,
    ): List<SagaOccasion> {
        val birthDay = child.birthDay
        val months = child.age(CalendarDay.of(now, zone)).months
        if (birthDay == null || months == null) return emptyList()
        val prefix = SagaOccasion.idPrefix(child.id)
        val birthdays =
            (1..months / SagaPeriod.MONTHS_IN_YEAR).map { years ->
                SagaOccasion(
                    id = "${prefix}birthday/$years",
                    kind = SagaOccasion.Kind.Birthday(years),
                    childID = child.id,
                    date = birthDay.addingMonths(SagaPeriod.MONTHS_IN_YEAR * years).start(zone),
                    period = SagaPeriod.Year(years),
                )
            }
        val worldEnds =
            catalog.worlds.mapNotNull { world ->
                val ends =
                    when (val span = world.span) {
                        WorldSpan.BeforeBirth -> birthDay
                        is WorldSpan.Months -> span.max?.let { birthDay.addingMonths(it + 1) }
                    } ?: return@mapNotNull null
                SagaOccasion(
                    id = "${prefix}world/${world.id}",
                    kind = SagaOccasion.Kind.NewWorld(world),
                    childID = child.id,
                    date = ends.start(zone),
                    period = SagaPeriod.World(world.id),
                    formerIDs = world.formerIDs.map { "${prefix}world/$it" },
                )
            }
        return birthdays + worldEnds
    }
}

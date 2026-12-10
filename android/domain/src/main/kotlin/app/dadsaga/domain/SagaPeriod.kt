package app.dadsaga.domain

import java.time.Instant
import java.time.ZoneId

/**
 * The stretch of a child's life a saga film tells (ADR-0036).
 *
 * Every boundary is at the start of a day in the phone's time zone, on the day the child turns that many months
 * ([Child.day]), so periods agree with the child's age everywhere (ADR-0048 §2). A world before birth ends on the birth
 * day, and no year starts before it (ADR-0053 §2).
 */
sealed interface SagaPeriod {
    /** The nth year of life, from birthday n − 1 to birthday n. The first year starts at birth. */
    data class Year(
        val number: Int,
    ) : SagaPeriod

    /**
     * The months the child spends in a world, by age: from its minimum age to the month after its maximum. A world
     * before birth is everything before the birth day, or everything so far while the child is not born.
     */
    data class World(
        val id: String,
    ) : SagaPeriod

    /** The whole saga. */
    data object Everything : SagaPeriod

    /**
     * When the period starts and ends; the end is not part of it. `null` for a period that hasn't started, a year below
     * one or of a child not born yet, a world of months for a child not born yet, or a world that isn't in the catalog
     * or has no months.
     */
    fun interval(
        child: Child,
        catalog: ContentCatalog,
        now: Instant,
        zone: ZoneId,
    ): DateInterval? {
        val start: Instant?
        val end: Instant?
        when (this) {
            is Year -> {
                start = child.turning(MONTHS_IN_YEAR * (number - 1), zone).takeIf { number >= 1 }
                end = child.turning(MONTHS_IN_YEAR * number, zone)
            }

            is World -> {
                val span = catalog.world(id)?.span ?: return null
                start = span.start(child, zone)
                end = span.end(child, zone)
            }

            Everything -> {
                start = DateInterval.DISTANT_PAST
                end = DateInterval.DISTANT_FUTURE
            }
        }
        val hasStarted = start != null && start <= now
        return if (hasStarted && end != null && start < end) DateInterval(start, end) else null
    }

    companion object {
        /**
         * The periods a film can tell today: every year so far (the current one included, none before the birth) and
         * every world the child has been in, each only with an entry with the child in it, whoever recorded it, and
         * everything. A film is never offered for a stretch with nothing in it (ADR-0006).
         */
        fun available(
            child: Child,
            events: List<ProgressEvent>,
            catalog: ContentCatalog,
            now: Instant,
            zone: ZoneId,
        ): List<SagaPeriod> {
            val dates = entryDates(child, events, catalog)
            val months = child.age(CalendarDay.of(now, zone)).months
            val years = months?.let { (1..it / MONTHS_IN_YEAR + 1).map(::Year) }.orEmpty()
            val candidates: List<SagaPeriod> = years + catalog.worlds.map { World(it.id) }
            return candidates.filter { period ->
                period.interval(child, catalog, now, zone)?.let { dates.any(it::holds) } ?: false
            } + Everything
        }

        /** When the family's entries with [child] happened, whoever recorded them. */
        internal fun entryDates(
            child: Child,
            events: List<ProgressEvent>,
            catalog: ContentCatalog,
        ): List<Instant> = Timeline.familyEntries(events, catalog).filter { it.childID == child.id }.map { it.date }

        internal const val MONTHS_IN_YEAR = 12
    }
}

/** The start of the day the child turns [months]; `null` while not born. */
private fun Child.turning(
    months: Int,
    zone: ZoneId,
): Instant? = day(atMonths = months)?.start(zone)

private fun WorldSpan.start(
    child: Child,
    zone: ZoneId,
): Instant? =
    when (this) {
        WorldSpan.BeforeBirth -> DateInterval.DISTANT_PAST
        is WorldSpan.Months -> child.turning(min, zone)
    }

private fun WorldSpan.end(
    child: Child,
    zone: ZoneId,
): Instant =
    when (this) {
        WorldSpan.BeforeBirth -> child.birthDay?.start(zone)
        is WorldSpan.Months -> max?.let { child.turning(it + 1, zone) }
    } ?: DateInterval.DISTANT_FUTURE

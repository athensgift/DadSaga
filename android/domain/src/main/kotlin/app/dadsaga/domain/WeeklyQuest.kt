package app.dadsaga.domain

import java.time.Instant
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.UUID

/**
 * One quest suggested for a child for a whole calendar week (ADR-0023). Pure and the same in every process, so the
 * app, the widget and the weekly notification always agree on it.
 *
 * It is the card on offer that came up longest ago, one that never came up first (ADR-0072). Between cards that never
 * came up a fixed shuffle per child decides, so siblings get different quests. Nothing here looks at what was left
 * undone: the suggestion never chases the dad.
 */
object WeeklyQuest {
    private const val DAYS_IN_WEEK = 7
    private const val FNV_OFFSET: ULong = 0xcbf29ce484222325UL
    private const val FNV_PRIME: ULong = 0x00000100000001b3UL
    private const val MIX_FIRST: ULong = 0xff51afd7ed558ccdUL
    private const val MIX_SECOND: ULong = 0xc4ceb9fe1a85ec53UL
    private const val MIX_SHIFT = 33
    private const val BYTE_MASK = 0xFF

    /** The fixed day week numbers count from: 1 January 2001, the same day in every time zone. */
    private val fixedDay = checkNotNull(CalendarDay.of(2001, 1, 1))

    /**
     * The calendar week that contains [containing], as the user's calendar defines it (Monday to Sunday in Greece):
     * from the first moment of its first day to the first moment of the next week's. A week with a clock change in it
     * is an hour shorter or longer.
     */
    fun week(
        containing: Instant,
        calendar: UserCalendar,
    ): DateInterval {
        val zone = calendar.timeZone
        val first: LocalDate =
            containing
                .atZone(zone)
                .toLocalDate()
                .with(TemporalAdjusters.previousOrSame(calendar.firstWeekday))
        return DateInterval(first.atStartOfDay(zone).toInstant(), first.plusWeeks(1).atStartOfDay(zone).toInstant())
    }

    /**
     * Weeks elapsed since the week of a fixed day, 1 January 2001: the days between the two weeks' first days, as days
     * on the calendar, over seven, rounded down. No instant is compared, so a clock change, or a day a time zone once
     * skipped, never shifts it. The fixed day is the same one in every time zone, so a trip changes no week's number.
     */
    fun weekNumber(
        week: DateInterval,
        calendar: UserCalendar,
    ): Int {
        val zone = calendar.timeZone
        val reference = week(fixedDay.start(zone), calendar).start
        val days = CalendarDay.of(reference, zone).daysUntil(CalendarDay.of(week.start, zone))
        // Floor, as the Swift core rounds down: between two week starts the count is a multiple of seven but where a
        // zone skipped a week's first day, and no golden can pin that case (contract/README.md).
        return Math.floorDiv(days, DAYS_IN_WEEK)
    }

    /**
     * The quest for [child] in [week], or `null` when none is on offer: no world fits the child's age. It takes no
     * events: the pick never looks at what was done or left undone (ADR-0006, ADR-0072).
     *
     * When a card came up is worked out, not stored: the weeks are walked from the birth week to this one. Before the
     * birth the cards on offer don't change with age, so there it is week number mod count, by floor. The walk steps
     * by calendar days, never by instants, so a midnight a clock change skipped moves no week's first day: the Swift
     * core steps by Foundation's weeks, and its contract suite checks that both land on the same day.
     */
    fun pick(
        child: Child,
        family: FamilyFacts,
        catalog: ContentCatalog,
        week: DateInterval,
        calendar: UserCalendar,
    ): Quest? {
        val zone = calendar.timeZone
        val pools = Pools(child, family, catalog)
        val firstDay = CalendarDay.of(week.start, zone)
        val offered = pools.pool(age(child, firstDay))
        val number = weekNumber(week, calendar)
        val birthWeek = child.birthDay?.let { weekNumber(week(it.start(zone), calendar), calendar) }
        return when {
            offered.isEmpty() -> null
            birthWeek == null || number < birthWeek -> cycled(offered, number)
            else -> pools.walked(offered, firstDay, birthWeek, number)
        }
    }

    /**
     * Whether [quest] was completed with this child at some point in [week], in [events]. The caller passes the
     * parent's own entries, as a partner's quest is never the dad's (ADR-0065 §3.3).
     */
    fun isDone(
        quest: Quest,
        childID: UUID,
        week: DateInterval,
        events: List<ProgressEvent>,
    ): Boolean =
        events.any { event ->
            val kind = event.kind
            kind is ProgressEvent.Kind.Quest &&
                quest.has(kind.id) &&
                event.childID == childID &&
                event.date >= week.start &&
                event.date < week.end
        }

    /**
     * A stable position for a quest in a child's shuffle: FNV-1a over the UTF-8 of `"<uuidString>/<quest id>"`, then a
     * finaliser, since ids often differ only in their last character. Unsigned throughout: each byte masked, as
     * `Byte.toULong()` sign-extends; the shifts logical; ranks compared unsigned.
     *
     * Public, though the Swift core's is internal, only so the contract's replay in `:data` can check it.
     */
    fun rank(
        questID: String,
        childID: UUID,
    ): ULong {
        var hash = FNV_OFFSET
        for (byte in "${childID.uuidString}/$questID".encodeToByteArray()) {
            hash = hash xor (byte.toInt() and BYTE_MASK).toULong()
            hash *= FNV_PRIME
        }
        hash = hash xor (hash shr MIX_SHIFT)
        hash *= MIX_FIRST
        hash = hash xor (hash shr MIX_SHIFT)
        hash *= MIX_SECOND
        hash = hash xor (hash shr MIX_SHIFT)
        return hash
    }

    /**
     * The age a week's quest is picked at: on the day the week starts, so a birthday mid-week does not swap the card;
     * in the week of the birth, on the birth day, so a baby already here gets no card for before the birth.
     */
    private fun age(
        child: Child,
        firstDay: CalendarDay,
    ): ChildAge {
        val birthDay = child.birthDay
        return if (birthDay != null && birthDay > firstDay && birthDay < firstDay.addingDays(DAYS_IN_WEEK)) {
            child.age(birthDay)
        } else {
            child.age(firstDay)
        }
    }

    /** The first of [pool], in its order, that came up longest ago. One that never came up beats all that have. */
    private fun longestAgo(
        pool: List<Quest>,
        lastShown: Map<String, Int>,
    ): Quest? {
        var found: Quest? = null
        var foundWeek = Int.MAX_VALUE
        for (quest in pool) {
            val week = lastShown[quest.id] ?: return quest
            if (found == null || week < foundWeek) {
                found = quest
                foundWeek = week
            }
        }
        return found
    }

    private fun cycled(
        pool: List<Quest>,
        number: Int,
    ): Quest = pool[Math.floorMod(number, pool.size)]

    /**
     * The cards on offer to a child at each age, in the child's shuffle. Each age is worked out once: a walk crosses
     * hundreds of weeks and few ages.
     */
    private class Pools(
        private val child: Child,
        private val family: FamilyFacts,
        private val catalog: ContentCatalog,
    ) {
        private val byAge = HashMap<ChildAge, List<Quest>>()

        /**
         * The card of the week numbered [number], whose first day is [firstDay]: each week from the birth week's
         * ([first]) is walked, stepping seven calendar days at a time, to find when each card last came up.
         */
        fun walked(
            offered: List<Quest>,
            firstDay: CalendarDay,
            first: Int,
            number: Int,
        ): Quest? {
            val lastShown = HashMap<String, Int>()
            for (past in first until number) {
                val pool = pool(age(child, firstDay.addingDays(DAYS_IN_WEEK * (past - number))))
                longestAgo(pool, lastShown)?.let { lastShown[it.id] = past }
            }
            return longestAgo(offered, lastShown)
        }

        /**
         * Only a quest offered to this family that may be the weekly quest: never a retired one, one for someone
         * else (ADR-0053) or one left out of the weekly pick (ADR-0082 §2).
         */
        fun pool(age: ChildAge): List<Quest> =
            byAge.getOrPut(age) {
                val world = UnlockRules.currentWorld(catalog, age)
                if (UnlockRules.isBeyondContent(catalog, age) || world == null) {
                    emptyList()
                } else {
                    UnlockRules
                        .quests(world, catalog, age, family)
                        .filter { it.isWeekly }
                        .map { it to rank(it.id, child.id) }
                        .sortedWith(compareBy<Pair<Quest, ULong>> { it.second }.thenBy { it.first.id })
                        .map { it.first }
                }
            }
    }
}

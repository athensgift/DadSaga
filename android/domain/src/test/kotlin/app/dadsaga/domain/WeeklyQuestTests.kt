package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

/** The Swift core's `WeeklyQuestTests`, and the weekday numbering. */
class WeeklyQuestTests {
    private val utcMonday = UserCalendar(ZoneOffset.UTC, DayOfWeek.MONDAY)
    private val pool = (1..6).map { quest("q$it", world = "w1") }
    private val child = UUID.fromString("11111111-2222-3333-4444-555555555555")
    private val sibling = UUID.fromString("99999999-8888-7777-6666-555555555555")
    private val weekSeconds = 7 * 24 * 3_600L

    /** The quest of a child born on 1 January 2026, offered the same cards all year. */
    private fun pick(
        date: Instant,
        childID: UUID = child,
        quests: List<Quest> = pool,
    ): Quest? {
        val world = World("w1", order = 1, title = text, tagline = text, span = WorldSpan.Months(0, 24))
        return WeeklyQuest.pick(
            Child(id = childID, name = "Lena", birthDay = day(2026, 1, 1)),
            everyone,
            ContentCatalog(worlds = listOf(world), quests = quests, bosses = emptyList(), firsts = emptyList()),
            WeeklyQuest.week(date, utcMonday),
            utcMonday,
        )
    }

    @Test
    fun `given any day of one week, when picking, then the quest is the same`() {
        val monday = pick(utc(2026, 11, 16, 0, 0))
        for (day in 16..22) assertEquals(monday, pick(utc(2026, 11, day, 12, 0)))
    }

    @Test
    fun `given consecutive weeks, when picking, then every card comes up once before any repeats`() {
        val start = utc(2026, 11, 16, 12, 0)
        val picks = pool.indices.mapNotNull { pick(start.plusSeconds(it * weekSeconds)) }
        assertEquals(pool.map { it.id }.toSet(), picks.map { it.id }.toSet())
        assertEquals(picks.first(), pick(start.plusSeconds(pool.size * weekSeconds)))
    }

    /** The same order as the Swift test's, a check of the hash apart from the contract. */
    @Test
    fun `given fixed inputs, when picking, then the quests are known ones, so every process agrees`() {
        val weeks = (0 until 6).map { utc(2026, 11, 18, 12, 0).plusSeconds(it * weekSeconds) }
        assertEquals(listOf("q6", "q4", "q2", "q5", "q1", "q3"), weeks.map { pick(it)?.id })
    }

    @ParameterizedTest(name = "{0}, first weekday {1}")
    @MethodSource("zonesAndFirstWeekdays")
    fun `given a child not born yet, when the dad travels, then the week and its quest stay`(
        identifier: String,
        firstWeekday: Int,
    ) {
        val here = UserCalendar(ZoneOffset.UTC, Weekday.dayOfWeek(firstWeekday))
        val there = here.copy(timeZone = ZoneId.of(identifier))
        val world = World("w1", order = 0, title = text, tagline = text, span = WorldSpan.BeforeBirth)
        val catalog = ContentCatalog(listOf(world), pool, emptyList(), emptyList())
        val coming = Child(id = child, name = "Lena", birthDay = null)
        val first = day(2026, 11, 18)
        for (offset in 0 until 110) {
            val wednesday = first.addingDays(7 * offset)
            val noon = { calendar: UserCalendar -> wednesday.start(calendar.timeZone).plusSeconds(12 * 3_600L) }
            val home = WeeklyQuest.week(noon(here), here)
            val away = WeeklyQuest.week(noon(there), there)
            assertEquals(
                WeeklyQuest.weekNumber(home, here),
                WeeklyQuest.weekNumber(away, there),
                "the week of $wednesday",
            )
            assertEquals(
                WeeklyQuest.pick(coming, everyone, catalog, home, here),
                WeeklyQuest.pick(coming, everyone, catalog, away, there),
                "the week of $wednesday",
            )
        }
    }

    @Test
    fun `given two siblings, when picking over the weeks, then their orders differ`() {
        val weeks = pool.indices.map { utc(2026, 11, 16, 12, 0).plusSeconds(it * weekSeconds) }
        assertNotEquals(weeks.map { pick(it)?.id }, weeks.map { pick(it, childID = sibling)?.id })
    }

    @Test
    fun `given a quest left out of the weekly pick, when picking over many weeks, then it never comes up`() {
        val quiet = quest("q-quiet", world = "w1").copy(isWeekly = false)
        val start = utc(2026, 2, 2, 12, 0)
        val picks = (0 until 40).map { pick(start.plusSeconds(it * weekSeconds), quests = pool + quiet) }
        assertTrue(picks.all { it != null && it.id != "q-quiet" })
        assertNull(pick(start, quests = listOf(quiet)))
    }

    @Test
    fun `given an empty pool, when picking, then there is no quest`() {
        assertNull(pick(utc(2026, 11, 18, 12, 0), quests = emptyList()))
    }

    @Test
    fun `given completions, when checking this week, then only this child's and this week's count`() {
        val quest = pool[0]
        val week = WeeklyQuest.week(utc(2026, 11, 18, 12, 0), utcMonday)
        val at = { instant: Instant, childID: UUID, id: String ->
            ProgressEvent(authorID = testDad, kind = ProgressEvent.Kind.Quest(id), childID = childID, date = instant)
        }
        val lastWeek = at(utc(2026, 11, 15, 23, 59), child, quest.id)
        val siblings = at(utc(2026, 11, 17, 12, 0), sibling, quest.id)
        val other = at(utc(2026, 11, 17, 12, 0), child, "q2")
        assertFalse(WeeklyQuest.isDone(quest, child, week, listOf(lastWeek, siblings, other)))

        val done = at(utc(2026, 11, 22, 23, 59), child, quest.id)
        assertTrue(WeeklyQuest.isDone(quest, child, week, listOf(lastWeek, done)))
    }

    private fun utc(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
    ): Instant = day(year, month, day).start(ZoneOffset.UTC).plusSeconds(hour * 3_600L + minute * 60L)

    @Test
    fun `given Sunday just before midnight, when finding its week, then it belongs to the week that began on Monday`() {
        val week = WeeklyQuest.week(utc(2026, 11, 22, 23, 59), utcMonday)

        assertEquals(utc(2026, 11, 16, 0, 0), week.start)
        assertEquals(utc(2026, 11, 23, 0, 0), week.end)
    }

    @ParameterizedTest(name = "{0}, first weekday {1}")
    @CsvSource(
        "Pacific/Kiritimati, 1",
        "Pacific/Kiritimati, 2",
        "Pacific/Kiritimati, 7",
        "Pacific/Pago_Pago, 1",
        "Pacific/Pago_Pago, 2",
        "Pacific/Pago_Pago, 7",
        "America/Santiago, 2",
        "Europe/Athens, 2",
        "Australia/Lord_Howe, 1",
    )
    fun `given the dad travels, when numbering the weeks for two years, then every week keeps its number`(
        identifier: String,
        firstWeekday: Int,
    ) {
        val here = UserCalendar(ZoneOffset.UTC, Weekday.dayOfWeek(firstWeekday))
        val there = here.copy(timeZone = ZoneId.of(identifier))
        val first = day(2026, 11, 18)

        // Two years of Wednesdays at noon, so every clock change is crossed.
        for (offset in 0 until 110) {
            val wednesday = first.addingDays(7 * offset)
            val noon = { calendar: UserCalendar -> wednesday.start(calendar.timeZone).plusSeconds(12 * 3_600L) }
            val home = WeeklyQuest.week(noon(here), here)
            val away = WeeklyQuest.week(noon(there), there)

            assertEquals(
                WeeklyQuest.weekNumber(home, here),
                WeeklyQuest.weekNumber(away, there),
                "the week of $wednesday",
            )
        }
    }

    @Test
    fun `given the Swift core's weekday numbers, when mapping them, then 1 is Sunday and 7 is Saturday, both ways`() {
        assertEquals(DayOfWeek.SUNDAY, Weekday.dayOfWeek(1))
        assertEquals(DayOfWeek.MONDAY, Weekday.dayOfWeek(2))
        assertEquals(DayOfWeek.SATURDAY, Weekday.dayOfWeek(7))
        assertEquals((1..7).toList(), (1..7).map { Weekday.number(Weekday.dayOfWeek(it)) })
    }

    @Test
    fun `given a number outside 1 to 7, when mapping it, then it is refused`() {
        assertThrows(IllegalArgumentException::class.java) { Weekday.dayOfWeek(0) }
        assertThrows(IllegalArgumentException::class.java) { Weekday.dayOfWeek(8) }
    }

    companion object {
        /**
         * The Swift test's zones, under first weekdays 1, 2 and 7. The last five changed their rules after 2001: three
         * where the week can start on the day the clocks go back, two that skipped a day in 2011.
         */
        @JvmStatic
        fun zonesAndFirstWeekdays(): List<Arguments> =
            listOf(
                "America/New_York",
                "Atlantic/Azores",
                "Europe/Athens",
                "Pacific/Auckland",
                "America/Ojinaga",
                "America/North_Dakota/Beulah",
                "America/North_Dakota/New_Salem",
                "Pacific/Apia",
                "Pacific/Fakaofo",
            ).flatMap { zone -> listOf(1, 2, 7).map { Arguments.of(zone, it) } }
    }
}

package app.dadsaga.presentation.timeline

import app.dadsaga.domain.Child
import app.dadsaga.domain.TimelineEntry
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.home.HomeStub
import app.dadsaga.presentation.shared.CardSymbol
import app.dadsaga.presentation.shared.MomentPageMaker
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

/** The timeline's rows and editors from entries, in any zone; Android's own, with iOS's calendar cases. */
class TimelineMakerTests {
    private val quest = HomeStub.catalog.quests.first { it.id == "q1" }
    private val steps = HomeStub.catalog.firsts.first { it.id == "f1" }
    private val athens = ZoneId.of("Europe/Athens")

    private fun entry(
        date: Instant,
        child: Child = HomeStub.niko,
        kind: TimelineEntry.Kind = TimelineEntry.Kind.Quest(quest),
    ) = TimelineEntry(UUID.randomUUID(), UUID.randomUUID(), kind, child.id, date, null, emptyList())

    private fun content(
        entries: List<TimelineEntry>,
        children: List<Child> = listOf(HomeStub.niko),
        filter: UUID? = null,
        zone: ZoneId = ZoneOffset.UTC,
    ) = TimelineMaker.content(entries, children, filter, zone)

    @Test
    fun `given the last minutes of January in UTC, when sectioning, then it is January, and February in Athens`() {
        val late = entry(Instant.parse("1970-01-31T23:30:00Z"))

        assertEquals(listOf("1970-01"), content(listOf(late)).sections.map { it.id })
        assertEquals(listOf("1970-02"), content(listOf(late), zone = athens).sections.map { it.id })
        assertEquals(
            LocalizedText.MonthYear(java.time.YearMonth.of(1970, 2)),
            content(listOf(late), zone = athens).sections.single().title,
        )
    }

    @Test
    fun `given two entries a minute apart over a month's edge, when sectioning, then each month has its own`() {
        val after = entry(Instant.parse("1970-02-01T00:00:30Z"))
        val before = entry(Instant.parse("1970-01-31T23:59:30Z"))

        val sections = content(listOf(after, before)).sections

        assertEquals(listOf("1970-02", "1970-01"), sections.map { it.id })
        assertEquals(listOf(listOf(after.id), listOf(before.id)), sections.map { s -> s.items.map { it.id } })
    }

    @Test
    fun `given several children, when naming rows, then the name leads only for all`() {
        val children = listOf(HomeStub.niko, HomeStub.eleni)
        val entries = listOf(entry(Instant.parse("1970-01-10T10:00:00Z"), HomeStub.eleni))

        val all =
            content(entries, children)
                .sections
                .single()
                .items
                .single()
                .subtitle as LocalizedText.Joined
        assertEquals(LocalizedText.Verbatim("Ελένη"), all.parts.first())

        val one =
            content(entries, children, filter = HomeStub.eleni.id)
                .sections
                .single()
                .items
                .single()
        assertEquals(1, (one.subtitle as LocalizedText.Joined).parts.size)
        assertEquals(Strings.all, content(entries, children).filters.first().title)
    }

    @Test
    fun `given a first, when making its row, then its title is its emoji and name and its symbol a star`() {
        val first =
            entry(Instant.parse("1970-01-10T10:00:00Z"), kind = TimelineEntry.Kind.First(steps))

        val item =
            content(listOf(first))
                .sections
                .single()
                .items
                .single()

        assertEquals(MomentPageMaker.title(steps), item.title)
        assertEquals(TimelineItem.Kind.MOMENT, item.kind)
        assertEquals(CardSymbol.STAR, item.symbol)
    }

    @Test
    fun `given a first whose child is no longer in the profile, when opening it, then it has no editor`() {
        val first = entry(Instant.parse("1970-01-10T10:00:00Z"), HomeStub.eleni, TimelineEntry.Kind.First(steps))
        val now = Instant.parse("1970-02-10T10:00:00Z")

        assertNull(TimelineMaker.editor(first, listOf(HomeStub.niko), emptySet(), now, ZoneOffset.UTC))
        assertNotNull(
            TimelineMaker.editor(first, listOf(HomeStub.niko, HomeStub.eleni), emptySet(), now, ZoneOffset.UTC),
        )
    }

    @Test
    fun `given a quest of a child no longer in the profile, when opening it, then it still has an editor`() {
        val old = entry(Instant.parse("1970-01-10T10:00:00Z"), HomeStub.eleni)

        val editor = TimelineMaker.editor(old, listOf(HomeStub.niko), emptySet(), Instant.now(), ZoneOffset.UTC)

        assertFalse(editor?.hasUnsavedChanges ?: true)
    }

    @Test
    fun `given every kind of row and prompt, then none carries a number from its XP`() {
        val xps = HomeStub.catalog.let { catalog -> setOf(quest.xp, catalog.bosses.first().xp, steps.xp) }
        assertEquals(3, xps.size)
        val boss = HomeStub.catalog.bosses.first()
        val entries =
            listOf(
                entry(Instant.parse("1970-01-10T10:00:00Z"), kind = TimelineEntry.Kind.Quest(quest)),
                entry(Instant.parse("1970-01-11T10:00:00Z"), kind = TimelineEntry.Kind.Boss(boss)),
                entry(Instant.parse("1970-01-12T10:00:00Z"), kind = TimelineEntry.Kind.First(steps)),
            ).map { it.copy(note = "δύσκολη νύχτα", photoIDs = listOf("a")) }
        assertEquals(entries.map { it.xp }.toSet(), xps)

        val texts =
            content(entries).sections.flatMap { it.items }.flatMap { listOf(it.title, it.subtitle) } +
                content(entries).sections.map { it.title } +
                entries.flatMap {
                    listOf(
                        TimelineMaker.deletion(it).prompt.title,
                        TimelineMaker.deletion(it).prompt.message,
                    )
                }

        val numbers = texts.flatMap(::numbers)
        assertTrue(numbers.none { it in xps }, "XP shows in $numbers")
    }

    /** Every whole number inside [text]: a count, an argument, or digits in its words. */
    private fun numbers(text: LocalizedText): List<Int> =
        when (text) {
            is LocalizedText.Resource -> {
                text.args.flatMap {
                    if (it is LocalizedText) {
                        numbers(
                            it,
                        )
                    } else {
                        listOfNotNull(it as? Int)
                    }
                }
            }

            is LocalizedText.Plural -> {
                listOf(text.count)
            }

            is LocalizedText.Joined -> {
                text.parts.flatMap(::numbers)
            }

            is LocalizedText.AndList -> {
                text.parts.flatMap(::numbers)
            }

            is LocalizedText.CalendarText -> {
                calendarNumbers(text)
            }

            is LocalizedText.FileSize -> {
                listOf(text.bytes.toInt())
            }

            is LocalizedText.Verbatim -> {
                digits(text.text)
            }

            is LocalizedText.Bilingual -> {
                digits(text.el + " " + text.en)
            }
        }

    /** The day of a date, or the years of a span. */
    private fun calendarNumbers(text: LocalizedText.CalendarText): List<Int> =
        when (text) {
            is LocalizedText.Day -> {
                listOf(text.date.dayOfMonth)
            }

            is LocalizedText.DayMonth -> {
                listOf(text.date.dayOfMonth)
            }

            is LocalizedText.LongDay -> {
                listOf(text.date.dayOfMonth)
            }

            is LocalizedText.MonthSpan -> {
                listOf(text.start.atZone(text.zone).year, text.end.atZone(text.zone).year)
            }

            is LocalizedText.MonthYear -> {
                listOf(text.month.year)
            }

            is LocalizedText.DateTime -> {
                listOf(text.instant.atZone(text.zone).dayOfMonth)
            }

            is LocalizedText.WeekdayName, is LocalizedText.WeekdayTime -> {
                emptyList()
            }
        }

    private fun digits(text: String): List<Int> =
        Regex("\\d+").findAll(text).mapNotNull { it.value.toIntOrNull() }.toList()
}

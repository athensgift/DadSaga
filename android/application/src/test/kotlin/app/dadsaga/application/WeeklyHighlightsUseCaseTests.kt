package app.dadsaga.application

import app.dadsaga.application.WeeklyHighlights.QuestSlot
import app.dadsaga.domain.BossFight
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.FirstMoment
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Quest
import app.dadsaga.domain.Skill
import app.dadsaga.domain.UserCalendar
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID

/**
 * The Swift core's `WeeklyHighlightsUseCaseTests` ("GetWeeklyHighlightsUseCase"). Its `AppLinkTests` are
 * `AppLinkTests.kt`'s already. The lunar calendars' case checks the Gregorian age alone: Android's [UserCalendar]
 * has no calendar system (contract/README.md, "One calendar system").
 */
class WeeklyHighlightsUseCaseTests {
    companion object {
        val text = LocalizedText(el = "x", en = "x")

        /** UTC, weeks from Monday. */
        val calendar = UserCalendar(ZoneOffset.UTC, DayOfWeek.MONDAY)

        fun date(
            year: Int,
            month: Int,
            day: Int,
            hour: Int = 12,
        ): Instant = LocalDateTime.of(year, month, day, hour, 0).toInstant(ZoneOffset.UTC)

        val catalog =
            ContentCatalog(
                worlds =
                    listOf(
                        World("w1", 1, text, text, WorldSpan.Months(min = 0, max = 8)),
                        World("w2", 2, text, text, WorldSpan.Months(min = 9, max = 24)),
                    ),
                quests =
                    listOf(
                        Quest("q1", "w1", text, text, Skill.CARE, xp = 15, minAgeMonths = 0),
                        Quest("q2", "w2", text, text, Skill.PLAY, xp = 15, minAgeMonths = 9),
                    ),
                bosses =
                    listOf(
                        BossFight("b1", "w1", text, text, emptyList(), text, Skill.CARE, xp = 100, minAgeMonths = 0),
                    ),
                firsts =
                    listOf(
                        FirstMoment("f1", 1, "👣", text, xp = 30, companionTrait = null),
                        FirstMoment("f2", 2, "🗣️", text, xp = 30, companionTrait = null),
                    ),
            )

        /** World 0 before birth, then the same worlds of months. */
        val catalogFromBeforeBirth =
            ContentCatalog(
                worlds = listOf(World("w0", 0, text, text, WorldSpan.BeforeBirth)) + catalog.worlds,
                quests = listOf(Quest("q0", "w0", text, text, Skill.CARE, xp = 15, minAgeMonths = 0)) + catalog.quests,
                bosses = emptyList(),
                firsts = emptyList(),
            )
    }

    /** Wednesday; the week runs from Monday 16 to Monday 23 November 2026. */
    private val today = date(2026, 11, 18)

    /** Eight months old on Monday 16 (world 1), nine on Thursday 19 (world 2). */
    private val baby = Child(name = "Lena", birthDay = CalendarDay.of(date(2026, 2, 19, 0), ZoneOffset.UTC))
    private val toddler = Child(name = "Nikos", birthDay = CalendarDay.of(date(2025, 1, 1), ZoneOffset.UTC))
    private val profiles = SpyProfileRepository()
    private val progress = SpyProgressRepository()
    private val photos = SpyPhotoStore()

    private fun sut(content: ContentCatalog = catalog) =
        DefaultGetWeeklyHighlightsUseCase(StubContentRepository(content), profiles, progress, photos) { calendar }

    private fun onboard(children: List<Child>) = profiles.seed(profile(children))

    @Test
    fun `given no profile yet, when executing, then there is nothing to show`() =
        runTest {
            assertNull(sut().execute(null, today, photoMaxPixelSize = null))
        }

    @Test
    fun `given a child that left the family, when executing, then the first child is shown`() =
        runTest {
            onboard(listOf(toddler, baby))

            val highlights = sut().execute(UUID.randomUUID(), today, photoMaxPixelSize = null)

            assertEquals(toddler, highlights?.child)
            assertEquals(2, highlights?.childCount)
        }

    @Test
    fun `given a birthday in the middle of the week, when executing, then the quest is still from the week's start`() =
        runTest {
            onboard(listOf(baby))

            val thursday = sut().execute(baby.id, date(2026, 11, 19), photoMaxPixelSize = null)

            assertEquals(QuestSlot.Suggested(catalog.quests[0], isDone = false), thursday?.quest)
            assertEquals(date(2026, 11, 23, 0), thursday?.validUntil)
        }

    @ParameterizedTest
    @ValueSource(ints = [16, 18, 22])
    fun `given a baby born in the middle of the week, when executing, then the week's quest is for after the birth`(
        dayOfMonth: Int,
    ) = runTest {
        // The week began on Monday 16, before the birth on Wednesday 18.
        onboard(listOf(Child(name = "Lena", birthDay = day(2026, 11, 18))))

        val highlights = sut(catalogFromBeforeBirth).execute(null, date(2026, 11, dayOfMonth), photoMaxPixelSize = null)

        assertEquals("q1", (highlights?.quest as? QuestSlot.Suggested)?.quest?.id)
    }

    @Test
    fun `given the quest was done with this child this week, when executing, then it is marked done`() =
        runTest {
            val baby = Child(name = "Lena", birthDay = CalendarDay.of(date(2026, 6, 1), ZoneOffset.UTC))
            onboard(listOf(baby, toddler))
            progress.add(event(ProgressEvent.Kind.Quest("q1"), toddler.id, today))
            val highlights = sut().execute(baby.id, today, photoMaxPixelSize = null)
            assertEquals(QuestSlot.Suggested(catalog.quests[0], isDone = false), highlights?.quest)

            progress.add(event(ProgressEvent.Kind.Quest("q1"), baby.id, date(2026, 11, 16)))

            val done = sut().execute(baby.id, today, photoMaxPixelSize = null)
            assertEquals(QuestSlot.Suggested(catalog.quests[0], isDone = true), done?.quest)
        }

    @Test
    fun `given the partner's quest and first, when executing, then the quest isn't done and the moment shows`() =
        runTest {
            val baby = Child(name = "Lena", birthDay = CalendarDay.of(date(2026, 6, 1), ZoneOffset.UTC))
            onboard(listOf(baby))
            progress.add(event(ProgressEvent.Kind.Quest("q1"), baby.id, date(2026, 11, 16), authorID = partner))
            progress.add(event(ProgressEvent.Kind.First("f1"), baby.id, date(2026, 11, 17), authorID = partner))

            val highlights = sut().execute(baby.id, today, photoMaxPixelSize = null)

            assertEquals(QuestSlot.Suggested(catalog.quests[0], isDone = false), highlights?.quest)
            assertEquals(partner, highlights?.latestMoment?.authorID)
        }

    @Test
    fun `given a child older than every world, when executing, then adventures are coming and the moment stays`() =
        runTest {
            val older = Child(name = "Eleni", birthDay = CalendarDay.of(date(2020, 1, 1), ZoneOffset.UTC))
            onboard(listOf(older))
            progress.add(event(ProgressEvent.Kind.First("f1"), older.id, date(2021, 5, 1)))

            val highlights = sut().execute(older.id, today, photoMaxPixelSize = null)

            assertEquals(QuestSlot.ComingSoon, highlights?.quest)
            assertEquals("f1", highlights?.latestMoment?.first?.id)
        }

    @Test
    fun `given moments of several children, when executing, then only this child's newest one is shown`() =
        runTest {
            onboard(listOf(toddler, baby))
            progress.add(event(ProgressEvent.Kind.First("f1"), toddler.id, date(2026, 1, 1)))
            progress.add(event(ProgressEvent.Kind.First("f2"), toddler.id, date(2026, 6, 1)))
            progress.add(event(ProgressEvent.Kind.First("f1"), baby.id, date(2026, 11, 1)))

            val highlights = sut().execute(toddler.id, today, photoMaxPixelSize = null)

            assertEquals("f2", highlights?.latestMoment?.first?.id)
        }

    @Test
    fun `given a moment with two photos, when a thumbnail is asked for, then only the cover's thumbnail is loaded`() =
        runTest {
            onboard(listOf(toddler))
            val cover = photos.save("jpeg".toByteArray())
            val other = photos.save("other".toByteArray())
            progress.add(
                ProgressEvent(
                    authorID = testDad,
                    kind = ProgressEvent.Kind.First("f1"),
                    childID = toddler.id,
                    date = date(2026, 6, 1),
                    photoIDs = listOf(cover, other),
                ),
            )

            val withPhoto = sut().execute(toddler.id, today, photoMaxPixelSize = 600)
            val without = sut().execute(toddler.id, today, photoMaxPixelSize = null)

            assertArrayEquals("thumb600:jpeg".toByteArray(), withPhoto?.momentPhoto)
            assertNull(without?.momentPhoto)
        }

    @Test
    fun `given a moment whose photo is gone, when executing, then the moment is shown without a photo`() =
        runTest {
            onboard(listOf(toddler))
            progress.add(
                ProgressEvent(
                    authorID = testDad,
                    kind = ProgressEvent.Kind.First("f1"),
                    childID = toddler.id,
                    date = date(2026, 6, 1),
                    photoIDs = listOf("gone"),
                ),
            )

            val highlights = sut().execute(toddler.id, today, photoMaxPixelSize = 600)

            assertEquals("f1", highlights?.latestMoment?.first?.id)
            assertNull(highlights?.momentPhoto)
        }

    @Test
    fun `given 8 Gregorian months and 27 days, when picking the quest, then it comes from the Gregorian age`() =
        runTest {
            // 8 Gregorian months and 27 days on Monday 16 November: more than nine lunar months.
            onboard(listOf(Child(name = "Lena", birthDay = day(2026, 2, 20))))

            val highlights = sut().execute(null, today, photoMaxPixelSize = null)

            assertEquals("q1", (highlights?.quest as? QuestSlot.Suggested)?.quest?.id)
        }
}

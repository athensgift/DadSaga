package app.dadsaga.widget

import app.dadsaga.application.AppLink
import app.dadsaga.application.DefaultGetWeeklyHighlightsUseCase
import app.dadsaga.application.GetWeeklyHighlightsUseCase
import app.dadsaga.application.ProfileRepository
import app.dadsaga.application.SpyPhotoStore
import app.dadsaga.application.SpyProfileRepository
import app.dadsaga.application.SpyProgressRepository
import app.dadsaga.application.StubContentRepository
import app.dadsaga.application.UnreadableProfiles
import app.dadsaga.application.event
import app.dadsaga.application.profile
import app.dadsaga.application.testDad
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
import app.dadsaga.localization.Strings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/** What one widget reads, over the use case the app runs (ADR-0114 §7). */
class HomeWidgetSourceTests {
    private val now = Instant.parse("2026-11-18T12:00:00Z")
    private val nikos = Child(name = "Νίκος", birthDay = CalendarDay.of(2026, 6, 1))
    private val lena = Child(name = "Λένα", birthDay = CalendarDay.of(2026, 5, 1))
    private val text = LocalizedText(el = "x", en = "x")
    private val catalog =
        ContentCatalog(
            worlds = listOf(World("w1", 1, text, text, WorldSpan.Months(min = 0, max = 24))),
            quests = listOf(Quest("q1", "w1", text, text, Skill.CARE, xp = 15, minAgeMonths = 0)),
            bosses = emptyList(),
            firsts = listOf(FirstMoment("f1", 1, "👣", text, xp = 30, companionTrait = null)),
        )
    private val profiles = SpyProfileRepository()
    private val progress = SpyProgressRepository()
    private val photos = SpyPhotoStore()

    private fun source(profiles: ProfileRepository = this.profiles) =
        source(
            DefaultGetWeeklyHighlightsUseCase(StubContentRepository(catalog), profiles, progress, photos) {
                UserCalendar(ZoneOffset.UTC, DayOfWeek.MONDAY)
            },
        )

    private fun source(getHighlights: GetWeeklyHighlightsUseCase) =
        HomeWidgetSource(getHighlights, HomeWidgetPresenter { ZoneOffset.UTC }) { now }

    private suspend fun HomeWidgetSource.tiles(choice: WidgetChoice): HomeWidgetContent.Tiles {
        val loaded = load(choice)
        assertNull(loaded.retryAt)
        return loaded.content as HomeWidgetContent.Tiles
    }

    private val message = HomeWidgetContent.Message(Strings.openDadsagaToStartThe)

    @Test
    fun `given two children, when a widget chose the second, then it shows the second and another widget the first`() =
        runTest {
            profiles.seed(profile(listOf(nikos, lena)))

            assertEquals(lena.name, source().tiles(WidgetChoice(lena.id)).childName)
            assertEquals(nikos.name, source().tiles(WidgetChoice()).childName)
        }

    @Test
    fun `given the chosen child is removed, when loading, then the first shows, and the chosen one once back`() =
        runTest {
            val choice = WidgetChoice(lena.id)
            profiles.seed(profile(listOf(nikos)))
            assertEquals(AppLink.Quest("q1", nikos.id), source().tiles(choice).quest.link)

            profiles.seed(profile(listOf(nikos, lena)))

            assertEquals(AppLink.Quest("q1", lena.id), source().tiles(choice).quest.link)
        }

    @Test
    fun `given the dad started over, when loading, then the message shows, and his new family's first child after`() =
        runTest {
            val choice = WidgetChoice(lena.id)
            assertEquals(HomeWidgetSource.Loaded(message, retryAt = null), source().load(choice))

            val newChild = Child(name = "Άννα", birthDay = CalendarDay.of(2026, 7, 1))
            profiles.seed(profile(listOf(newChild)))

            assertEquals(AppLink.Quest("q1", newChild.id), source().tiles(choice).quest.link)
        }

    @Test
    fun `given the quest is done, then undone, when loading each time, then the widget follows`() =
        runTest {
            profiles.seed(profile(listOf(nikos)))
            assertNull(source().tiles(WidgetChoice()).quest.doneText)

            val done = event(ProgressEvent.Kind.Quest("q1"), nikos.id, now)
            progress.add(done)
            assertEquals(Strings.doneThisWeek, source().tiles(WidgetChoice()).quest.doneText)

            progress.delete(done.id)
            assertNull(source().tiles(WidgetChoice()).quest.doneText)
        }

    @Test
    fun `given a moment with a photo, when the photo is turned off, then none is asked for or shown`() =
        runTest {
            profiles.seed(profile(listOf(nikos)))
            val photo = photos.save(byteArrayOf(1, 2, 3))
            progress.add(
                ProgressEvent(
                    authorID = testDad,
                    kind = ProgressEvent.Kind.First("f1"),
                    childID = nikos.id,
                    date = now,
                    photoIDs = listOf(photo),
                ),
            )
            assertNotNull(source().tiles(WidgetChoice()).moment.photo)
            assertNull(source().tiles(WidgetChoice(showsPhoto = false)).moment.photo)

            val asked = mutableListOf<Int?>()
            val spy =
                object : GetWeeklyHighlightsUseCase {
                    override suspend fun execute(
                        childID: UUID?,
                        date: Instant,
                        photoMaxPixelSize: Int?,
                    ) = null.also { asked += photoMaxPixelSize }
                }
            source(spy).load(WidgetChoice())
            source(spy).load(WidgetChoice(showsPhoto = false))

            assertEquals(listOf(HomeWidgetPresenter.PHOTO_MAX_PIXEL_SIZE, null), asked)
        }

    @Test
    fun `given the store can't be read, when loading, then the message shows and it is tried again in an hour`() =
        runTest {
            val loaded = source(UnreadableProfiles()).load(WidgetChoice())

            assertEquals(HomeWidgetSource.Loaded(message, retryAt = Instant.parse("2026-11-18T13:00:00Z")), loaded)
        }

    @Test
    fun `given the load is cancelled, when loading, then it is no failed read`() =
        runTest {
            val cancelled =
                object : GetWeeklyHighlightsUseCase {
                    override suspend fun execute(
                        childID: UUID?,
                        date: Instant,
                        photoMaxPixelSize: Int?,
                    ) = throw CancellationException("a newer refresh")
                }
            try {
                source(cancelled).load(WidgetChoice())
                fail<Unit>("It answered.")
            } catch (expected: CancellationException) {
                assertEquals("a newer refresh", expected.message)
            }
        }
}

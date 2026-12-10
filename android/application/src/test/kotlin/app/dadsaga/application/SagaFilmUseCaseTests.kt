package app.dadsaga.application

import app.dadsaga.domain.ChildAge
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.SagaCredits
import app.dadsaga.domain.SagaPeriod
import app.dadsaga.domain.SagaScene
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

/** The Swift core's `SagaFilmUseCaseTests` and Kotlin's own. */
class SagaFilmUseCaseTests {
    private val fixture = SagaFilmFixture()
    private val anna = fixture.anna
    private val niko = fixture.niko
    private val quest = ProgressEvent.Kind.Quest("q1")
    private val boss = ProgressEvent.Kind.Boss("b1")
    private val walk = ProgressEvent.Kind.First("f-walk")

    private suspend fun film(
        childID: UUID? = null,
        period: SagaPeriod? = null,
        months: Long = 26,
        days: Long = 0,
        standing: StandingRepository = InMemoryStanding(),
    ): SagaFilm = checkNotNull(fixture.sut(standing = standing).execute(childID, period, fixture.date(months, days)))

    @Test
    fun `Given the partner's entries, when reading the film, then they play, the hero and medals are the dad's`() =
        runTest {
            fixture.family()
            fixture.record(quest, months = 1)
            val theirs =
                listOf(
                    event(boss, anna.id, fixture.date(10), authorID = partner),
                    event(walk, anna.id, fixture.date(11), authorID = partner),
                )
            theirs.forEach { fixture.progress.add(it) }

            val film = film(anna.id, SagaPeriod.Everything)

            val played = film.storyboard.scenes.mapNotNull { (it.kind as? SagaScene.Kind.Entry)?.entry?.id }
            assertEquals(theirs.map { it.id }, played)
            assertEquals(listOf("f-walk"), film.childFirsts.map { it.id })
            assertEquals("t1", film.title?.id)
            assertEquals(0, film.medalCount)
            assertEquals(
                credits(questsDone = 1, bossesBeaten = 0),
                film.storyboard.scenes
                    .last()
                    .kind,
            )
        }

    @Test
    fun `Given nothing stored, when reading the film, then it shows its dates, and once turned off it doesn't`() =
        runTest {
            fixture.family()
            assertTrue(film().showsDates)

            DefaultSetSagaFilmDatesUseCase(fixture.choices).execute(false)

            assertFalse(film().showsDates)
        }

    @Test
    fun `Given no track chosen, when reading the film, then it offers every track in order and has the first`() =
        runTest {
            fixture.family()

            val film = film()

            assertEquals(listOf(SagaFilmFixture.music, SagaFilmFixture.lullaby), film.soundtracks)
            assertEquals(SagaFilmFixture.music, film.soundtrack)
        }

    @Test
    fun `Given a track chosen, when reading the film, then it is the film's music`() =
        runTest {
            fixture.family()

            DefaultSetSagaFilmMusicUseCase(fixture.choices).execute("lullaby")

            assertEquals(SagaFilmFixture.lullaby, film().soundtrack)
        }

    @Test
    fun `Given a chosen track no longer bundled, when reading the film, then it has the first`() =
        runTest {
            fixture.family()

            DefaultSetSagaFilmMusicUseCase(fixture.choices).execute("gone")

            assertEquals(SagaFilmFixture.music, film().soundtrack)
        }

    /** Kotlin only (ADR-0087 §4): he chooses and closes the sheet. It fails with a save out of `NonCancellable`. */
    @Test
    fun `Given choices cancelled as they are written, when they end, then both are remembered`() =
        runTest {
            val choices = fixture.choices
            val dates =
                launch(start = CoroutineStart.UNDISPATCHED) { DefaultSetSagaFilmDatesUseCase(choices).execute(false) }
            val music =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    DefaultSetSagaFilmMusicUseCase(choices).execute("lullaby")
                }
            assertTrue(choices.showsDates())
            assertNull(choices.soundtrackID())

            dates.cancelAndJoin()
            music.cancelAndJoin()

            assertFalse(choices.showsDates())
            assertEquals("lullaby", choices.soundtrackID())
        }

    /** With no music either: the family is read first, as Swift's `guard` returns before awaiting the tracks. */
    @Test
    fun `Given no family yet, when reading the film, then there is none`() =
        runTest {
            assertNull(fixture.sut().execute(null, null, fixture.date(26)))
            assertNull(fixture.sut(soundtracks = emptyList()).execute(null, null, fixture.date(26)))
        }

    @Test
    fun `Given no choice, or a child no longer in the family, when reading the film, then it is about the first`() =
        runTest {
            fixture.family()

            assertEquals(anna, film(null, SagaPeriod.Everything).child)
            assertEquals(anna, film(UUID.randomUUID(), SagaPeriod.Everything).child)
            assertEquals(niko, film(niko.id, SagaPeriod.Everything).child)
        }

    @Test
    fun `Given the second birthday a few days ago, when reading the film with no period, then it tells that year`() =
        runTest {
            fixture.family()
            fixture.record(quest, months = 18)

            assertEquals(SagaPeriod.Year(2), film(months = 24, days = 5).period)
        }

    @Test
    fun `Given no occasion today, or a period not started, when reading the film, then it tells everything`() =
        runTest {
            fixture.family()
            fixture.record(quest, months = 18)

            assertEquals(SagaPeriod.Everything, film(months = 40).period)
            assertEquals(SagaPeriod.Everything, film(period = SagaPeriod.Year(9)).period)
        }

    @Test
    fun `Given gear and firsts earned after the first year, when reading its film, then hero and child are as then`() =
        runTest {
            fixture.family()
            fixture.record(quest, months = 3)
            fixture.record(boss, months = 14)
            fixture.record(walk, months = 13)

            val film = film(period = SagaPeriod.Year(1))
            val everything = film(period = SagaPeriod.Everything)

            assertEquals(listOf("g-cloth"), film.equippedGear.map { it.id })
            assertEquals(0, film.medalCount)
            assertTrue(film.childFirsts.isEmpty())
            assertEquals(ChildAge.Months(11), film.storyboard.childAge)
            assertEquals(listOf("g-hat"), everything.equippedGear.map { it.id })
            assertEquals(listOf("f-walk"), everything.childFirsts.map { it.id })
            assertEquals(1, everything.medalCount)
        }

    @Test
    fun `Given a title kept above what the entries reach, when reading films, then a past one has its title then`() =
        runTest {
            fixture.family()
            fixture.record(quest, months = 3)
            fixture.record(boss, months = 14)
            val standing = InMemoryStanding(KeptStanding(titleID = "t2", seenTitleID = "t2"))
            // Only the quest is left: the boss's entry was deleted after it brought t2.
            fixture.progress.delete(
                fixture.progress
                    .fetchEvents()
                    .last()
                    .id,
            )

            val yearOne = film(period = SagaPeriod.Year(1), standing = standing)
            val everything = film(period = SagaPeriod.Everything, standing = standing)

            assertEquals("t1", yearOne.title?.id)
            assertEquals("t2", everything.title?.id)
            assertEquals(listOf("g-hat"), everything.equippedGear.map { it.id })
        }

    @Test
    fun `Given gear, a medal and a first from year one, when reading the third year's film, then they all show`() =
        runTest {
            fixture.family()
            fixture.record(quest, months = 3)
            fixture.record(boss, months = 10)
            fixture.record(walk, months = 11)
            fixture.record(quest, months = 25)

            val film = film(period = SagaPeriod.Year(3))

            assertEquals(SagaPeriod.Year(3), film.period)
            assertEquals(listOf("g-hat"), film.equippedGear.map { it.id })
            assertEquals(1, film.medalCount)
            assertEquals(listOf("f-walk"), film.childFirsts.map { it.id })
            assertEquals(ChildAge.Months(26), film.storyboard.childAge)
        }

    @Test
    fun `Given a boss and a first with Niko, when reading Anna's film, then the medal shows, the first doesn't`() =
        runTest {
            fixture.family()
            fixture.record(quest, months = 3)
            fixture.record(boss, months = 10, child = niko)
            fixture.record(walk, months = 11, child = niko)

            val film = film(anna.id, SagaPeriod.Everything)

            assertEquals(1, film.medalCount)
            assertTrue(film.childFirsts.isEmpty())
        }

    @Test
    fun `Given quests in two years and another child's, when reading a year's film, then credits count that year`() =
        runTest {
            fixture.family()
            fixture.record(quest, months = 2)
            fixture.record(quest, months = 5)
            fixture.record(quest, months = 15)
            fixture.record(quest, months = 6, child = niko)

            val film = film(anna.id, SagaPeriod.Year(1))

            assertEquals(
                credits(questsDone = 2, bossesBeaten = 0),
                film.storyboard.scenes
                    .last()
                    .kind,
            )
            assertEquals(
                listOf(
                    SagaPeriod.Year(1),
                    SagaPeriod.Year(2),
                    SagaPeriod.World("w1"),
                    SagaPeriod.World("w2"),
                    SagaPeriod.Everything,
                ),
                film.availablePeriods,
            )
            assertEquals(SagaFilmFixture.music, film.soundtrack)
        }

    /** Kotlin only: as home's, the zone is read on every call. The second birthday has come in Athens, not in UTC. */
    @Test
    fun `Given the zone changes, when reading the film twice at one instant, then each tells its zone's occasion`() =
        runTest {
            fixture.family()
            fixture.record(quest, months = 18)
            var zone: ZoneId = ZoneId.of("Europe/Athens")
            val sut = fixture.sut(timeZone = { zone })
            val instant = fixture.date(24).minusSeconds(3_600)

            assertEquals(SagaPeriod.Year(2), sut.execute(null, null, instant)?.period)
            zone = ZoneOffset.UTC
            assertEquals(SagaPeriod.Everything, sut.execute(null, null, instant)?.period)
        }

    @Test
    fun `Given no bundled music, when reading the film, then it fails as broken, not as an empty saga`() =
        runTest {
            fixture.family()

            val thrown =
                assertThrows<SagaFilmException> {
                    fixture.sut(soundtracks = emptyList()).execute(null, null, fixture.date(26))
                }

            assertEquals(SagaFilmError.NoSoundtrack, thrown.error)
        }

    private fun credits(
        questsDone: Int,
        bossesBeaten: Int,
    ) = SagaScene.Kind.Credits(SagaCredits(questsDone, bossesBeaten))
}

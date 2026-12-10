package app.dadsaga.application

import app.dadsaga.domain.Audience
import app.dadsaga.domain.BossFight
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadTitle
import app.dadsaga.domain.GearItem
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Quest
import app.dadsaga.domain.SagaOccasion
import app.dadsaga.domain.SagaPeriod
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkillCurve
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

/** The Swift core's `HomeOverviewUseCaseTests`. */
class HomeOverviewUseCaseTests {
    private val text = Stub.text
    private val swamp = World("w1", 1, text, text, WorldSpan.Months(min = 0, max = 8))
    private val plains = World("w2", 2, text, text, WorldSpan.Months(min = 9, max = 24))
    private val catalog =
        ContentCatalog(
            worlds = listOf(swamp, plains),
            quests =
                listOf(
                    Quest("q-evergreen", "w1", text, text, Skill.CARE, xp = 20, minAgeMonths = 0, isEvergreen = true),
                    Quest("q-swamp", "w1", text, text, Skill.CARE, xp = 20, minAgeMonths = 0),
                    Quest("q-plains", "w2", text, text, Skill.PLAY, xp = 20, minAgeMonths = 9),
                    Quest("q-later", "w2", text, text, Skill.PLAY, xp = 20, minAgeMonths = 20),
                ),
            bosses =
                listOf(
                    boss("b-swamp", "w1", minAgeMonths = 0),
                    boss("b-plains", "w2", minAgeMonths = 9),
                    boss("b-together", "w2", minAgeMonths = 9, onlyFor = setOf(Audience.YOUNGER_SIBLING)),
                ),
            firsts = emptyList(),
            gear =
                listOf(
                    GearItem("g-cloth", Skill.CARE, "burpCloth", text),
                    GearItem("g-duck", Skill.PLAY, "duck", text),
                ),
            titles =
                listOf(
                    DadTitle("t0", order = 0, minCards = 0, minXP = 0, name = text),
                    DadTitle("t1", order = 1, minCards = 1, minXP = 20, gearIDs = listOf("g-cloth"), name = text),
                    DadTitle("t2", order = 2, minCards = 50, minXP = 5000, gearIDs = listOf("g-duck"), name = text),
                ),
            skillCurves = Skill.entries.map { SkillCurve(it, halfGrownXP = 100) },
        )

    private fun boss(
        id: String,
        worldID: String,
        minAgeMonths: Int,
        onlyFor: Set<Audience> = emptySet(),
    ) = BossFight(
        id,
        worldID,
        text,
        text,
        emptyList(),
        text,
        Skill.CARE,
        xp = 100,
        minAgeMonths = minAgeMonths,
        onlyFor = onlyFor,
    )

    private val today: Instant = Instant.ofEpochSecond(400L * 86_400)
    private val baby = Child(name = "Νίκος", birthDay = daysBefore(60))
    private val toddler = Child(name = "Ελένη", birthDay = daysBefore(365))
    private val profiles = SpyProfileRepository()
    private val progress = SpyProgressRepository()
    private val outfit = SpyOutfitRepository()
    private val offers = FakeSagaOffers()

    private val sut: DefaultGetHomeOverviewUseCase
        get() =
            DefaultGetHomeOverviewUseCase(
                contentRepository = StubContentRepository(catalog),
                profileRepository = profiles,
                progressRepository = progress,
                outfitRepository = outfit,
                standingRepository = InMemoryStanding(),
                sagaOfferRepository = offers,
                timeZone = { ZoneOffset.UTC },
            )

    private fun daysBefore(days: Long): CalendarDay = CalendarDay.of(today.minus(Duration.ofDays(days)), ZoneOffset.UTC)

    private fun family(children: List<Child>) = profiles.seed(profile(children))

    private suspend fun home(
        childID: UUID? = null,
        worldID: String? = null,
    ): HomeOverview = checkNotNull(sut.execute(childID, worldID, today))

    @Test
    fun `Given no family yet, when reading home, then there is nothing to show`() =
        runTest {
            assertNull(sut.execute(null, null, today))
        }

    @Test
    fun `Given two children and no choice, or a child who left, when reading home, then the first shows`() =
        runTest {
            family(listOf(baby, toddler))

            assertEquals(baby, home().child)
            assertEquals(baby, home(childID = UUID.randomUUID()).child)
        }

    @Test
    fun `Given a world chosen for a child who left, when reading home, then the first child's own world shows`() =
        runTest {
            family(listOf(baby))

            val overview = home(childID = UUID.randomUUID(), worldID = "w2")

            assertEquals(baby, overview.child)
            assertTrue(overview.isShowingCurrentWorld)
        }

    @Test
    fun `Given a toddler, when reading home, then the current world's quests for the age and the evergreen show`() =
        runTest {
            family(listOf(baby, toddler))

            val overview = home(childID = toddler.id)

            assertEquals(toddler, overview.child)
            assertEquals(plains, overview.shownWorld)
            assertTrue(overview.isShowingCurrentWorld)
            assertEquals(listOf("q-plains", "q-evergreen"), overview.quests.map { it.id })
            assertEquals(listOf("b-plains", "b-together"), overview.bosses.map { it.id })
        }

    @Test
    fun `Given an earlier world chosen on the map, when reading home, then that world's quests and bosses show`() =
        runTest {
            family(listOf(toddler))

            val overview = home(worldID = "w1")

            assertEquals(swamp, overview.shownWorld)
            assertFalse(overview.isShowingCurrentWorld)
            assertEquals(listOf("q-evergreen", "q-swamp"), overview.quests.map { it.id })
            assertEquals(listOf("b-swamp"), overview.bosses.map { it.id })
        }

    @Test
    fun `Given a world not reached yet, when reading home, then it shows, ahead, with all its cards (ADR-0061)`() =
        runTest {
            family(listOf(baby))

            val overview = home(worldID = "w2")

            assertEquals(plains, overview.shownWorld)
            assertFalse(overview.isShowingCurrentWorld)
            assertTrue(overview.isShowingWorldAhead)
            assertEquals(listOf("q-plains", "q-later", "q-evergreen"), overview.quests.map { it.id })
            assertEquals(listOf("b-plains"), overview.bosses.map { it.id })
        }

    @Test
    fun `Given a world the catalog doesn't have, when reading home, then the current world shows, not ahead`() =
        runTest {
            family(listOf(baby))

            val overview = home(worldID = "w9")

            assertEquals(swamp, overview.shownWorld)
            assertTrue(overview.isShowingCurrentWorld)
            assertFalse(overview.isShowingWorldAhead)
        }

    @Test
    fun `Given earned gear, when reading home, then the hero wears it unless the dad chose nothing there`() =
        runTest {
            family(listOf(baby))
            progress.add(event(ProgressEvent.Kind.Quest("q-swamp"), baby.id, today))

            assertEquals(listOf("g-cloth"), home().equippedGear.map { it.id })

            outfit.setChoice(OutfitChoice.Hidden, Skill.CARE)
            assertTrue(home().equippedGear.isEmpty())
        }

    @Test
    fun `Given a care quest and a care boss, when reading either child's home, then care has grown, the rest not`() =
        runTest {
            family(listOf(baby, toddler))
            assertEquals(listOf(0.0, 0.0, 0.0, 0.0), home().skills.map { it.value })

            progress.add(event(ProgressEvent.Kind.Quest("q-swamp"), baby.id, today))
            progress.add(event(ProgressEvent.Kind.Boss("b-plains"), toddler.id, today))

            // The skills are the dad's, from every child: the same on either child's home (ADR-0012).
            for (child in listOf(baby, toddler)) {
                val skills = home(childID = child.id).skills
                assertEquals(listOf(Skill.CARE, Skill.PLAY, Skill.PATIENCE, Skill.RESILIENCE), skills.map { it.skill })
                assertEquals(120.0 / 220.0, skills[0].value, 1e-6)
                assertTrue(skills.drop(1).all { it.value == 0.0 })
            }
        }

    @Test
    fun `Given one child or two, when reading home in the plains, then a sibling boss shows only with two`() =
        runTest {
            family(listOf(toddler))
            assertEquals(listOf("b-plains"), home().bosses.map { it.id })

            family(listOf(toddler, baby))
            assertEquals(listOf("b-plains", "b-together"), home(childID = toddler.id).bosses.map { it.id })
        }

    @Test
    fun `Given a child older than every world, when reading home with or without a world, then the choice decides`() =
        runTest {
            family(listOf(Child(name = "Άννα", birthDay = daysBefore(3 * 365))))

            val current = home()
            assertTrue(current.adventure.isBeyondContent)
            assertNull(current.shownWorld)
            assertTrue(current.isShowingCurrentWorld)
            assertTrue(current.quests.isEmpty())

            val chosen = home(worldID = "w1")
            assertEquals(swamp, chosen.shownWorld)
            assertFalse(chosen.isShowingCurrentWorld)
            assertEquals(listOf("b-swamp"), chosen.bosses.map { it.id })
        }

    @Test
    fun `Given a boss beaten with one child, when reading each child's home, then only that child's has it`() =
        runTest {
            family(listOf(baby, toddler))
            progress.add(event(ProgressEvent.Kind.Boss("b-plains"), toddler.id, today))

            assertEquals(setOf("b-plains"), home(childID = toddler.id).defeatedBossIDs)
            assertTrue(home(childID = baby.id).defeatedBossIDs.isEmpty())
        }

    @Test
    fun `Given no events, when reading home, then the dad has 0 XP, the first title and no card`() =
        runTest {
            family(listOf(baby))

            val overview = home()

            assertEquals(0, overview.progress.totalXP)
            assertEquals("t0", overview.standing.title?.id)
            assertNull(overview.standing.news)
        }

    // The film offer

    /** Turned one [days] ago. */
    private fun oneYearOld(
        days: Long,
        name: String = "Άννα",
    ) = Child(name = name, birthDay = daysBefore(365 + days))

    private fun quest(
        child: Child,
        daysAgo: Long,
    ) = event(ProgressEvent.Kind.Quest("q-swamp"), child.id, today.minus(Duration.ofDays(daysAgo)))

    @Test
    fun `Given a first birthday five days ago and a quest in that year, when reading home, then its film is offered`() =
        runTest {
            val anna = oneYearOld(days = 5)
            family(listOf(anna))
            progress.add(quest(anna, daysAgo = 100))

            val offer = checkNotNull(home().sagaOffer)

            assertEquals(anna.id, offer.childID)
            assertEquals(SagaOccasion.Kind.Birthday(years = 1), offer.kind)
            assertEquals(SagaPeriod.Year(1), offer.period)
        }

    @Test
    fun `Given home shows the baby, when his sister had a birthday five days ago, then her film is offered anyway`() =
        runTest {
            val anna = oneYearOld(days = 5)
            family(listOf(baby, anna))
            progress.add(quest(anna, daysAgo = 100))

            val overview = home(childID = baby.id)

            assertEquals(baby, overview.child)
            assertEquals(anna.id, overview.sagaOffer?.childID)
        }

    @Test
    fun `Given the offer, when the dad answers it, then home no longer offers it`() =
        runTest {
            val anna = oneYearOld(days = 5)
            family(listOf(anna))
            progress.add(quest(anna, daysAgo = 100))
            val offer = checkNotNull(home().sagaOffer)

            DefaultAnswerSagaOfferUseCase(offers).execute(offer.id)

            assertNull(home().sagaOffer)
        }

    /** Kotlin only: he answers and leaves home at once. It fails if the answer is written out of `NonCancellable`. */
    @Test
    fun `Given an answer cancelled as it is written, when it ends, then it is remembered`() =
        runTest {
            val job =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    DefaultAnswerSagaOfferUseCase(offers).execute("lena/birthday/1")
                }
            assertEquals(emptySet<String>(), offers.answered)
            job.cancelAndJoin()

            assertEquals(setOf("lena/birthday/1"), offers.answered)
        }

    @Test
    fun `Given a birthday with nothing done in that year, or one 31 days ago, when reading home, then no offer`() =
        runTest {
            val anna = oneYearOld(days = 5)
            family(listOf(anna))
            assertNull(home().sagaOffer)

            // Done after the birthday: it belongs to the second year.
            progress.add(quest(anna, daysAgo = 2))
            assertNull(home().sagaOffer)

            val older = oneYearOld(days = 31, name = "Νίκος")
            family(listOf(older))
            progress.add(quest(older, daysAgo = 100))
            assertNull(home().sagaOffer)
        }

    @Test
    fun `Given a child who completes a world today, when home loads, then the new world and its offer show`() =
        runTest {
            val child = Child(name = "Νίκος", birthDay = day(2026, 1, 10))
            family(listOf(child))
            progress.add(
                event(ProgressEvent.Kind.Quest("q-swamp"), child.id, Instant.parse("2026-02-10T15:00:00Z")),
            )

            val overview = checkNotNull(sut.execute(null, null, Instant.parse("2026-10-10T09:00:00Z")))

            assertEquals(SagaOccasion.Kind.NewWorld(left = swamp), overview.sagaOffer?.kind)
            assertEquals(plains, overview.adventure.currentWorld)
        }

    /**
     * Kotlin only: Swift's `autoupdatingCurrent` follows the phone's zone; here the zone is read on every call. It
     * fails if the zone is read once, when the use case is made.
     */
    @Test
    fun `Given the zone changes, when reading home twice at one instant, then each read counts its own zone's day`() =
        runTest {
            family(listOf(Child(name = "Νίκος", birthDay = day(2025, 4, 15))))
            var zone: ZoneId = ZoneId.of("Europe/Athens")
            val sut =
                DefaultGetHomeOverviewUseCase(
                    StubContentRepository(catalog),
                    profiles,
                    progress,
                    outfit,
                    InMemoryStanding(),
                    offers,
                    timeZone = { zone },
                )
            val instant = Instant.parse("2026-01-14T22:30:00Z")

            val athens = checkNotNull(sut.execute(null, null, instant))
            assertEquals(day(2026, 1, 15), athens.today)
            assertEquals(plains, athens.shownWorld)

            zone = ZoneOffset.UTC
            val utc = checkNotNull(sut.execute(null, null, instant))
            assertEquals(day(2026, 1, 14), utc.today)
            assertEquals(swamp, utc.shownWorld)
        }

    /** Kotlin only: the profile is read first, as Swift's `guard` returns before awaiting the catalog. */
    @Test
    fun `Given no family and unreadable content, when reading home, then there is nothing to show, not an error`() =
        runTest {
            val unreadable = StubContentRepository(Result.failure(StubError()))
            val sut = DefaultGetHomeOverviewUseCase(unreadable, profiles, progress, outfit, InMemoryStanding(), offers)

            assertNull(sut.execute(null, null, today))
        }
}

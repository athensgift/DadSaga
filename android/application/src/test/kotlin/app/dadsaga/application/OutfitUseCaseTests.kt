package app.dadsaga.application

import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadTitle
import app.dadsaga.domain.GearItem
import app.dadsaga.domain.HeroClass
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Quest
import app.dadsaga.domain.Skill
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/** The Swift core's `OutfitUseCaseTests`: the wardrobe, and only earned items worn. */
class OutfitUseCaseTests {
    private val now = Instant.ofEpochSecond(1_000_000)
    private val repository = SpyOutfitRepository()
    private val progress = SpyProgressRepository()

    private fun getWardrobe(
        catalog: ContentCatalog = OutfitUseCaseTests.catalog,
        profiles: ProfileRepository = TheDad(),
    ) = DefaultGetWardrobeUseCase(StubContentRepository(catalog), profiles, progress, repository, InMemoryStanding())

    private fun set(catalog: ContentCatalog = OutfitUseCaseTests.catalog) =
        DefaultSetOutfitChoiceUseCase(
            StubContentRepository(catalog),
            TheDad(),
            progress,
            repository,
            InMemoryStanding(),
        )

    private suspend fun earnCloth() {
        progress.add(event(ProgressEvent.Kind.Quest("q1"), UUID.randomUUID(), now))
    }

    private suspend fun refused(
        skill: Skill,
        choice: OutfitChoice,
        catalog: ContentCatalog = OutfitUseCaseTests.catalog,
    ): OutfitError = assertThrows<OutfitException> { set(catalog).execute(skill, choice) }.error

    @Test
    fun `Given an item only the partner's entries reach, when the dad wears it, then it isn't his, nothing changes`() =
        runTest {
            progress.add(event(ProgressEvent.Kind.Quest("q1"), UUID.randomUUID(), now, authorID = partner))

            assertEquals(OutfitError.NotEarned("cloth"), refused(Skill.CARE, OutfitChoice.Item("cloth")))

            assertTrue(getWardrobe().execute().earned.isEmpty())
        }

    @Test
    fun `Given an earned item, when setting choices and reading the wardrobe, then automatic clears a slot`() =
        runTest {
            earnCloth()

            set().execute(Skill.CARE, OutfitChoice.Item("cloth"))
            assertEquals(listOf("cloth"), getWardrobe().execute().equipped.map { it.id })
            set().execute(Skill.PLAY, OutfitChoice.Hidden)
            val outfit = set().execute(Skill.CARE, OutfitChoice.Automatic)

            assertEquals(Outfit(mapOf(Skill.PLAY to OutfitChoice.Hidden)), outfit)
            assertEquals(outfit, getWardrobe().execute().outfit)
        }

    @Test
    fun `Given the dad's hero class, when reading the wardrobe, then it has it, a removed class shows as the first`() =
        runTest {
            val first = HeroClass("h-first", order = 1, title = text, tagline = text, look = "hero")
            val chef = HeroClass("h-x", order = 2, title = text, tagline = text, look = "chef")
            val catalog =
                ContentCatalog(emptyList(), emptyList(), emptyList(), emptyList(), heroClasses = listOf(chef, first))
            val profiles = SpyProfileRepository()
            val sut = getWardrobe(catalog, profiles)
            val child = Child(name = "Νίκος", birthDay = CalendarDay.of(now, ZoneOffset.UTC))

            profiles.seed(PlayerProfile(testDad, listOf(child), "h-x"))
            assertEquals("chef", sut.execute().hero?.look)

            profiles.seed(PlayerProfile(testDad, listOf(child), "h-gone"))
            assertEquals("hero", sut.execute().hero?.look)
        }

    @Test
    fun `Given an item not earned, of another slot or unknown, when wearing it, then it throws and nothing changes`() =
        runTest {
            earnCloth()

            assertEquals(OutfitError.NotEarned("golden"), refused(Skill.CARE, OutfitChoice.Item("golden")))
            assertEquals(OutfitError.NotEarned("cloth"), refused(Skill.PLAY, OutfitChoice.Item("cloth")))
            assertEquals(OutfitError.NotEarned("nope"), refused(Skill.CARE, OutfitChoice.Item("nope")))
            assertEquals(Outfit(), repository.fetchOutfit())
        }

    /** Kotlin only: only an item is checked, so clearing or hiding a slot reads nothing, even unreadable content. */
    @Test
    fun `Given content that can't be read, when hiding a slot or setting it back to automatic, then both save`() =
        runTest {
            val unreadable = StubContentRepository(Result.failure(StubError()))
            val sut = DefaultSetOutfitChoiceUseCase(unreadable, TheDad(), progress, repository, InMemoryStanding())

            assertEquals(Outfit(mapOf(Skill.PLAY to OutfitChoice.Hidden)), sut.execute(Skill.PLAY, OutfitChoice.Hidden))
            val outfit = sut.execute(Skill.PLAY, OutfitChoice.Automatic)

            assertEquals(Outfit(), outfit)
            assertEquals(Outfit(), repository.fetchOutfit())
        }

    /**
     * Kotlin only: an item is worn by its current id, as the Swift core compares `id ==`, while the wardrobe's
     * `isEarned` honours a former one. A port that used `has` in both would pass every other test.
     */
    @Test
    fun `Given an earned item asked for by its former id, when wearing it, then it isn't earned, nothing changes`() =
        runTest {
            val renamed =
                ContentCatalog(
                    worlds = catalog.worlds,
                    quests = catalog.quests,
                    bosses = emptyList(),
                    firsts = emptyList(),
                    gear =
                        listOf(
                            GearItem("cloth", Skill.CARE, look = "burpCloth", title = text, formerIDs = listOf("rag")),
                            catalog.gear[1],
                        ),
                    titles = catalog.titles,
                )
            earnCloth()

            assertEquals(OutfitError.NotEarned("rag"), refused(Skill.CARE, OutfitChoice.Item("rag"), renamed))
            assertTrue(getWardrobe(renamed).execute().isEarned("rag", Skill.CARE))
            assertEquals(Outfit(), repository.fetchOutfit())
        }

    companion object {
        private val text = Stub.text

        val catalog =
            ContentCatalog(
                worlds = emptyList(),
                quests = listOf(Quest("q1", "w1", text, text, Skill.CARE, xp = 20, minAgeMonths = 0)),
                bosses = emptyList(),
                firsts = emptyList(),
                gear =
                    listOf(
                        GearItem("cloth", Skill.CARE, look = "burpCloth", title = text),
                        GearItem("golden", Skill.CARE, look = "burpClothGold", title = text),
                    ),
                titles =
                    listOf(
                        DadTitle("t0", order = 0, minCards = 0, minXP = 0, name = text),
                        DadTitle("t1", order = 1, minCards = 1, minXP = 20, gearIDs = listOf("cloth"), name = text),
                        DadTitle("t2", order = 2, minCards = 50, minXP = 5000, gearIDs = listOf("golden"), name = text),
                    ),
            )
    }
}

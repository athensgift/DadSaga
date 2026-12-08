package app.dadsaga.presentation.wardrobe

import app.dadsaga.application.GetWardrobeUseCase
import app.dadsaga.application.SetOutfitChoiceUseCase
import app.dadsaga.application.StubError
import app.dadsaga.application.Wardrobe
import app.dadsaga.domain.DadProgress
import app.dadsaga.domain.GearItem
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Skill
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.HeroFeatures
import app.dadsaga.heroart.HeroItem
import app.dadsaga.heroart.HeroStyle
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.home.HomeStores
import app.dadsaga.presentation.home.HomeStub
import app.dadsaga.presentation.home.home
import app.dadsaga.presentation.home.loaded
import app.dadsaga.presentation.onboarding.childScope
import app.dadsaga.presentation.shared.CardSymbol
import app.dadsaga.presentation.shared.SagaTexts
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import app.dadsaga.localization.LocalizedText as ShownText

/**
 * iOS's suite `WardrobeViewModel` (ADR-0108 §6). iOS earns the first title's burp cloth through its fake log; here the
 * wardrobe read is given what the hero has, and the last case runs home over the real stores.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WardrobeViewModelTests {
    private val outfit = FakeOutfit()

    private fun TestScope.wardrobe(earned: List<GearItem> = listOf(burpCloth)): WardrobeViewModel =
        WardrobeViewModel(FakeWardrobe(earned, outfit), outfit, childScope()).also { runCurrent() }

    @Test
    fun `given the first title, when the page opens, then its burp cloth is worn, with no XP and nothing locked`() =
        runTest {
            val content = wardrobe().content

            assertEquals(HeroStyle.COOL, content.heroStyle)
            assertEquals(AvatarSkin.MEDIUM_DARK, content.skin)
            assertEquals(HeroFeatures.HairColor.BLACK, content.features.hairColor)
            assertEquals(HeroFeatures.Beard.FULL, content.features.beard)
            assertEquals(listOf(HeroItem.BURP_CLOTH), content.gear)
            // Only slots the hero has something for; the next title's item isn't shown (ADR-0055 §8).
            assertEquals(listOf("care"), content.slots.map { it.id })
            assertNull(content.emptyMessage)
            val care = content.slots.first()
            assertEquals(SagaTexts.skill(Skill.CARE), care.title)
            assertEquals(CardSymbol.CARE, care.symbol)
            assertEquals(
                listOf(Strings.automatic, Strings.nothing, ShownText.Bilingual("Πανάκι", "Burp cloth")),
                care.options.map { it.title },
            )
            assertEquals(listOf(Strings.theBestOne, null, null), care.options.map { it.detail })
            assertEquals(listOf(true, false, false), care.options.map { it.isSelected })
            assertEquals(listOf(null, null, HeroItem.BURP_CLOTH), care.options.map { it.item })
        }

    @Test
    fun `given nothing earned yet, when the page opens, then one calm line shows and no slot`() =
        runTest {
            val content = wardrobe(earned = emptyList()).content

            assertTrue(content.slots.isEmpty())
            assertEquals(Strings.heroEarningsEmpty, content.emptyMessage)
        }

    @Test
    fun `given an earned item, when choosing nothing then the item, then the preview and storage follow`() =
        runTest {
            val sut = wardrobe()

            sut.select("care", "hidden")
            runCurrent()
            assertTrue(sut.content.gear.isEmpty())
            assertEquals(Outfit(mapOf(Skill.CARE to OutfitChoice.Hidden)), outfit.stored)

            sut.select("care", "g1")
            runCurrent()
            assertEquals(listOf(HeroItem.BURP_CLOTH), sut.content.gear)
            assertEquals(listOf(false, false, true), sut.careSelection)
            assertEquals(Outfit(mapOf(Skill.CARE to OutfitChoice.Item("g1"))), outfit.stored)
        }

    @Test
    fun `given the burp cloth chosen under its former id, when the page opens, then it is worn and shown chosen`() =
        runTest {
            outfit.stored = Outfit(mapOf(Skill.CARE to OutfitChoice.Item("g1-before")))
            val sut = wardrobe()

            assertEquals(listOf(HeroItem.BURP_CLOTH), sut.content.gear)
            assertEquals(listOf(false, false, true), sut.careSelection)
        }

    @Test
    fun `given an item the next title brings, when choosing it anyway, then nothing changes`() =
        runTest {
            val sut = wardrobe()

            sut.select("care", "g2")
            runCurrent()

            assertEquals(Outfit(), outfit.stored)
            assertTrue(sut.careSelection.first())
        }

    @Test
    fun `given a slow save for one slot, when another slot is chosen meanwhile, then both choices stay on screen`() =
        runTest {
            val sut = wardrobe(earned = listOf(burpCloth, duck))
            val slow = outfit.slowNext()

            sut.select("care", "hidden")
            runCurrent()
            sut.select("play", "hidden")
            runCurrent()
            slow.complete(Unit)
            runCurrent()

            val slots = sut.content.slots
            assertEquals(
                listOf(false, true),
                slots
                    .first { it.id == "care" }
                    .options
                    .map { it.isSelected }
                    .take(2),
            )
            assertEquals(
                listOf(false, true),
                slots
                    .first { it.id == "play" }
                    .options
                    .map { it.isSelected }
                    .take(2),
            )
            assertEquals(
                Outfit(mapOf(Skill.CARE to OutfitChoice.Hidden, Skill.PLAY to OutfitChoice.Hidden)),
                outfit.stored,
            )
        }

    @Test
    fun `given a slow save, when the same slot is tapped again meanwhile, then the last tap is shown and stored`() =
        runTest {
            val sut = wardrobe()
            val slow = outfit.slowNext()

            sut.select("care", "hidden")
            runCurrent()
            sut.select("care", "g1")
            assertEquals(listOf(false, false, true), sut.careSelection)
            slow.complete(Unit)
            runCurrent()

            assertEquals(listOf(false, false, true), sut.careSelection)
            assertEquals(Outfit(mapOf(Skill.CARE to OutfitChoice.Item("g1"))), outfit.stored)
        }

    @Test
    fun `given a slow save that fails, when the same slot was tapped again meanwhile, then the last tap is stored`() =
        runTest {
            val sut = wardrobe()
            val slow = outfit.slowNext()
            outfit.failNext = true

            sut.select("care", "hidden")
            runCurrent()
            sut.select("care", "g1")
            slow.complete(Unit)
            runCurrent()

            assertNull(sut.loaded.error)
            assertEquals(listOf(false, false, true), sut.careSelection)
            assertEquals(Outfit(mapOf(Skill.CARE to OutfitChoice.Item("g1"))), outfit.stored)
        }

    @Test
    fun `given two quick taps on one slot, when only the second save fails, then the first is what stays`() =
        runTest {
            val sut = wardrobe()
            val slow = outfit.slowNext()

            sut.select("care", "hidden")
            runCurrent()
            outfit.failNext = true
            sut.select("care", "g1")
            slow.complete(Unit)
            runCurrent()

            assertEquals(Strings.saveFailed, sut.loaded.error)
            assertEquals(listOf(false, true, false), sut.careSelection)
            assertEquals(Outfit(mapOf(Skill.CARE to OutfitChoice.Hidden)), outfit.stored)
        }

    @Test
    fun `given saving fails, when choosing, then the previous choice stays and an error shows`() =
        runTest {
            val sut = wardrobe()
            outfit.failNext = true

            sut.select("care", "hidden")
            runCurrent()

            assertEquals(Strings.saveFailed, sut.loaded.error)
            assertEquals(listOf(HeroItem.BURP_CLOTH), sut.content.gear)
        }

    @Test
    fun `given nothing is worn in a slot, when home shows, then the hero carries nothing there`() =
        runTest {
            val stores = HomeStores(HomeStub.profile, events = listOf(HomeStub.entry(ProgressEvent.Kind.Quest("q1"))))
            stores.setOutfitChoice().execute(Skill.CARE, OutfitChoice.Hidden)

            val home = home(stores.overview())

            assertTrue(
                home.loaded.hero.items
                    .isEmpty(),
            )
        }

    private companion object {
        val text = LocalizedText(el = "x", en = "x")
        val burpCloth =
            GearItem(
                "g1",
                Skill.CARE,
                "burpCloth",
                LocalizedText(el = "Πανάκι", en = "Burp cloth"),
                listOf("g1-before"),
            )
        val duck = GearItem("g-duck", Skill.PLAY, "duck", text)
    }
}

/** The page; fails the test elsewhere. */
val WardrobeViewModel.loaded: WardrobeViewState.Loaded
    get() = state.value as? WardrobeViewState.Loaded ?: error("Expected the wardrobe, got ${state.value}")

val WardrobeViewModel.content: WardrobeContent get() = loaded.content

/** Which of the care slot's options are chosen. */
val WardrobeViewModel.careSelection: List<Boolean>
    get() =
        content.slots
            .first { it.id == "care" }
            .options
            .map { it.isSelected }

/** iOS's `FakeWardrobe`: home's dad, his Cool Dad, [earned] and what [outfit] holds; counts its reads. */
class FakeWardrobe(
    private val earned: List<GearItem>,
    private val outfit: FakeOutfit,
    private val failing: () -> Boolean = { false },
) : GetWardrobeUseCase {
    var reads = 0
        private set

    override suspend fun execute(): Wardrobe {
        reads += 1
        if (failing()) throw StubError()
        return Wardrobe(
            profile = HomeStub.profile,
            hero = HomeStub.catalog.heroClasses.first { it.id == HomeStub.profile.heroClassID },
            earned = earned,
            progress = DadProgress.NONE,
            outfit = outfit.stored,
        )
    }
}

/**
 * iOS's `FakeOutfit`. A slow save is stored at once but its reply waits for the gate [slowNext] gives, after any save
 * made meanwhile: the reply's outfit doesn't have that later change. A slow save told to fail stores nothing.
 */
class FakeOutfit : SetOutfitChoiceUseCase {
    var stored = Outfit()
    var failNext = false
    private var slow: CompletableDeferred<Unit>? = null

    fun slowNext(): CompletableDeferred<Unit> = CompletableDeferred<Unit>().also { slow = it }

    override suspend fun execute(
        skill: Skill,
        choice: OutfitChoice,
    ): Outfit {
        val gate = slow
        if (gate != null) {
            slow = null
            if (failNext) {
                failNext = false
                gate.await()
                throw StubError()
            }
            store(skill, choice)
            val reply = stored
            gate.await()
            return reply
        }
        if (failNext) {
            failNext = false
            throw StubError()
        }
        store(skill, choice)
        return stored
    }

    private fun store(
        skill: Skill,
        choice: OutfitChoice,
    ) {
        stored =
            Outfit(if (choice == OutfitChoice.Automatic) stored.choices - skill else stored.choices + (skill to choice))
    }
}

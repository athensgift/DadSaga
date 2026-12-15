package app.dadsaga.presentation.hero

import app.dadsaga.application.HeroChoice
import app.dadsaga.application.StubError
import app.dadsaga.application.UpdateHeroUseCase
import app.dadsaga.application.testDad
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.DadAppearanceOption
import app.dadsaga.domain.HeroEdit
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.SkinTone
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.HeroFeatures
import app.dadsaga.heroart.HeroStyle
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.onboarding.OnboardingStub
import app.dadsaga.presentation.onboarding.childScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import app.dadsaga.localization.LocalizedText as ShownText

/** iOS's suite `HeroSettingsViewModel` (ADR-0108 §5). */
@OptIn(ExperimentalCoroutinesApi::class)
class HeroSettingsViewModelTests {
    private val curlyBlack =
        DadAppearance(
            hair = DadAppearance.Hair.CURLY,
            hairColor = DadAppearance.HairColor.BLACK,
            beard = DadAppearance.Beard.FULL,
            glasses = DadAppearance.Glasses.HEROS,
        )
    private val update = SpyUpdateHero(curlyBlack)

    private val choice =
        HeroChoice(
            heroClasses = OnboardingStub.catalog.heroClasses,
            heroClassID = "h-cool",
            skinTone = SkinTone.MEDIUM_DARK,
            appearance = curlyBlack,
            appearanceOptions = options,
        )

    private fun TestScope.hero(choice: HeroChoice? = this@HeroSettingsViewModelTests.choice): HeroSettingsViewModel =
        HeroSettingsViewModel({ choice }, update, childScope()).also { runCurrent() }

    @Test
    fun `given the Cool Dad with curly black hair, when the page opens, then his hero, tone and look show`() =
        runTest {
            val sut = hero()

            val loaded = sut.loaded
            assertEquals(
                listOf(
                    ShownText.Bilingual("Σούπερ Μπαμπάς", "Super Dad"),
                    ShownText.Bilingual("Cool Μπαμπάς", "Cool Dad"),
                ),
                loaded.heroes.map { it.title },
            )
            assertEquals("h-cool", loaded.selectedHeroID)
            assertEquals(HeroStyle.COOL, loaded.heroes.first { it.id == loaded.selectedHeroID }.style)
            assertEquals(AvatarSkin.MEDIUM_DARK, loaded.skin)
            assertEquals(HeroFeatures.Hair.CURLY, loaded.features.hair)
            assertEquals(
                listOf(Strings.hair, Strings.hairColour, Strings.beard, Strings.glasses),
                loaded.looks.map { it.title },
            )
            assertEquals(listOf("curly", "black", "full", "none"), loaded.looks.map { it.selectedID })
            assertEquals(
                listOf(
                    "el-beard-none",
                    "el-beard-short",
                    "el-beard-full",
                ).map { ShownText.Bilingual(it, it.substringAfterLast('-')) },
                loaded.looks[2].options.map { it.title },
            )
            assertTrue(update.saves.isEmpty())
        }

    @Test
    fun `given the Cool Dad, when choosing no beard, then only the beard is stored, at once, and the page shows it`() =
        runTest {
            val sut = hero()

            sut.selectOption("beard", "none")
            runCurrent()

            assertEquals(HeroFeatures.Beard.NONE, sut.loaded.features.beard)
            assertEquals("none", sut.loaded.looks[2].selectedID)
            assertEquals(listOf(HeroEdit(beard = DadAppearance.Beard.NONE)), update.edits)
            val saved = update.saves.last()
            assertEquals("h-cool", saved.heroClassID)
            assertEquals(SkinTone.MEDIUM_DARK, saved.dadSkinTone)
            assertEquals(curlyBlack.copy(beard = DadAppearance.Beard.NONE), saved.dadAppearance)
        }

    @Test
    fun `given the Cool Dad, when choosing his own hero again, then nothing is stored`() =
        runTest {
            val sut = hero()

            sut.selectHero("h-cool")
            runCurrent()

            assertTrue(update.edits.isEmpty())
        }

    @Test
    fun `given a slow first save, when a hero, a tone and glasses are chosen quickly, then all three are stored`() =
        runTest {
            val sut = hero()
            val gate = update.holdNext()

            sut.selectHero("h-super")
            sut.setSkinTone(AvatarSkin.LIGHT)
            sut.selectOption("glasses", "round")
            runCurrent()
            gate.complete(Unit)
            runCurrent()

            val last = update.saves.last()
            assertEquals("h-super", last.heroClassID)
            assertEquals(SkinTone.LIGHT, last.dadSkinTone)
            assertEquals(DadAppearance.Glasses.ROUND_UNDER_HEROS, last.dadAppearance.glasses)
            assertEquals("h-super", sut.loaded.selectedHeroID)
        }

    @Test
    fun `given saving fails, when choosing short hair, then the page goes back to curly and says so`() =
        runTest {
            val sut = hero()
            update.failNext = true

            sut.selectOption("hair", "short")
            runCurrent()

            assertEquals(HeroFeatures.Hair.CURLY, sut.loaded.features.hair)
            assertEquals("curly", sut.loaded.looks[0].selectedID)
            assertEquals(Strings.saveFailed, sut.loaded.error)
        }

    @Test
    fun `given a slow save failing while a newer change waits, when both end, then the newer stays, unannounced`() =
        runTest {
            val sut = hero()
            val gate = update.holdNext()
            update.failNext = true

            sut.selectOption("hair", "short")
            sut.selectOption("beard", "none")
            runCurrent()
            gate.complete(Unit)
            runCurrent()

            assertNull(sut.loaded.error)
            assertEquals(HeroFeatures.Hair.SHORT, sut.loaded.features.hair)
            assertEquals(HeroFeatures.Beard.NONE, sut.loaded.features.beard)
            assertEquals(
                DadAppearance(
                    hair = DadAppearance.Hair.SHORT,
                    hairColor = DadAppearance.HairColor.BLACK,
                    beard = DadAppearance.Beard.NONE,
                ),
                update.saves.last().dadAppearance,
            )
            // The failed hair went again with the beard.
            assertEquals(
                listOf(HeroEdit(hair = DadAppearance.Hair.SHORT, beard = DadAppearance.Beard.NONE)),
                update.edits,
            )
        }

    @Test
    fun `given black hair from the medium-dark tone, when choosing the light tone, then the hair turns brown`() =
        runTest {
            val sut = hero()

            sut.setSkinTone(AvatarSkin.LIGHT)
            runCurrent()

            assertEquals(HeroFeatures.HairColor.BROWN, sut.loaded.features.hairColor)
            assertEquals(
                listOf(HeroEdit(dadSkinTone = SkinTone.LIGHT, hairColor = DadAppearance.HairColor.BROWN)),
                update.edits,
            )
        }

    @Test
    fun `given a saved beard, when the hair changes next, then only the hair is sent`() =
        runTest {
            val sut = hero()

            sut.selectOption("beard", "none")
            runCurrent()
            sut.selectOption("hair", "short")
            runCurrent()

            assertEquals(
                listOf(HeroEdit(beard = DadAppearance.Beard.NONE), HeroEdit(hair = DadAppearance.Hair.SHORT)),
                update.edits,
            )
        }

    @Test
    fun `given a saved beard, when the next change fails, then the new beard stays and the hair goes back`() =
        runTest {
            val sut = hero()
            sut.selectOption("beard", "none")
            runCurrent()
            update.failNext = true

            sut.selectOption("hair", "short")
            runCurrent()

            assertEquals(HeroFeatures.Beard.NONE, sut.loaded.features.beard)
            assertEquals(HeroFeatures.Hair.CURLY, sut.loaded.features.hair)
            assertNotNull(sut.loaded.error)
        }

    @Test
    fun `given an option the app doesn't know, when choosing it, then nothing changes or is stored`() =
        runTest {
            val sut = hero()

            sut.selectOption("beard", "goatee")
            sut.selectOption("hat", "none")
            runCurrent()

            assertEquals(HeroFeatures.Beard.FULL, sut.loaded.features.beard)
            assertTrue(update.edits.isEmpty())
        }

    @Test
    fun `given no profile, when the page opens, then it has failed and says so`() =
        runTest {
            val sut = hero(choice = null)

            assertEquals(HeroSettingsViewState.Failed(Strings.noProfileFound), sut.state.value)
        }

    private companion object {
        val options: List<DadAppearanceOption> =
            DadAppearance.Part.entries.flatMap { part ->
                DadAppearance.optionIDs(part).map { id ->
                    DadAppearanceOption(part, id, LocalizedText(el = "el-${part.rawValue}-$id", en = id))
                }
            }
    }
}

/** The page; fails the test elsewhere. */
val HeroSettingsViewModel.loaded: HeroSettingsViewState.Loaded
    get() = state.value as? HeroSettingsViewState.Loaded ?: error("Expected the page, got ${state.value}")

/**
 * iOS's `SpyUpdateHero`: applies each edit to what it holds, which starts as the page's choice, so a test sees both
 * what was sent and what the store ends with. Fails the next save when told; holds the next one when asked.
 */
class SpyUpdateHero(
    appearance: DadAppearance,
) : UpdateHeroUseCase {
    val edits = mutableListOf<HeroEdit>()
    val saves = mutableListOf<PlayerProfile>()
    var failNext = false
    private var gate: CompletableDeferred<Unit>? = null
    private var held =
        PlayerProfile(
            id = testDad,
            children = emptyList(),
            heroClassID = "h-cool",
            dadSkinTone = SkinTone.MEDIUM_DARK,
            dadAppearance = appearance,
        )

    /** The next save waits until the gate opens. */
    fun holdNext(): CompletableDeferred<Unit> = CompletableDeferred<Unit>().also { gate = it }

    override suspend fun execute(edit: HeroEdit) {
        gate?.let {
            gate = null
            it.await()
        }
        if (failNext) {
            failNext = false
            throw StubError()
        }
        edits += edit
        held = edit.appliedTo(held)
        saves += held
    }
}

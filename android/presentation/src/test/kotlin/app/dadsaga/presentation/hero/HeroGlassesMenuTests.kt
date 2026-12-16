package app.dadsaga.presentation.hero

import app.dadsaga.application.HeroChoice
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.DadAppearance.Glasses
import app.dadsaga.domain.HeroClass
import app.dadsaga.domain.HeroEdit
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.SkinTone
import app.dadsaga.heroart.HeroFeatures
import app.dadsaga.presentation.onboarding.childScope
import app.dadsaga.presentation.shared.LookRow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** iOS's suite "The glasses menu" of "Your hero", which depends on the hero (ADR-0131 §8). */
@OptIn(ExperimentalCoroutinesApi::class)
class HeroGlassesMenuTests {
    private val looks = listOf("hero", "cool", "strong", "smart", "chef", "fixer")
    private val withOwn = listOf("smart", "cool")
    private val curlyBlack =
        DadAppearance(hair = DadAppearance.Hair.CURLY, hairColor = DadAppearance.HairColor.BLACK)
    private val update = SpyUpdateHero(curlyBlack)

    /** The page of a dad with [glasses] on [hero], a hero of the content by its look's name. */
    private fun TestScope.page(
        hero: String,
        glasses: Glasses,
    ): HeroSettingsViewModel {
        val text = LocalizedText(el = "x", en = "x")
        val choice =
            HeroChoice(
                heroClasses = looks.mapIndexed { order, look -> HeroClass("h-$look", order, text, text, look) },
                heroClassID = "h-$hero",
                skinTone = SkinTone.MEDIUM_DARK,
                appearance = curlyBlack.copy(glasses = glasses),
                lookOptions = HeroSettingsViewModelTests.options,
            )
        return HeroSettingsViewModel({ choice }, update, childScope()).also { runCurrent() }
    }

    private val HeroSettingsViewModel.glassesRow: LookRow
        get() = loaded.looks.first { it.part == "glasses" }

    @Test
    fun `given each hero, when opening the glasses menu, then only Smart and Cool Dad offer the hero's own`() =
        runTest {
            for (hero in looks) {
                val own = if (hero in withOwn) listOf("hero") else emptyList()

                assertEquals(
                    own + listOf("none", "round", "square"),
                    page(hero, Glasses.HEROS).glassesRow.options.map { it.id },
                    hero,
                )
            }
        }

    @Test
    fun `given each stored choice, when opening the menu, then it marks what the hero is drawn with`() =
        runTest {
            val marked =
                mapOf(
                    Glasses.HEROS to ("hero" to "none"),
                    Glasses.ROUND_UNDER_HEROS to ("hero" to "round"),
                    Glasses.OFF to ("none" to "none"),
                    Glasses.ROUND to ("round" to "round"),
                    Glasses.SQUARE to ("square" to "square"),
                )
            assertEquals(Glasses.entries.toSet(), marked.keys)
            for ((glasses, names) in marked) {
                for (hero in looks) {
                    val expected = if (hero in withOwn) names.first else names.second

                    assertEquals(expected, page(hero, glasses).glassesRow.selectedID, "$hero $glasses")
                }
            }
        }

    /** 1.0's values show under a name whose own value is another: choosing it again isn't a choice (ADR-0131 §8). */
    @Test
    fun `given any stored glasses on any hero, when picking what is already marked, then nothing is stored`() =
        runTest {
            for (hero in looks) {
                for (glasses in Glasses.entries) {
                    val sut = page(hero, glasses)
                    val before = sut.loaded

                    sut.selectOption("glasses", sut.glassesRow.selectedID)
                    runCurrent()

                    assertEquals(before, sut.loaded, "$hero $glasses")
                }
            }
            assertTrue(update.edits.isEmpty())
        }

    @Test
    fun `given 1-0's Smart Dad, when he changes his beard, then he keeps his pair, and loses it when he picks none`() =
        runTest {
            val sut = page("smart", Glasses.HEROS)

            sut.selectOption("beard", "goatee")
            runCurrent()
            assertEquals(HeroFeatures.Glasses.HEROS, sut.loaded.features.glasses)

            sut.selectOption("glasses", "none")
            runCurrent()

            assertEquals(HeroFeatures.Glasses.OFF, sut.loaded.features.glasses)
            assertEquals("none", sut.glassesRow.selectedID)
            assertEquals(
                listOf(HeroEdit(beard = DadAppearance.Beard.GOATEE), HeroEdit(glasses = Glasses.OFF)),
                update.edits,
            )
        }

    @Test
    fun `given Strong Dad with 1-0's glasses, when he becomes Smart Dad, then the menu marks the hero's own`() =
        runTest {
            val sut = page("strong", Glasses.HEROS)
            assertEquals("none", sut.glassesRow.selectedID)

            sut.selectHero("h-smart")
            runCurrent()

            assertEquals("hero", sut.glassesRow.selectedID)
            assertEquals(
                "hero",
                sut.glassesRow.options
                    .first()
                    .id,
            )
            assertEquals(listOf(HeroEdit(heroClassID = "h-smart")), update.edits)
        }

    @Test
    fun `given Strong Dad, when asked for the hero's own, which his menu doesn't offer, then nothing is stored`() =
        runTest {
            val sut = page("strong", Glasses.SQUARE)

            sut.selectOption("glasses", "hero")
            runCurrent()

            assertEquals(HeroFeatures.Glasses.SQUARE, sut.loaded.features.glasses)
            assertTrue(update.edits.isEmpty())
        }
}

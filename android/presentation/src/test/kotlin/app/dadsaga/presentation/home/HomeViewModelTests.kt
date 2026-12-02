package app.dadsaga.presentation.home

import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.ChildGender
import app.dadsaga.heroart.HeroItem
import app.dadsaga.heroart.HeroStyle
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.CompanionStage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Home's view model (ADR-0098 §10), named as iOS's suite "HomeViewModel" in `HomeViewModelTests.swift`. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTests {
    private val niko = LocalizedText.Verbatim("Νίκος")
    private val eleni = LocalizedText.Verbatim("Ελένη")

    @Test
    fun `given a cool dad with a 10-month-old, when appearing, then hero, companion and cards show, bosses last`() =
        runTest {
            val content = home(HomeStores(HomeStub.profile).overview()).loaded

            assertEquals(LocalizedText.Bilingual("Cool Μπαμπάς", "Cool Dad"), content.heroTitle)
            assertEquals(HeroStyle.COOL, content.hero.style)
            assertEquals(LocalizedText.Joined(listOf(niko, Strings.monthsOld(10))), content.companionLine)
            assertEquals(
                LocalizedText.Joined(listOf(Strings.level(0), LocalizedText.Bilingual("Σε αναμονή", "In waiting"))),
                content.title?.text,
            )
            assertEquals(LocalizedText.Bilingual("Κόσμος", "World"), content.worldTitle)
            assertEquals(listOf("q1", "b1"), content.cards.map { it.id })
            assertEquals(listOf(CardSymbol.CARE, CardSymbol.BOSS), content.cards.map { it.symbol })
            assertEquals(listOf(CardKind.QUEST, CardKind.BOSS), content.cards.map { it.kind })
            assertEquals(listOf(Strings.care, null), content.cards.map { it.skill })
        }

    @Test
    fun `given any language, when appearing, then the line is the name and the age, the title bilingual`() =
        runTest {
            // The language is the resolver's: the read-back checks "Νίκος · 10 months old" on the emulator.
            val content = home(HomeStores(HomeStub.profile).overview()).loaded

            assertEquals(LocalizedText.Bilingual("Cool Μπαμπάς", "Cool Dad"), content.heroTitle)
            assertEquals(LocalizedText.Joined(listOf(niko, Strings.monthsOld(10)), " · "), content.companionLine)
        }

    @Test
    fun `given one child, when appearing, then there is no child picker and the dad's skin tone is shown`() =
        runTest {
            val content = home(HomeStores(HomeStub.profile).overview()).loaded

            assertTrue(content.childTabs.isEmpty())
            assertNull(content.selectedChildLine)
            assertEquals(HomeStub.niko.id, content.selectedChildID)
            assertEquals(AvatarSkin.MEDIUM_DARK, content.hero.skin)
            assertNull(content.emptyMessage)
            assertEquals(listOf(niko), content.companions.map { it.spokenName })
            assertEquals(CompanionStage.BABY, content.companions.first().stage)
            assertEquals(ChildGender.BOY, content.companions.first().gender)
        }

    @Test
    fun `given two children, when switching to the older one, then her line shows and there is nothing to play yet`() =
        runTest {
            val sut = home(HomeStores(HomeStub.family).overview())
            val first = sut.loaded
            assertEquals(LocalizedText.Joined(listOf(niko, eleni)), first.companionLine)
            assertEquals(listOf(niko, eleni), first.childTabs.map { it.name })
            assertEquals(LocalizedText.Joined(listOf(niko, Strings.monthsOld(10))), first.selectedChildLine)
            assertEquals(listOf(HomeStub.niko.id, HomeStub.eleni.id), first.companions.map { it.id })
            assertEquals(ChildGender.GIRL, first.companions.last().gender)

            sut.selectChild(HomeStub.eleni.id)
            runCurrent()

            val second = sut.loaded
            assertEquals(HomeStub.eleni.id, second.selectedChildID)
            assertEquals(LocalizedText.Joined(listOf(eleni, Strings.yearsOld(5))), second.selectedChildLine)
            assertTrue(second.cards.isEmpty())
            assertEquals(Strings.adventuresComingSoon, second.emptyMessage)
        }

    @Test
    fun `given no profile, when appearing, then state is failed`() =
        runTest {
            val sut = home(HomeStores(null).overview())

            assertEquals(HomeViewState.Failed(Strings.noProfileFound, Strings.tryAgain), sut.state.value)
        }

    @Test
    fun `given a hero class the content no longer has, when appearing, then the dad is drawn as Super Dad`() =
        runTest {
            val profile =
                PlayerProfile(id = HomeStub.profile.id, children = listOf(HomeStub.niko), heroClassID = "h-gone")

            val content = home(HomeStores(profile).overview()).loaded

            assertEquals(HeroStyle.HERO, content.hero.style)
            assertEquals(LocalizedText.Bilingual("Σούπερ Μπαμπάς", "Super Dad"), content.heroTitle)
        }

    @Test
    fun `given a defeated boss, when appearing, then the hero wears one medal and the card says so`() =
        runTest {
            val stores = HomeStores(HomeStub.profile, events = listOf(HomeStub.entry(ProgressEvent.Kind.Boss("b1"))))

            val content = home(stores.overview()).loaded

            assertEquals(1, content.hero.medals)
            assertEquals(
                LocalizedText.Joined(listOf(Strings.defeated, LocalizedText.Bilingual("β", "b"))),
                content.cards.first { it.id == "b1" }.footnote,
            )
        }

    @Test
    fun `given no title yet, when the first quest brings one, then he carries its burp cloth, not an unknown look`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview())
            assertTrue(
                sut.loaded.hero.items
                    .isEmpty(),
            )

            stores.add(HomeStub.entry(ProgressEvent.Kind.Quest("q1")))
            sut.onForeground()
            runCurrent()

            assertEquals(listOf(HeroItem.BURP_CLOTH), sut.loaded.hero.items)
            assertEquals(
                Strings.doneTimes(1),
                sut.loaded.cards
                    .first { it.id == "q1" }
                    .footnote,
            )
        }
}

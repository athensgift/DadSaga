package app.dadsaga.presentation.onboarding

import app.dadsaga.application.testDad
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.ChildLook
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.Gender
import app.dadsaga.domain.SkinTone
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.ChildGender
import app.dadsaga.heroart.HeroStyle
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.HeroOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.ZoneOffset

/**
 * Onboarding's view model (ADR-0097 §2, §13), named as iOS's suite "OnboardingViewModel" in
 * `OnboardingAndHomeTests.swift`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTests {
    private val save = SpySaveProfile()

    // The Swift suite's eight.

    @Test
    fun `given the content fails to load, when trying again works, then onboarding shows`() =
        runTest {
            val sut = onboarding(save, load = FlakyLoadCatalog())
            assertEquals(OnboardingViewState.Failed(Strings.contentFailedToLoad, Strings.tryAgain), sut.state.value)

            sut.retry()
            assertEquals(OnboardingViewState.Loading, sut.state.value)
            runCurrent()

            assertEquals(OnboardingStep.CHILDREN, sut.loaded.step)
        }

    @Test
    fun `given hero classes in the content, when loaded, then offered in order, in both languages, with their look`() =
        runTest {
            val sut = onboarding(save)

            assertEquals(
                listOf(
                    HeroOption(
                        "h-super",
                        LocalizedText.Bilingual("Σούπερ Μπαμπάς", "Super Dad"),
                        LocalizedText.Bilingual("Τα προλαβαίνει όλα.", "Gets it all done."),
                        HeroStyle.HERO,
                    ),
                    HeroOption(
                        "h-cool",
                        LocalizedText.Bilingual("Cool Μπαμπάς", "Cool Dad"),
                        LocalizedText.Bilingual("Πάντα ψύχραιμος.", "Always calm."),
                        HeroStyle.COOL,
                    ),
                ),
                sut.loaded.heroes,
            )
        }

    @Test
    fun `given a blank name, when continuing, then the step does not change`() =
        runTest {
            val sut = onboarding(save)
            sut.setName(sut.loaded.children[0].id, "  ")

            sut.continueToHero()

            assertFalse(sut.loaded.canContinue)
            assertEquals(OnboardingStep.CHILDREN, sut.loaded.step)
        }

    @Test
    fun `given two dads onboarding, when each finishes, then each is saved as a player of his own`() =
        runTest {
            val ids =
                List(2) {
                    val spy = SpySaveProfile()
                    val sut = onboarding(spy)
                    sut.readyToFinish()
                    sut.finish()
                    runCurrent()
                    spy.saved.single().id
                }

            assertEquals(2, ids.toSet().size)
            assertFalse(testDad in ids)
        }

    @Test
    fun `given onboarding left open until the next day, when adding a child and finishing, then today moved`() =
        runTest {
            val clock = TestClock()
            val sut = onboarding(save, clock = clock)

            clock.now = clock.now.plus(Duration.ofDays(1))
            val tomorrow = CalendarDay.of(clock.now, ZoneOffset.UTC)
            sut.onForeground()
            assertEquals(java.time.LocalDate.of(tomorrow.year, tomorrow.month, tomorrow.day), sut.loaded.latestBirthDay)
            sut.addChild()
            assertEquals(
                sut.loaded.latestBirthDay,
                sut.loaded.children
                    .last()
                    .birthDay,
            )
            sut.setName(sut.loaded.children[1].id, "Ελένη")
            sut.readyToFinish()
            sut.finish()
            runCurrent()

            assertEquals(clock.now, save.savedOn)
            assertEquals(
                tomorrow,
                save.saved
                    .single()
                    .children[1]
                    .birthDay,
            )
        }

    @Test
    fun `given a name and a chosen hero, when finishing, then the profile is saved and onFinished is called`() =
        runTest {
            var finished = false
            val sut = onboarding(save, onFinished = { finished = true })
            val child = sut.loaded.children[0].id
            sut.setName(child, "Νίκος")
            sut.setGender(child, ChildGender.GIRL)
            sut.setSkinTone(child, AvatarSkin.DARK)
            sut.continueToHero()
            assertEquals(OnboardingStep.HERO, sut.loaded.step)
            assertFalse(sut.loaded.canFinish)

            sut.setDadSkin(AvatarSkin.MEDIUM)
            sut.selectHero("h-cool")
            sut.finish()
            runCurrent()

            assertTrue(finished)
            val saved = save.saved.single()
            assertEquals("h-cool", saved.heroClassID)
            assertEquals(SkinTone.MEDIUM, saved.dadSkinTone)
            assertEquals(DadAppearance.standard(SkinTone.MEDIUM), saved.dadAppearance)
            assertEquals(listOf("Νίκος"), saved.children.map { it.name })
            assertEquals(Gender.GIRL, saved.children[0].gender)
            assertEquals(SkinTone.DARK, saved.children[0].skinTone)
        }

    @Test
    fun `given one child, when adding children, then up to four, each needing a name, and one can be removed`() =
        runTest {
            val sut = onboarding(save)
            sut.setName(sut.loaded.children[0].id, "Νίκος")
            assertFalse(sut.loaded.canRemoveChild)

            sut.addChild()
            assertFalse(sut.loaded.canContinue)
            sut.setName(sut.loaded.children[1].id, "Άννα")
            assertTrue(sut.loaded.canContinue)
            assertEquals(sut.loaded.children[0].skin, sut.loaded.children[1].skin)

            repeat(3) { sut.addChild() }
            assertEquals(4, sut.loaded.children.size)
            assertFalse(sut.loaded.canAddChild)

            sut.removeChild(sut.loaded.children[3].id)
            sut.removeChild(sut.loaded.children[2].id)
            assertEquals(listOf("Νίκος", "Άννα"), sut.loaded.children.map { it.name })

            sut.continueToHero()
            sut.selectHero("h-super")
            sut.finish()
            runCurrent()
            assertEquals(
                listOf("Νίκος", "Άννα"),
                save.saved
                    .single()
                    .children
                    .map { it.name },
            )
        }

    @Test
    fun `given saving fails, when finishing, then an error is shown and onFinished is not called`() =
        runTest {
            var finished = false
            val sut = onboarding(save, onFinished = { finished = true })
            save.failNext = true
            sut.setName(sut.loaded.children[0].id, "Νίκος")
            sut.selectHero("h-cool")

            sut.finish()
            runCurrent()

            assertFalse(finished)
            assertEquals(Strings.saveFailed, sut.loaded.error)
            assertFalse(sut.loaded.isSaving)
            assertTrue(sut.loaded.canFinish)
        }

    // Android's own.

    @Test
    fun `given a save running, when finish is tapped again, then one save, and onFinished once, after it`() =
        runTest {
            var finished = 0
            val sut = onboarding(save, onFinished = { finished += 1 })
            val gate = CompletableDeferred<Unit>()
            save.gate = gate
            sut.readyToFinish()

            sut.finish()
            runCurrent()
            assertTrue(sut.loaded.isSaving)
            assertFalse(sut.loaded.canFinish)
            sut.finish()
            runCurrent()
            assertEquals(0, finished)

            gate.complete(Unit)
            runCurrent()

            assertEquals(1, save.saved.size)
            assertEquals(1, finished)
            assertTrue(sut.loaded.isSaving)
        }

    @Test
    fun `given the load is cancelled, when it ends, then no failure is shown`() =
        runTest {
            val sut = onboarding(save, load = StubLoadCatalog { throw CancellationException("gone") })

            assertEquals(OnboardingViewState.Loading, sut.state.value)
        }

    @Test
    fun `given the catalog still loading, when acting, then nothing changes and nothing is saved`() =
        runTest {
            val sut = onboarding(save, load = StubLoadCatalog { awaitCancellation() })

            sut.addChild()
            sut.continueToHero()
            sut.selectHero("h-cool")
            sut.onForeground()
            sut.retry()
            sut.finish()
            runCurrent()

            assertEquals(OnboardingViewState.Loading, sut.state.value)
            assertTrue(save.saved.isEmpty())
        }

    @Test
    fun `given the hero step, when going back, then the family and the hero are kept`() =
        runTest {
            val sut = onboarding(save)
            sut.setHasPartner(false)
            sut.readyToFinish()
            val before = sut.loaded

            sut.backToChildren()

            assertEquals(before.copy(step = OnboardingStep.CHILDREN), sut.loaded)
        }

    @Test
    fun `given an error, when trying again or choosing another hero, then it goes`() =
        runTest {
            val sut = onboarding(save)
            sut.readyToFinish()
            save.failNext = true
            sut.finish()
            runCurrent()
            assertEquals(Strings.saveFailed, sut.loaded.error)

            sut.selectHero("h-super")
            assertNull(sut.loaded.error)

            save.failNext = true
            sut.finish()
            runCurrent()
            save.gate = CompletableDeferred()
            sut.finish()
            assertNull(sut.loaded.error)
            assertTrue(sut.loaded.isSaving)
        }

    @Test
    fun `given four children or only one, when adding or removing, then nothing changes`() =
        runTest {
            val sut = onboarding(save)
            val only = sut.loaded
            sut.removeChild(only.children[0].id)
            assertEquals(only, sut.loaded)

            repeat(3) { sut.addChild() }
            val four = sut.loaded
            sut.addChild()

            assertEquals(four, sut.loaded)
        }

    @Test
    fun `given a child with a skin tone, when adding a child, then the new one is born today with that tone`() =
        runTest {
            val sut = onboarding(save)
            sut.setSkinTone(sut.loaded.children[0].id, AvatarSkin.MEDIUM_DARK)

            sut.addChild()

            val added = sut.loaded.children[1]
            assertTrue(added.isBorn)
            assertEquals(sut.loaded.latestBirthDay, added.birthDay)
            assertEquals(AvatarSkin.MEDIUM_DARK, added.skin)
            assertEquals(2, added.number)
            assertNotEquals(sut.loaded.children[0].id, added.id)
        }

    @Test
    fun `given a save running, when the view model is cleared, then no error, no onFinished and nothing saved`() =
        runTest {
            var finished = false
            val scope = childScope()
            val sut = onboarding(save, scope = scope, onFinished = { finished = true })
            save.gate = CompletableDeferred()
            sut.readyToFinish()
            sut.finish()
            runCurrent()

            scope.cancel()
            runCurrent()

            assertNull(sut.loaded.error)
            assertFalse(finished)
            assertTrue(save.saved.isEmpty())
        }

    @Test
    fun `given onboarding, when a child is entered, then no look is asked and none is saved`() =
        runTest {
            val sut = onboarding(save)
            assertTrue(sut.loaded.children[0].isBorn)
            assertNull(sut.loaded.children[0].look)

            sut.readyToFinish()
            sut.finish()
            runCurrent()

            assertEquals(
                listOf(ChildLook()),
                save.saved
                    .single()
                    .children
                    .map { it.look },
            )
        }
}

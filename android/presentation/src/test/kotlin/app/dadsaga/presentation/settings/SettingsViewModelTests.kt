package app.dadsaga.presentation.settings

import app.dadsaga.application.GetProfileUseCase
import app.dadsaga.application.HeroChoice
import app.dadsaga.domain.GearItem
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.Skill
import app.dadsaga.presentation.datatransfer.DataExportViewModel
import app.dadsaga.presentation.datatransfer.DataImportViewModel
import app.dadsaga.presentation.datatransfer.ScriptedMakeCopy
import app.dadsaga.presentation.datatransfer.ScriptedRestore
import app.dadsaga.presentation.family.FamilyViewModel
import app.dadsaga.presentation.family.SpyUpdateFamily
import app.dadsaga.presentation.hero.HeroSettingsViewModel
import app.dadsaga.presentation.hero.SpyUpdateHero
import app.dadsaga.presentation.home.HomeStub
import app.dadsaga.presentation.onboarding.OnboardingStub
import app.dadsaga.presentation.onboarding.childScope
import app.dadsaga.presentation.reminder.FakeReminder
import app.dadsaga.presentation.reminder.ReminderSettingsViewModel
import app.dadsaga.presentation.reminder.mondayFirst
import app.dadsaga.presentation.shared.PreferencesChoice
import app.dadsaga.presentation.shared.UnsavedScope
import app.dadsaga.presentation.shared.UnsavedWork
import app.dadsaga.presentation.wardrobe.FakeOutfit
import app.dadsaga.presentation.wardrobe.FakeWardrobe
import app.dadsaga.presentation.wardrobe.WardrobeViewModel
import app.dadsaga.presentation.wardrobe.WardrobeViewState
import app.dadsaga.presentation.wardrobe.careSelection
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Settings and the pages it pushes (ADR-0108 §4). iOS's `SettingsViewModelTests` covers 2.9b's rows; these are the
 * pages' cases, which iOS's navigation holds and Android's view model does.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTests {
    private val outfit = FakeOutfit()
    private var wardrobeFails = false
    private val wardrobeRead = FakeWardrobe(listOf(burpCloth), outfit) { wardrobeFails }
    private val made = mutableMapOf<SettingsRow, Int>()
    private val makeCopy = ScriptedMakeCopy()

    private val pages =
        SettingsPages(
            makeHero = { scope ->
                count(SettingsRow.HERO)
                HeroSettingsViewModel({ heroChoice }, SpyUpdateHero(HomeStub.profile.dadAppearance), scope)
            },
            makeWardrobe = { scope ->
                count(SettingsRow.WARDROBE)
                WardrobeViewModel(wardrobeRead, outfit, scope)
            },
            makeFamily = { scope, onClose ->
                count(SettingsRow.FAMILY)
                FamilyViewModel(
                    getProfile = GetProfileUseCase { HomeStub.profile },
                    updateFamily = SpyUpdateFamily(),
                    bringBack = { },
                    deleteForGood = { _, _ -> },
                    onClose = onClose,
                    now = { HomeStub.today },
                    scope = scope,
                )
            },
            makeDataExport = { scope, onWorking, onImported ->
                count(SettingsRow.DATA)
                DataExportViewModel(
                    makeCopy,
                    DataImportViewModel(ScriptedRestore(), true, onImported, discardCopies = {}, scope = scope),
                    onWorking,
                    scope,
                )
            },
            makeReminder = { scope ->
                count(SettingsRow.REMINDER)
                ReminderSettingsViewModel(FakeReminder().useCases(scope), { mondayFirst }, scope)
            },
        )

    private val held = mutableListOf<Boolean>()
    private val work = UnsavedWork()

    private fun count(row: SettingsRow) {
        made[row] = (made[row] ?: 0) + 1
    }

    private fun TestScope.settings(shown: MutableStateFlow<Boolean> = MutableStateFlow(true)): SettingsViewModel =
        SettingsViewModel(
            pages,
            shown,
            SettingsRoot(MutableStateFlow(PreferencesChoice()), {}, {}, {}, { held += it }, work),
            SettingsUseCases({ }, { }),
            FakeLanguage(),
            AppInfo(version = "0.1.0", build = "1", androidRelease = "16"),
            scope = childScope(),
        ).also { runCurrent() }

    @Test
    fun `given the list, when a row is tapped twice, then its page is made once and the second tap is ignored`() =
        runTest {
            val sut = settings()

            sut.open(SettingsRow.HERO)
            val page = sut.state.value.page
            sut.open(SettingsRow.HERO)
            sut.open(SettingsRow.WARDROBE)
            runCurrent()

            assertTrue(page is SettingsPage.Hero)
            assertSame(page, sut.state.value.page)
            assertEquals(mapOf(SettingsRow.HERO to 1), made)
        }

    @Test
    fun `given each row, when tapped, then its own page opens, and closing goes back to the list`() =
        runTest {
            val sut = settings()

            for ((row, kind) in listOf(
                SettingsRow.HERO to SettingsPage.Hero::class,
                SettingsRow.WARDROBE to SettingsPage.Wardrobe::class,
                SettingsRow.FAMILY to SettingsPage.Family::class,
                SettingsRow.REMINDER to SettingsPage.Reminder::class,
            )) {
                sut.open(row)
                runCurrent()
                assertTrue(kind.isInstance(sut.state.value.page), row.name)
                sut.closePage()
                assertNull(sut.state.value.page)
            }
        }

    @Test
    fun `given My family open, when its save closes it, then the list shows, and a late close closes no other page`() =
        runTest {
            val sut = settings()
            sut.open(SettingsRow.FAMILY)
            runCurrent()
            val family = (sut.state.value.page as SettingsPage.Family).model

            family.save()
            runCurrent()
            assertNull(sut.state.value.page)

            sut.open(SettingsRow.HERO)
            family.goBack()
            assertTrue(sut.state.value.page is SettingsPage.Hero)
        }

    @Test
    fun `given the wardrobe open, when the tab shows again, then it reads again, and not while it saves`() =
        runTest {
            val shown = MutableStateFlow(true)
            val sut = settings(shown)
            sut.open(SettingsRow.WARDROBE)
            runCurrent()
            val wardrobe = (sut.state.value.page as SettingsPage.Wardrobe).model
            assertEquals(1, wardrobeRead.reads)

            shown.value = false
            runCurrent()
            shown.value = true
            runCurrent()
            assertEquals(2, wardrobeRead.reads)

            val slow = outfit.slowNext()
            wardrobe.select("care", "hidden")
            runCurrent()
            shown.value = false
            runCurrent()
            shown.value = true
            runCurrent()
            assertEquals(2, wardrobeRead.reads)
            slow.complete(Unit)
            runCurrent()
            assertEquals(listOf(false, true, false), wardrobe.careSelection)
        }

    @Test
    fun `given a wardrobe that loaded, when the tab shows again and the read fails, then the wardrobe stays`() =
        runTest {
            val shown = MutableStateFlow(true)
            val sut = settings(shown)
            sut.open(SettingsRow.WARDROBE)
            runCurrent()
            val wardrobe = (sut.state.value.page as SettingsPage.Wardrobe).model

            wardrobeFails = true
            shown.value = false
            runCurrent()
            shown.value = true
            runCurrent()

            assertEquals(2, wardrobeRead.reads)
            assertTrue(wardrobe.state.value is WardrobeViewState.Loaded)
        }

    @Test
    fun `given a page open, when the screen is made again, then a new collector finds the page open`() =
        runTest {
            val sut = settings()
            sut.open(SettingsRow.FAMILY)
            runCurrent()
            val page = sut.state.value.page

            assertSame(page, sut.state.first().page)
        }

    @Test
    fun `given Export and import making a copy, when going back, then the page stays until it is done, then closes`() =
        runTest {
            makeCopy.makeGate = CompletableDeferred()
            val sut = settings()
            sut.open(SettingsRow.DATA)
            val page = (sut.state.value.page as SettingsPage.Data).model
            page.export()
            runCurrent()

            sut.closePage()
            assertSame(page, (sut.state.value.page as SettingsPage.Data).model)
            assertEquals(listOf(true), held)

            makeCopy.makeGate?.complete(Unit)
            runCurrent()
            sut.closePage()
            runCurrent()

            assertNull(sut.state.value.page)
            assertEquals(1, makeCopy.discards)
            assertEquals(false, held.last())
        }

    @Test
    fun `given Export and import with a copy made, when another tab shows, then the page closes and the copy goes`() =
        runTest {
            val shown = MutableStateFlow(true)
            val sut = settings(shown)
            sut.open(SettingsRow.DATA)
            (sut.state.value.page as SettingsPage.Data).model.export()
            runCurrent()

            shown.value = false
            runCurrent()

            assertNull(sut.state.value.page)
            assertEquals(1, makeCopy.discards)
        }

    @Test
    fun `given Export and import making a copy, when another tab shows, then the page stays`() =
        runTest {
            makeCopy.makeGate = CompletableDeferred()
            val shown = MutableStateFlow(true)
            val sut = settings(shown)
            sut.open(SettingsRow.DATA)
            (sut.state.value.page as SettingsPage.Data).model.export()
            runCurrent()

            shown.value = false
            runCurrent()

            assertTrue(sut.state.value.page is SettingsPage.Data)
        }

    @Test
    fun `given My family, when it has changes, then links are held until the dad discards them, which closes it`() =
        runTest {
            val sut = settings()
            sut.open(SettingsRow.FAMILY)
            runCurrent()
            assertTrue(work.held.value.isEmpty())
            val family = (sut.state.value.page as SettingsPage.Family).model

            family.setHasPartner(!HomeStub.profile.hasPartner)
            runCurrent()
            assertEquals(setOf(UnsavedScope.FAMILY), work.held.value)

            family.goBack()
            family.discard()
            runCurrent()
            assertNull(sut.state.value.page)
            assertTrue(work.held.value.isEmpty())
        }

    @Test
    fun `given a question open, when a link takes the dad to Adventure, then it is gone on return and pages stay`() =
        runTest {
            val shown = MutableStateFlow(true)
            val sut = settings(shown)
            sut.askToStartOver()
            sut.mailFailed()
            sut.open(SettingsRow.HERO)

            shown.value = false
            runCurrent()

            assertFalse(sut.state.value.isConfirmingStartOver)
            assertNull(sut.state.value.mailFallback)
            assertTrue(sut.state.value.page is SettingsPage.Hero)
        }

    private companion object {
        val burpCloth = GearItem("g1", Skill.CARE, "burpCloth", LocalizedText(el = "Πανάκι", en = "Burp cloth"))
        val heroChoice =
            HeroChoice(
                heroClasses = OnboardingStub.catalog.heroClasses,
                heroClassID = "h-cool",
                skinTone = HomeStub.profile.dadSkinTone,
                appearance = HomeStub.profile.dadAppearance,
                appearanceOptions = emptyList(),
            )
    }
}

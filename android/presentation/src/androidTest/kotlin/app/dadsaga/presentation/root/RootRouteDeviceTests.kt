package app.dadsaga.presentation.root

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.application.CameraShot
import app.dadsaga.application.LoadContentCatalogUseCase
import app.dadsaga.application.LoadPhotosUseCase
import app.dadsaga.application.PickedFile
import app.dadsaga.application.SaveProfileUseCase
import app.dadsaga.application.UpdateWeeklyReminderUseCase
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.WeeklyReminder
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import app.dadsaga.presentation.hero.HeroSettingsViewModel
import app.dadsaga.presentation.home.HomeUseCases
import app.dadsaga.presentation.home.HomeViewModel
import app.dadsaga.presentation.map.MapUseCases
import app.dadsaga.presentation.map.MapViewModel
import app.dadsaga.presentation.onboarding.OnboardingViewModel
import app.dadsaga.presentation.reminder.ReminderUseCases
import app.dadsaga.presentation.settings.AppInfo
import app.dadsaga.presentation.settings.AppLanguage
import app.dadsaga.presentation.settings.LanguageChoice
import app.dadsaga.presentation.settings.SettingsPages
import app.dadsaga.presentation.settings.SettingsRoot
import app.dadsaga.presentation.settings.SettingsUseCases
import app.dadsaga.presentation.settings.SettingsViewModel
import app.dadsaga.presentation.shared.HomeChoice
import app.dadsaga.presentation.shared.PreferencesChoice
import app.dadsaga.presentation.timeline.TimelineUseCases
import app.dadsaga.presentation.timeline.TimelineViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

/**
 * The root's screen with its view model and the Activity's lifecycle (ADR-0096 §3): the store is read again only when
 * the screen starts after a stop, as iOS's `onChange(of: scenePhase)`, never at the first start. Run by hand on the
 * emulator: `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class RootRouteDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun givenAStoreThatFails_whenTheScreenStartsThenStopsAndStartsAgain_thenItReadsOnceAtFirstAndOnceAfterTheStop() {
        val reads = AtomicInteger(0)
        val logged = AtomicInteger(0)
        val root =
            RootViewModel(
                getProfile = {
                    reads.incrementAndGet()
                    error("The store didn't open.")
                },
                logUnavailable = { logged.incrementAndGet() },
            )
        rule.setContent {
            DadSagaTheme(
                darkTheme = false,
                increasedContrast = false,
            ) { RootRoute(root, NO_FACTORY, TabFactories(NO_FACTORY, NO_FACTORY, NO_FACTORY, NO_FACTORY)) }
        }
        rule.waitForIdle()

        assertEquals(1, reads.get())
        assertEquals(1, logged.get())

        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.waitForIdle()

        assertEquals(2, reads.get())
        assertEquals(2, logged.get())
    }

    @Test
    fun givenAFamily_whenAdventureShowsThenTheAppComesBack_thenHomeIsTheTabsSessionsAndReadsOnceEachTime() {
        val reads = AtomicInteger(0)
        val made = AtomicInteger(0)
        val root =
            RootViewModel(
                getProfile = { PlayerProfile(UUID.randomUUID(), emptyList(), heroClassID = "hero") },
                logUnavailable = {},
            )
        // No family for home's read: it says so, which shows it is home that is drawn.
        val home =
            viewModelFactory {
                initializer {
                    made.incrementAndGet()
                    HomeViewModel(
                        HomeUseCases(
                            { _, _, _ ->
                                reads.incrementAndGet()
                                null
                            },
                            { _, _, _, _ -> error("Nothing is recorded here.") },
                            { _, _, _, _ -> error("Nothing is recorded here.") },
                            { error("Nothing is undone here.") },
                            { error("No title card is closed here.") },
                            NO_PHOTOS,
                            { _, _ -> null },
                            { _, _ -> error("Nothing is captured here.") },
                            { _, _, _, _, _ -> error("Nothing is edited here.") },
                            { error("Nothing is deleted here.") },
                            NO_REMINDER,
                            { error("No film is offered here.") },
                        ),
                        root.shows(RootTab.ADVENTURE),
                    )
                }
            }
        rule.setContent {
            DadSagaTheme(
                darkTheme = false,
                increasedContrast = false,
            ) { RootRoute(root, NO_FACTORY, TabFactories(home, NO_FACTORY, NO_FACTORY, SETTINGS)) }
        }
        rule.waitForIdle()

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        rule.onNodeWithText(Strings.noProfileFound.resolve(context.resourcesInAppLanguage())).assertIsDisplayed()
        assertEquals(1, reads.get())
        // The tabs session holds the one home the route made: asking it again makes none.
        val session = checkNotNull(root.tabsSession())
        rule.runOnIdle { ViewModelProvider.create(session, home)[HomeViewModel::class] }
        assertEquals(1, made.get())

        // Back from the background: home reads again, once.
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.waitForIdle()
        assertEquals(2, reads.get())

        // Another tab and back: `shows` reads once; leaving the tab is no stop for the background.
        rule.runOnIdle { root.select(RootTab.SETTINGS) }
        rule.runOnIdle { root.select(RootTab.ADVENTURE) }
        rule.waitForIdle()
        assertEquals(3, reads.get())
    }

    @Test
    fun givenAFamily_whenTheTimelineShows_thenItIsTheTabsSessionsAndReadsEachTimeItShows() {
        val reads = AtomicInteger(0)
        val made = AtomicInteger(0)
        val root =
            RootViewModel(
                getProfile = { PlayerProfile(UUID.randomUUID(), emptyList(), heroClassID = "hero") },
                logUnavailable = {},
            )
        // No entry: it says "No memories yet", which shows it is the timeline that is drawn.
        val timeline =
            viewModelFactory {
                initializer {
                    made.incrementAndGet()
                    TimelineViewModel(
                        TimelineUseCases(
                            { PlayerProfile(UUID.randomUUID(), emptyList(), heroClassID = "hero") },
                            {
                                reads.incrementAndGet()
                                emptyList()
                            },
                            { _, _ -> null },
                            { error("Nothing is deleted here.") },
                            { _, _, _ -> error("Nothing is edited here.") },
                            { _, _, _, _, _ -> error("Nothing is edited here.") },
                            NO_PHOTOS,
                        ),
                        root.shows(RootTab.TIMELINE),
                    )
                }
            }
        rule.runOnIdle { root.select(RootTab.TIMELINE) }
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                RootRoute(root, NO_FACTORY, TabFactories(NO_FACTORY, timeline, NO_FACTORY, SETTINGS))
            }
        }
        rule.waitForIdle()

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        rule.onNodeWithText(Strings.noMemoriesYet.resolve(context.resourcesInAppLanguage())).assertIsDisplayed()
        assertEquals(1, reads.get())
        // The tabs session holds the one timeline the route made: asking it again makes none.
        val session = checkNotNull(root.tabsSession())
        rule.runOnIdle { ViewModelProvider.create(session, timeline)[TimelineViewModel::class] }
        assertEquals(1, made.get())

        // Another tab and back: it reads again, once.
        rule.runOnIdle { root.select(RootTab.SETTINGS) }
        rule.runOnIdle { root.select(RootTab.TIMELINE) }
        rule.waitForIdle()
        assertEquals(2, reads.get())
        assertEquals(1, made.get())
    }

    @Test
    fun givenAFamily_whenTheMapShows_thenItIsTheTabsSessionsAndReadsEachTimeItShows() {
        val reads = AtomicInteger(0)
        val made = AtomicInteger(0)
        val root =
            RootViewModel(
                getProfile = { PlayerProfile(UUID.randomUUID(), emptyList(), heroClassID = "hero") },
                logUnavailable = {},
            )
        // No family for the map's read: it says so, which shows it is the map that is drawn.
        val map =
            viewModelFactory {
                initializer {
                    made.incrementAndGet()
                    MapViewModel(
                        MapUseCases { _, _, _ ->
                            reads.incrementAndGet()
                            null
                        },
                        root.shows(RootTab.MAP),
                        HomeChoice(),
                    )
                }
            }
        rule.runOnIdle { root.select(RootTab.MAP) }
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                RootRoute(root, NO_FACTORY, TabFactories(NO_FACTORY, NO_FACTORY, map, SETTINGS))
            }
        }
        rule.waitForIdle()

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        rule.onNodeWithText(Strings.noProfileFound.resolve(context.resourcesInAppLanguage())).assertIsDisplayed()
        assertEquals(1, reads.get())
        val session = checkNotNull(root.tabsSession())
        rule.runOnIdle { ViewModelProvider.create(session, map)[MapViewModel::class] }
        assertEquals(1, made.get())

        // Back from the background: the map reads again, once.
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.waitForIdle()
        assertEquals(2, reads.get())

        // Another tab and back: it reads again, once.
        rule.runOnIdle { root.select(RootTab.SETTINGS) }
        rule.runOnIdle { root.select(RootTab.MAP) }
        rule.waitForIdle()
        assertEquals(3, reads.get())
        assertEquals(1, made.get())
    }

    @Test
    fun givenSettingsWithYourHeroOpen_whenBackThenBackAgain_thenTheListShowsThenAdventure() {
        val root =
            RootViewModel(
                getProfile = { PlayerProfile(UUID.randomUUID(), emptyList(), heroClassID = "hero") },
                logUnavailable = {},
            )
        // No profile for the hero page's read: it says so, which shows the page is drawn.
        val settings = heroOnlySettings(root)
        val home =
            viewModelFactory {
                initializer {
                    HomeViewModel(
                        HomeUseCases(
                            { _, _, _ -> null },
                            { _, _, _, _ -> error("Nothing is recorded here.") },
                            { _, _, _, _ -> error("Nothing is recorded here.") },
                            { error("Nothing is undone here.") },
                            { error("No title card is closed here.") },
                            NO_PHOTOS,
                            { _, _ -> null },
                            { _, _ -> error("Nothing is captured here.") },
                            { _, _, _, _, _ -> error("Nothing is edited here.") },
                            { error("Nothing is deleted here.") },
                            NO_REMINDER,
                            { error("No film is offered here.") },
                        ),
                        root.shows(RootTab.ADVENTURE),
                    )
                }
            }
        rule.runOnIdle { root.select(RootTab.SETTINGS) }
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                RootRoute(root, NO_FACTORY, TabFactories(home, NO_FACTORY, NO_FACTORY, settings))
            }
        }
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resourcesInAppLanguage()
        val yourHero = Strings.yourHero.resolve(resources)
        rule.onNodeWithText(yourHero).performClick()
        rule.onNodeWithText(Strings.noProfileFound.resolve(resources)).assertIsDisplayed()

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        rule.onNodeWithText(yourHero).assertIsDisplayed()
        rule.onNodeWithText(Strings.noProfileFound.resolve(resources)).assertDoesNotExist()
        assertEquals(RootTab.SETTINGS, (root.state.value as RootViewState.Home).selectedTab)

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        assertEquals(RootTab.ADVENTURE, (root.state.value as RootViewState.Home).selectedTab)
    }

    @Test
    fun givenAFamily_whenASagaIsImported_thenAdventureIsBuiltAnewAndReadsIt() {
        val made = AtomicInteger(0)
        val root = familyRoot()
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                RootRoute(root, NO_FACTORY, TabFactories(countingHome(root, made), NO_FACTORY, NO_FACTORY, SETTINGS))
            }
        }
        rule.waitForIdle()
        assertEquals(1, made.get())

        rule.runOnIdle { root.sagaImported() }
        rule.waitForIdle()

        // The ended session's home is gone: the new generation makes its own.
        assertEquals(2, made.get())
        assertEquals(1, (root.state.value as RootViewState.Home).generation)
    }

    @Test
    fun givenAFamily_whenStartedOver_thenOnboardingOpens() {
        val root = familyRoot()
        val onboarding =
            viewModelFactory {
                initializer {
                    OnboardingViewModel(
                        loadCatalog = LoadContentCatalogUseCase { error("No catalog here.") },
                        saveProfile = SaveProfileUseCase { _, _ -> error("Nothing is saved here.") },
                        onFinished = {},
                    )
                }
            }
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                RootRoute(
                    root,
                    onboarding,
                    TabFactories(countingHome(root, AtomicInteger()), NO_FACTORY, NO_FACTORY, SETTINGS),
                )
            }
        }
        rule.waitForIdle()

        rule.runOnIdle { root.startedOver() }
        rule.waitForIdle()

        assertEquals(RootViewState.Onboarding, root.state.value)
        assertNotNull(root.onboardingSession())
    }

    @Test
    fun givenTheTabsHeld_whenShown_thenNoTabCanBeChosen() {
        val root = familyRoot()
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                RootRoute(
                    root,
                    NO_FACTORY,
                    TabFactories(countingHome(root, AtomicInteger()), NO_FACTORY, NO_FACTORY, SETTINGS),
                )
            }
        }
        rule.waitForIdle()

        rule.runOnIdle { root.setTabsHeld(true) }
        rule.waitForIdle()

        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resourcesInAppLanguage()
        rule.onNodeWithText(Strings.settings.resolve(resources)).assertIsNotEnabled()
        rule.onNodeWithText(Strings.map.resolve(resources)).assertIsNotEnabled()
    }

    /** A root with a family, so home opens. */
    private fun familyRoot() =
        RootViewModel(
            getProfile = { PlayerProfile(UUID.randomUUID(), emptyList(), heroClassID = "hero") },
            logUnavailable = {},
        )

    /** Home, reading no family; [made] counts the view models made. */
    private fun countingHome(
        root: RootViewModel,
        made: AtomicInteger,
    ): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                made.incrementAndGet()
                HomeViewModel(
                    HomeUseCases(
                        { _, _, _ -> null },
                        { _, _, _, _ -> error("Nothing is recorded here.") },
                        { _, _, _, _ -> error("Nothing is recorded here.") },
                        { error("Nothing is undone here.") },
                        { error("No title card is closed here.") },
                        NO_PHOTOS,
                        { _, _ -> null },
                        { _, _ -> error("Nothing is captured here.") },
                        { _, _, _, _, _ -> error("Nothing is edited here.") },
                        { error("Nothing is deleted here.") },
                        NO_REMINDER,
                        { error("No film is offered here.") },
                    ),
                    root.shows(RootTab.ADVENTURE),
                )
            }
        }

    /** Settings whose "Your hero" opens, reading no profile; no other page opens. */
    private fun heroOnlySettings(root: RootViewModel): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                SettingsViewModel(
                    SettingsPages(
                        makeHero = { scope ->
                            HeroSettingsViewModel({ null }, { error("Nothing is saved here.") }, scope)
                        },
                        makeWardrobe = { error("The wardrobe isn't opened here.") },
                        makeFamily = { _, _ -> error("My family isn't opened here.") },
                        makeDataExport = { _, _, _ -> error("Export and import isn't opened here.") },
                        makeReminder = { error("The reminder isn't opened here.") },
                    ),
                    root.shows(RootTab.SETTINGS),
                    NO_ROOT,
                    NO_USE_CASES,
                    AUTOMATIC,
                    NO_INFO,
                )
            }
        }

    private companion object {
        /** Settings' list only: nothing is stored, started over or imported here. */
        val NO_ROOT = SettingsRoot(MutableStateFlow(PreferencesChoice()), {}, {}, {}, {})
        val NO_USE_CASES = SettingsUseCases({ error("Nothing is stored here.") }, { error("Nothing is deleted here.") })
        val NO_INFO = AppInfo(version = "0.1.0", build = "1", androidRelease = "16")
        val AUTOMATIC =
            object : AppLanguage {
                override fun current() = LanguageChoice.AUTOMATIC

                override fun set(choice: LanguageChoice) = error("The language isn't changed here.")
            }

        /** The store fails, so neither onboarding nor home opens. */
        val NO_FACTORY = object : ViewModelProvider.Factory {}

        /** Settings, as "another tab": its list only, no page opened. */
        val SETTINGS =
            viewModelFactory {
                initializer {
                    SettingsViewModel(
                        SettingsPages(
                            makeHero = { error("No page is opened here.") },
                            makeWardrobe = { error("No page is opened here.") },
                            makeFamily = { _, _ -> error("No page is opened here.") },
                            makeDataExport = { _, _, _ -> error("No page is opened here.") },
                            makeReminder = { error("The reminder isn't opened here.") },
                        ),
                        flowOf(false),
                        NO_ROOT,
                        NO_USE_CASES,
                        AUTOMATIC,
                        NO_INFO,
                    )
                }
            }

        /** Never read: no quest is done here, so home asks nothing about the reminder. */
        val NO_REMINDER =
            ReminderUseCases(
                { error("The reminder isn't read here.") },
                object : UpdateWeeklyReminderUseCase {
                    override suspend fun execute(
                        reminder: WeeklyReminder,
                        date: Instant,
                    ) = error("The reminder isn't changed here.")

                    override suspend fun permissionAnswered(date: Instant) = error("Nobody is asked here.")
                },
                { error("No note is scheduled here.") },
                CoroutineScope(SupervisorJob()),
            )

        val NO_PHOTOS =
            object : LoadPhotosUseCase {
                override suspend fun picked(
                    photo: PickedFile,
                    readsTakenDate: Boolean,
                ) = error("No photo is picked here.")

                override suspend fun newCameraShot() = error("No photo is taken here.")

                override suspend fun cameraShot(shot: CameraShot) = error("No photo is taken here.")

                override suspend fun discard(shot: CameraShot) = Unit
            }
    }
}

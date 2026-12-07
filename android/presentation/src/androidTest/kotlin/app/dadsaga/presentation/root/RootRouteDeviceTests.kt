package app.dadsaga.presentation.root

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.application.CameraShot
import app.dadsaga.application.LoadPhotosUseCase
import app.dadsaga.application.PickedFile
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import app.dadsaga.presentation.home.HomeUseCases
import app.dadsaga.presentation.home.HomeViewModel
import app.dadsaga.presentation.map.MapUseCases
import app.dadsaga.presentation.map.MapViewModel
import app.dadsaga.presentation.shared.HomeChoice
import app.dadsaga.presentation.timeline.TimelineUseCases
import app.dadsaga.presentation.timeline.TimelineViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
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
            ) { RootRoute(root, NO_FACTORY, NO_FACTORY, NO_FACTORY, NO_FACTORY) }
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
                        ),
                        root.shows(RootTab.ADVENTURE),
                    )
                }
            }
        rule.setContent {
            DadSagaTheme(
                darkTheme = false,
                increasedContrast = false,
            ) { RootRoute(root, NO_FACTORY, home, NO_FACTORY, NO_FACTORY) }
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
                RootRoute(root, NO_FACTORY, NO_FACTORY, timeline, NO_FACTORY)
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
                RootRoute(root, NO_FACTORY, NO_FACTORY, NO_FACTORY, map)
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

    private companion object {
        /** The store fails, so neither onboarding nor home opens. */
        val NO_FACTORY = object : ViewModelProvider.Factory {}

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

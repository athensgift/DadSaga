package app.dadsaga.presentation.map

import app.dadsaga.domain.BossFight
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Quest
import app.dadsaga.domain.Skill
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.home.ControlledOverview
import app.dadsaga.presentation.home.HomeStores
import app.dadsaga.presentation.home.HomeStub
import app.dadsaga.presentation.home.HomeViewModel
import app.dadsaga.presentation.home.home
import app.dadsaga.presentation.home.loaded
import app.dadsaga.presentation.home.loadedState
import app.dadsaga.presentation.shared.HomeChoice
import app.dadsaga.presentation.shared.SagaTexts
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import app.dadsaga.localization.LocalizedText as Text

/**
 * The map and home sharing one choice (ADR-0106 §2, §4), named as iOS's suite "HomeViewModel, world map" in
 * `WorldMapTests.swift`: there home's presenter owns the map, here the map's view model chooses and home reads.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WorldMapTests {
    private val text = HomeStub.text
    private val catalog =
        ContentCatalog(
            worlds =
                listOf(
                    World("w1", 1, LocalizedText("Βάλτος", "Swamp"), text, WorldSpan.Months(0, 8)),
                    World("w2", 2, LocalizedText("Πεδιάδα", "Plains"), text, WorldSpan.Months(9, 24)),
                    World("w3", 3, LocalizedText("Χώρα", "Land"), text, WorldSpan.Months(25, 41)),
                ),
            quests =
                listOf(
                    Quest("q1", "w1", text, text, Skill.CARE, 20, 0),
                    Quest("q2", "w2", text, text, Skill.PLAY, 20, 9),
                    Quest("q2-late", "w2", text, text, Skill.PLAY, 20, 18),
                    Quest("q3", "w3", text, text, Skill.CARE, 20, 30),
                    Quest("q3-old", "w3", text, text, Skill.CARE, 20, 25, isRetired = true),
                ),
            bosses = listOf(BossFight("b3", "w3", text, text, listOf(text), text, Skill.CARE, 100, 36)),
            firsts = HomeStub.catalog.firsts,
            heroClasses = HomeStub.catalog.heroClasses,
        )

    /** Home and the map over the same stores and one choice; Adventure shows first. */
    private inner class Tabs(
        scope: TestScope,
        stores: HomeStores,
        overview: ControlledOverview = ControlledOverview(stores.overview()),
    ) {
        private val choice = HomeChoice()
        private val homeShown = MutableStateFlow(true)
        private val mapShown = MutableStateFlow(false)
        private val testScope = scope
        val home: HomeViewModel = scope.home(overview, homeShown, choice = choice)
        val map: MapViewModel = scope.map(overview, choice, mapShown)

        fun openMap() {
            homeShown.value = false
            mapShown.value = true
            testScope.runCurrent()
        }

        /** A tap on a stop: the world chosen, then Adventure, as `MapRoute` and the root do. */
        fun tap(worldID: String) {
            map.choose(worldID)
            showAdventure()
        }

        fun showAdventure() {
            mapShown.value = false
            homeShown.value = true
            testScope.runCurrent()
        }

        fun backToCurrentWorld() {
            home.showCurrentWorld()
            testScope.runCurrent()
        }
    }

    private fun TestScope.tabs(stores: HomeStores = HomeStores(HomeStub.profile, catalog)) = Tabs(this, stores)

    @Test
    fun `given a 10-month-old, when the map opens, then each world's status, ages, progress and ideal start show`() =
        runTest {
            val sut = tabs()
            sut.openMap()

            val map = sut.map.mapContent
            assertEquals(Text.Joined(listOf(Text.Verbatim("Νίκος"), Strings.monthsOld(10))), map.subtitle)
            assertTrue(map.childTabs.isEmpty())
            assertEquals(
                listOf(WorldStatus.VISITED, WorldStatus.CURRENT, WorldStatus.AHEAD),
                map.stops.map { it.status },
            )
            assertEquals(
                listOf(
                    Strings.monthsRange(0, 8),
                    Strings.monthsRange(9, 24),
                    Strings.yearsRange(Text.Verbatim("2"), Text.Verbatim("3½")),
                ),
                map.stops.map { it.ageRange },
            )
            assertEquals(listOf(null, Strings.youAreHere, null), map.stops.map { it.tag })
            val none = SagaTexts.worldProgress(0, 0)
            assertEquals(listOf(none, none, null), map.stops.map { it.progress })
            assertEquals(
                listOf(null, null, Strings.ideallyFromYears(Text.Verbatim("2"))),
                map.stops.map { it.idealLine },
            )
            assertEquals(listOf(false, true, false), map.stops.map { it.isShown })
            assertEquals(listOf(1, 2, 3), map.stops.map { it.number })
        }

    @Test
    fun `given an earlier world, when tapping it, then home shows its quests with a way back, until going back`() =
        runTest {
            val stores = HomeStores(HomeStub.profile, catalog)
            val sut = tabs(stores)
            assertEquals(
                listOf("q2"),
                sut.home.loaded.cards
                    .map { it.id },
            )
            sut.openMap()

            sut.tap("w1")

            val content = sut.home.loaded
            assertEquals(Text.Bilingual("Βάλτος", "Swamp"), content.worldTitle)
            assertEquals(listOf("q1"), content.cards.map { it.id })
            assertTrue(content.showsAnotherWorld)
            assertNull(content.idealLine)
            sut.openMap()
            val swamp =
                sut.map.mapContent.stops
                    .first()
            assertTrue(swamp.isShown)
            assertEquals(Strings.showingNow, swamp.tag)

            stores.add(HomeStub.entry(ProgressEvent.Kind.Quest("q1")))
            sut.showAdventure()
            sut.openMap()
            assertEquals(
                SagaTexts.worldProgress(1, 0),
                sut.map.mapContent.stops
                    .first()
                    .progress,
            )

            sut.showAdventure()
            sut.backToCurrentWorld()
            assertFalse(sut.home.loaded.showsAnotherWorld)
            assertEquals(
                listOf("q2"),
                sut.home.loaded.cards
                    .map { it.id },
            )
        }

    @Test
    fun `given a world ahead, when tapping it, then home offers all its cards and says when it is ideal`() =
        runTest {
            val sut = tabs()
            sut.openMap()

            sut.tap("w3")

            val content = sut.home.loaded
            assertEquals(Text.Bilingual("Χώρα", "Land"), content.worldTitle)
            assertEquals(listOf("q3", "b3"), content.cards.map { it.id })
            assertEquals(Strings.ideallyFromYears(Text.Verbatim("2")), content.idealLine)
            assertTrue(content.showsAnotherWorld)
            sut.openMap()
            assertEquals(
                Strings.showingNow,
                sut.map.mapContent.stops
                    .last()
                    .tag,
            )
        }

    @Test
    fun `given the current world, when home shows it, then its own cards come with the child's age, no way back`() =
        runTest {
            val sut = tabs()

            assertEquals(
                listOf("q2"),
                sut.home.loaded.cards
                    .map { it.id },
            )
            assertNull(sut.home.loaded.idealLine)
            assertFalse(sut.home.loaded.showsAnotherWorld)
        }

    @Test
    fun `given a world the catalog doesn't have, when choosing it, then nothing changes`() =
        runTest {
            val sut = tabs()
            sut.openMap()

            sut.tap("w9")

            assertFalse(sut.home.loaded.showsAnotherWorld)
            assertEquals(Text.Bilingual("Πεδιάδα", "Plains"), sut.home.loaded.worldTitle)
        }

    @Test
    fun `given another world is shown, when choosing another child on the map, then her current world shows on home`() =
        runTest {
            val sut = tabs(HomeStores(HomeStub.family, catalog))
            sut.openMap()
            sut.tap("w3")
            sut.openMap()

            sut.map.selectChild(HomeStub.eleni.id)
            runCurrent()

            val map = sut.map.mapContent
            assertNull(map.subtitle)
            assertEquals(HomeStub.eleni.id, map.selectedChildID)
            assertEquals(Text.Joined(listOf(Text.Verbatim("Ελένη"), Strings.yearsOld(5))), map.selectedChildLine)
            // Ελένη is past the last world: every world visited, none current, none shown on home.
            assertEquals(List(3) { WorldStatus.VISITED }, map.stops.map { it.status })
            assertTrue(map.stops.none { it.isShown })
            sut.tap("w1")
            sut.backToCurrentWorld()
            assertEquals(HomeStub.eleni.id, sut.home.loaded.selectedChildID)
            assertFalse(sut.home.loaded.showsAnotherWorld)
        }

    @Test
    fun `given a world chosen, when home's read of it fails, then the next read shows the world home still shows`() =
        runTest {
            val stores = HomeStores(HomeStub.profile, catalog)
            val overview = ControlledOverview(stores.overview())
            val sut = Tabs(this, stores, overview)
            val before = sut.home.loaded.worldTitle
            sut.openMap()
            overview.fails = true

            sut.tap("w1")
            assertEquals(before, sut.home.loaded.worldTitle)

            overview.fails = false
            sut.openMap()
            assertTrue(
                sut.map.mapContent.stops[1]
                    .isShown,
            )
            sut.showAdventure()
            assertEquals(before, sut.home.loaded.worldTitle)
            assertFalse(sut.home.loaded.showsAnotherWorld)
        }

    @Test
    fun `given a world tapped, when Adventure shows before home's read ends, then the world it showed isn't drawn`() =
        runTest {
            val stores = HomeStores(HomeStub.profile, catalog)
            val overview = ControlledOverview(stores.overview())
            val sut = Tabs(this, stores, overview)
            sut.openMap()
            overview.holds = true

            sut.tap("w1")
            assertTrue(sut.home.loadedState.awaitsChoice)

            overview.release()
            runCurrent()
            assertFalse(sut.home.loadedState.awaitsChoice)
            assertEquals(Text.Bilingual("Βάλτος", "Swamp"), sut.home.loaded.worldTitle)
        }

    @Test
    fun `given a world tapped, when home's read of it fails, then home is drawn again as it was`() =
        runTest {
            val stores = HomeStores(HomeStub.profile, catalog)
            val overview = ControlledOverview(stores.overview())
            val sut = Tabs(this, stores, overview)
            val before = sut.home.loaded.worldTitle
            sut.openMap()
            overview.holds = true

            sut.tap("w1")
            overview.fails = true
            overview.release()
            runCurrent()

            assertFalse(sut.home.loadedState.awaitsChoice)
            assertEquals(before, sut.home.loaded.worldTitle)
        }

    @Test
    fun `given nothing chosen on the map, when Adventure shows again, then home stays drawn while it reads`() =
        runTest {
            val stores = HomeStores(HomeStub.profile, catalog)
            val overview = ControlledOverview(stores.overview())
            val sut = Tabs(this, stores, overview)
            val before = sut.home.loaded.worldTitle
            sut.openMap()
            overview.holds = true

            sut.showAdventure()

            assertFalse(sut.home.loadedState.awaitsChoice)
            assertEquals(before, sut.home.loaded.worldTitle)
        }

    @Test
    fun `given a world tapped, when the map shows again before its read ends, then it marks that world`() =
        runTest {
            val stores = HomeStores(HomeStub.profile, catalog)
            val overview = ControlledOverview(stores.overview())
            val sut = Tabs(this, stores, overview)
            sut.openMap()
            sut.tap("w1")
            overview.holds = true

            sut.openMap()

            assertEquals(
                listOf("w1"),
                sut.map.mapContent.stops
                    .filter { it.isShown }
                    .map { it.id },
            )
            sut.showAdventure()
            sut.backToCurrentWorld()
            sut.openMap()
            assertEquals(
                listOf("w2"),
                sut.map.mapContent.stops
                    .filter { it.isShown }
                    .map { it.id },
            )
        }

    @Test
    fun `given another child chosen on home, when the map shows before its read ends, then it isn't drawn till then`() =
        runTest {
            val stores = HomeStores(HomeStub.family, catalog)
            val overview = ControlledOverview(stores.overview())
            val sut = Tabs(this, stores, overview)
            sut.openMap()
            sut.showAdventure()
            sut.home.selectChild(HomeStub.eleni.id)
            runCurrent()
            overview.holds = true

            sut.openMap()
            assertTrue((sut.map.state.value as MapViewState.Loaded).awaitsChoice)

            overview.release()
            runCurrent()
            assertFalse((sut.map.state.value as MapViewState.Loaded).awaitsChoice)
            assertEquals(HomeStub.eleni.id, sut.map.mapContent.selectedChildID)
        }
}

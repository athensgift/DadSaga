package app.dadsaga.presentation.home

import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadTitle
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.localization.Strings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.milliseconds
import app.dadsaga.localization.LocalizedText as Text

/** Celebrations and title cards (ADR-0100 §3, §4), iOS's "HomeViewModel, celebrations and title cards". */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeCelebrationTests {
    private val newToTheJourney = Text.Bilingual("Νέος στο ταξίδι", "New to the journey")
    private val inWaiting = Text.Bilingual("Σε αναμονή", "In waiting")

    @Test
    fun `given a quest, when it is completed, then the celebration says which skill grew, with no badge or title`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))

            record(sut)

            val celebration = requireNotNull(sut.loadedState.celebration)
            assertEquals(Strings.yourCareGrew, celebration.skill)
            assertNull(celebration.badge)
            assertEquals(Celebration.Highlight.QUEST, celebration.highlight)
            assertEquals(Text.Joined(listOf(Strings.yourCareGrew), ", "), celebration.announcement)
        }

    @Test
    fun `given a boss and a plain quest, when haptics are on, then the boss taps heavily and the quest not at all`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))

            record(sut, "b1")
            val boss = sut.loadedState.celebration!!
            assertEquals(Text.Bilingual("β", "b"), boss.badge)
            assertEquals(CelebrationHaptic.HEAVY, boss.haptic(isEnabled = true))

            record(sut, "q1")
            assertNull(sut.loadedState.celebration!!.haptic(isEnabled = true))
        }

    @Test
    fun `given haptics are off, when a boss is celebrated, then nothing taps`() {
        val boss = Celebration(1, Strings.yourCareGrew, Text.Verbatim("badge"))

        assertNull(boss.haptic(isEnabled = false))
        assertEquals(CelebrationHaptic.SUCCESS, boss.copy(moment = Text.Verbatim("first")).haptic(isEnabled = true))
    }

    @Test
    fun `given a celebration, when 2_2 seconds pass, then it goes, and a newer one keeps its own time`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))

            record(sut)
            val first = sut.loadedState.celebration!!.id
            pass(1_000.milliseconds)
            record(sut)
            val second = sut.loadedState.celebration!!.id
            assertTrue(second > first)

            // The first's time would be up here: the second's isn't.
            pass(1_500.milliseconds)
            assertEquals(second, sut.loadedState.celebration?.id)
            pass(700.milliseconds)
            assertNull(sut.loadedState.celebration)
        }

    @Test
    fun `given the first quest, when it is recorded, then a calm card says the new title, its level and its gear`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            assertNull(sut.loadedState.titleCard)

            record(sut)

            val card = requireNotNull(sut.loadedState.titleCard)
            assertEquals("t1", card.titleID)
            assertEquals(Strings.youBecame(newToTheJourney), card.title)
            assertEquals(Strings.level(1), card.level)
            assertEquals(
                Strings.youGot(Text.AndList(listOf(Text.Bilingual("Πανάκι", "Burp cloth"), Text.Bilingual("x", "x")))),
                card.message,
            )
            // No XP, level-up or next title anywhere in the celebration.
            assertEquals(Strings.yourCareGrew, sut.loadedState.celebration?.skill)
        }

    @Test
    fun `given a title that brings no gear, when its card appears, then it says the heading and the level only`() =
        runTest {
            val stub = HomeStub.catalog
            val catalog =
                ContentCatalog(
                    worlds = stub.worlds,
                    quests = stub.quests,
                    bosses = stub.bosses,
                    firsts = stub.firsts,
                    heroClasses = stub.heroClasses,
                    gear = stub.gear,
                    titles =
                        listOf(
                            DadTitle("t0", 0, 0, 0, name = inWaiting.toDomain()),
                            DadTitle("t1", 1, 1, 20, name = newToTheJourney.toDomain()),
                        ),
                    skillCurves = stub.skillCurves,
                )
            val stores = HomeStores(HomeStub.profile, catalog)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))

            record(sut)

            val card = sut.loadedState.titleCard!!
            assertNull(card.message)
            assertEquals(
                Text.Joined(
                    listOf(
                        Strings.youBecame(newToTheJourney),
                        Text.Joined(listOf(Strings.level(1), Text.Verbatim(".")), ""),
                    ),
                    " ",
                ),
                card.announcement,
            )
        }

    @Test
    fun `given a title card, when closed, then it goes at once, is kept seen and stays gone through a read`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val recording = ControlledRecording(stores)
            val sut = home(stores.overview(), recording = recording)
            record(sut)

            sut.closeTitleCard()
            assertNull(sut.loadedState.titleCard)
            runCurrent()

            assertEquals(listOf("t1"), recording.markedSeen)
            assertEquals("t1", stores.standing.kept.seenTitleID)
            assertFalse(sut.loadedState.isSaving)
            sut.onForeground()
            runCurrent()
            assertNull(sut.loadedState.titleCard)
        }

    @Test
    fun `given a title card whose close fails to save, when home reads again, then it stays closed for the session`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val recording = ControlledRecording(stores).apply { markSeenFails = true }
            val sut = home(stores.overview(), recording = recording)
            record(sut)

            sut.closeTitleCard()
            runCurrent()
            sut.onForeground()
            runCurrent()

            assertNull(sut.loadedState.titleCard)
            assertFalse(sut.loadedState.isSaving)
        }

    @Test
    fun `given a quest that crossed a title, when it is undone, then the title, level, card and gear are as before`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            val before = sut.loaded

            record(sut)
            sut.undoLastRecord()
            runCurrent()

            assertNull(sut.loadedState.titleCard)
            assertEquals(before.title, sut.loaded.title)
            assertEquals(before.hero, sut.loaded.hero)
            assertNull(
                sut.loaded.cards
                    .first { it.id == "q1" }
                    .footnote,
            )
        }

    @Test
    fun `given a title card closed, when its quest is undone and done again, then the card comes again`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            record(sut)
            sut.closeTitleCard()
            runCurrent()

            sut.undoLastRecord()
            runCurrent()
            record(sut)

            assertEquals("t1", sut.loadedState.titleCard?.titleID)
        }

    @Test
    fun `given two quests, the first crossing a title, when the second is undone, then the first's title stays`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            record(sut)
            val title = sut.loaded.title

            record(sut)
            sut.undoLastRecord()
            runCurrent()

            assertEquals(title, sut.loaded.title)
            assertEquals("t1", sut.loadedState.titleCard?.titleID)
            assertEquals(
                Strings.doneTimes(1),
                sut.loaded.cards
                    .first { it.id == "q1" }
                    .footnote,
            )
        }

    @Test
    fun `given a card, when a second quest is recorded, the card closed and that quest undone, it stays closed`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            record(sut)
            record(sut)
            sut.closeTitleCard()
            runCurrent()

            sut.undoLastRecord()
            runCurrent()

            assertNull(sut.loadedState.titleCard)
        }

    @Test
    fun `given a save under way, when the title card is closed, then it waits its turn and the tap does nothing yet`() =
        runTest {
            val stores =
                HomeStores(HomeStub.profile, events = listOf(HomeStub.entry(ProgressEvent.Kind.Quest("q1"))))
            val recording = ControlledRecording(stores)
            val sut = home(stores.overview(), recording = recording)
            assertNotNull(sut.loadedState.titleCard)
            recording.holds = true
            sut.selectCard("q1")
            sut.completeSelectedQuest()
            runCurrent()

            sut.closeTitleCard()

            assertNotNull(sut.loadedState.titleCard)
            assertTrue(recording.markedSeen.isEmpty())
            recording.release()
            runCurrent()
            sut.closeTitleCard()
            runCurrent()
            assertEquals(listOf("t1"), recording.markedSeen)
        }

    private fun Text.Bilingual.toDomain() = LocalizedText(el = el, en = en)
}

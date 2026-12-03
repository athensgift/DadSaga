package app.dadsaga.presentation.home

import app.dadsaga.domain.Child
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.localization.Strings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import app.dadsaga.localization.LocalizedText as Text

/**
 * The quest and boss sheets and recording them (ADR-0099 §4), iOS's `HomeViewModelTests` and
 * `HomeWhenThingsGoWrongTests`, the sheets' part, and Android's own cases for its save.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeSheetTests {
    private val maria = Child(name = "Μαρία", birthDay = HomeStub.todayDay.addingMonths(-30))
    private val twoChildren =
        PlayerProfile(id = HomeStub.profile.id, children = listOf(HomeStub.niko, maria), heroClassID = "h-cool")

    @Test
    fun `given a quest, when it is done, then the sheet closes, the title rises and the card reads Done 1 times`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            val titleBefore = sut.loaded.title

            sut.selectCard("q1")
            val quest = sut.sheet?.card as QuestDetail
            assertEquals(Text.Bilingual("Αποστολή", "Quest"), quest.title)
            assertEquals(Strings.care, quest.reward)

            sut.completeSelectedQuest()
            runCurrent()

            assertNull(sut.sheet)
            assertNotEquals(titleBefore, sut.loaded.title)
            assertEquals(
                Strings.doneTimes(1),
                sut.loaded.cards
                    .first { it.id == "q1" }
                    .footnote,
            )
        }

    @Test
    fun `given a boss, when it is beaten, then its card reads Defeated and its sheet opens recorded`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))

            sut.selectCard("b1")
            val boss = sut.sheet?.card as BossDetail
            assertEquals(Text.Bilingual("ι", "i"), boss.intro)
            assertEquals(listOf(Text.Bilingual("βήμα", "step")), boss.guide)
            assertEquals(Text.Bilingual("β", "b"), boss.reward)
            assertNull(boss.recorded)

            sut.defeatSelectedBoss()
            runCurrent()

            val defeated = Text.Joined(listOf(Strings.defeated, Text.Bilingual("β", "b")))
            assertNull(sut.sheet)
            assertEquals(
                defeated,
                sut.loaded.cards
                    .first { it.id == "b1" }
                    .footnote,
            )
            sut.selectCard("b1")
            assertEquals(defeated, (sut.sheet?.card as BossDetail).recorded)
        }

    @Test
    fun `given a save that fails, when trying again, then the error shows, then goes while it saves`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val recording = ControlledRecording(stores).apply { fails = true }
            val sut = home(stores.overview(), recording = recording)
            sut.selectCard("q1")

            sut.completeSelectedQuest()
            runCurrent()
            assertEquals(Strings.saveFailed, sut.sheet?.error)
            assertEquals(false, sut.loadedState.isSaving)

            recording.fails = false
            recording.holds = true
            sut.completeSelectedQuest()
            runCurrent()
            assertNull(sut.sheet?.error)
            assertEquals(true, sut.loadedState.isSaving)

            recording.release()
            runCurrent()
            assertNull(sut.sheet)
        }

    @Test
    fun `given a second child shown, when her quest is done, then it is recorded with her`() =
        runTest {
            val stores = HomeStores(twoChildren)
            val recording = ControlledRecording(stores)
            val sut = home(stores.overview(), recording = recording)
            sut.selectChild(maria.id)
            runCurrent()

            sut.selectCard("q2")
            sut.completeSelectedQuest()
            runCurrent()

            assertEquals(listOf(maria.id), recording.recordedWith)
        }

    @Test
    fun `given a save under way, when confirming again, then it records once`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val recording = ControlledRecording(stores).apply { holds = true }
            val sut = home(stores.overview(), recording = recording)
            sut.selectCard("q1")

            sut.completeSelectedQuest()
            runCurrent()
            sut.completeSelectedQuest()
            runCurrent()
            recording.release()
            runCurrent()

            assertEquals(1, recording.recordedWith.size)
            assertEquals(
                Strings.doneTimes(1),
                sut.loaded.cards
                    .first { it.id == "q1" }
                    .footnote,
            )
        }

    @Test
    fun `given a save under way, when closing or opening another card, then the sheet stays`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val recording = ControlledRecording(stores).apply { holds = true }
            val sut = home(stores.overview(), recording = recording)
            sut.selectCard("q1")
            sut.completeSelectedQuest()
            runCurrent()

            sut.dismissSheet()
            sut.selectCard("b1")

            assertEquals("q1", sut.sheet?.card?.id)
            recording.release()
            runCurrent()
        }

    @Test
    fun `given a sheet open, when home reads again on coming back, then the sheet stays as it was`() =
        runTest {
            val overview = ControlledOverview(HomeStores(HomeStub.profile).overview())
            val sut = home(overview)
            sut.selectCard("q1")
            val before = sut.sheet

            sut.onForeground()
            runCurrent()

            assertEquals(2, overview.reads)
            assertEquals(before, sut.sheet)
        }

    @Test
    fun `given a boss already beaten with this child, when confirming, then nothing is recorded`() =
        runTest {
            val beaten = HomeStub.entry(ProgressEvent.Kind.Boss("b1"))
            val stores = HomeStores(HomeStub.profile, events = listOf(beaten))
            val recording = ControlledRecording(stores)
            val sut = home(stores.overview(), recording = recording)
            sut.selectCard("b1")
            assertNotNull((sut.sheet?.card as BossDetail).recorded)

            sut.defeatSelectedBoss()
            runCurrent()

            assertTrue(recording.recordedWith.isEmpty())
            assertNotNull(sut.sheet)
        }

    @Test
    fun `given a save done, when home is still reading, then the sheet waits for the read`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val overview = ControlledOverview(stores.overview())
            val sut = home(overview, recording = ControlledRecording(stores))
            sut.selectCard("q1")
            overview.holds = true

            sut.completeSelectedQuest()
            runCurrent()
            assertEquals(true, sut.loadedState.isSaving)
            assertNull(
                sut.loaded.cards
                    .first { it.id == "q1" }
                    .footnote,
            )

            overview.holds = false
            overview.held.forEach { it.complete(Unit) }
            runCurrent()
            assertNull(sut.sheet)
            assertEquals(
                Strings.doneTimes(1),
                sut.loaded.cards
                    .first { it.id == "q1" }
                    .footnote,
            )
        }

    @Test
    fun `given an unknown card, when selected, then no sheet opens`() =
        runTest {
            val sut = home(HomeStores(HomeStub.profile).overview())

            sut.selectCard("nothing")

            assertNull(sut.sheet)
            assertFalse(sut.loadedState.situationalOpen)
        }

    @Test
    fun `given a sheet open and idle, when closed or another card is tapped, then it goes or is replaced`() =
        runTest {
            val sut = home(HomeStores(HomeStub.profile).overview())
            sut.selectCard("q1")

            sut.selectCard("b1")
            assertEquals("b1", sut.sheet?.card?.id)

            sut.dismissSheet()
            assertNull(sut.sheet)
        }
}

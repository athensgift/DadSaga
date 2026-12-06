package app.dadsaga.presentation.home

import app.dadsaga.domain.Child
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.LastJournal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** "Last time (Nov 3) you wrote:" on the quest and boss sheets (ADR-0103 §9), iOS's last-journal cases. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeLastJournalTests {
    private val quest = ProgressEvent.Kind.Quest("q1")
    private val boss = ProgressEvent.Kind.Boss("b1")
    private val yesterday: Instant = HomeStub.today.minus(Duration.ofDays(1))

    private fun day(instant: Instant) = LocalizedText.DayMonth(instant.atZone(ZoneOffset.UTC).toLocalDate())

    private fun entry(
        kind: ProgressEvent.Kind,
        note: String?,
        photoIDs: List<String> = emptyList(),
        date: Instant = yesterday,
        child: Child = HomeStub.niko,
    ) = HomeStub.entry(kind, child, date, note).copy(photoIDs = photoIDs)

    @Test
    fun `given a note and photos, when the sheet opens, then it reads Last time you wrote with both`() =
        runTest {
            val events = listOf(entry(quest, "He laughed", listOf("a", "b")))
            val sut = home(HomeStores(HomeStub.profile, events = events).overview())
            sut.selectCard("q1")

            assertEquals(
                LastJournal(Strings.lastTimeYouWrote(day(yesterday)), "He laughed", listOf("a", "b")),
                (sut.sheet?.card as QuestDetail).lastJournal,
            )
        }

    @Test
    fun `given photos alone, when the sheet opens, then it reads Last time with no note`() =
        runTest {
            val events = listOf(entry(quest, null, listOf("a")))
            val sut = home(HomeStores(HomeStub.profile, events = events).overview())
            sut.selectCard("q1")

            assertEquals(
                LastJournal(Strings.lastTime(day(yesterday)), null, listOf("a")),
                (sut.sheet?.card as QuestDetail).lastJournal,
            )
        }

    @Test
    fun `given no note and no photo, when the sheet opens, then there is no last journal`() =
        runTest {
            val sut = home(HomeStores(HomeStub.profile, events = listOf(entry(quest, null))).overview())
            sut.selectCard("q1")
            assertNull((sut.sheet?.card as QuestDetail).lastJournal)
        }

    @Test
    fun `given another child's note, when this child's sheet opens, then there is no last journal`() =
        runTest {
            val maria = Child(name = "Μαρία", birthDay = HomeStub.todayDay.addingMonths(-30))
            val profile =
                PlayerProfile(id = HomeStub.profile.id, children = listOf(HomeStub.niko, maria), heroClassID = "h-cool")
            val events = listOf(entry(quest, "hers", child = maria))
            val sut = home(HomeStores(profile, events = events).overview())
            sut.selectCard("q1")
            assertNull((sut.sheet?.card as QuestDetail).lastJournal)
        }

    @Test
    fun `given two notes, when the sheet opens, then the newest is shown`() =
        runTest {
            val older = entry(quest, "older", date = yesterday.minus(Duration.ofDays(3)))
            val newer = entry(quest, "newer")
            val sut = home(HomeStores(HomeStub.profile, events = listOf(newer, older)).overview())
            sut.selectCard("q1")
            assertEquals("newer", (sut.sheet?.card as QuestDetail).lastJournal?.note)
        }

    @Test
    fun `given a note at 23 30 UTC, when the phone is at plus 3, then the day is the next one`() =
        runTest {
            val late = Instant.parse("1970-01-10T23:30:00Z")
            val events = listOf(entry(quest, "late", date = late))
            val sut = home(HomeStores(HomeStub.profile, events = events).overview(), zone = ZoneOffset.ofHours(3))
            sut.selectCard("q1")
            val title = (sut.sheet?.card as QuestDetail).lastJournal?.title
            assertEquals(Strings.lastTimeYouWrote(LocalizedText.DayMonth(LocalDate.of(1970, 1, 11))), title)
        }

    @Test
    fun `given a boss beaten with a note, when its sheet opens, then it is recorded and shows the note`() =
        runTest {
            val events = listOf(entry(boss, "We made it", listOf("x")))
            val sut = home(HomeStores(HomeStub.profile, events = events).overview())
            sut.selectCard("b1")
            val card = sut.sheet?.card as BossDetail
            assertNotNull(card.recorded)
            assertEquals(
                LastJournal(Strings.lastTimeYouWrote(day(yesterday)), "We made it", listOf("x")),
                card.lastJournal,
            )
        }

    @Test
    fun `given the newest note undone, when the sheet is open, then it shows the one before`() =
        runTest {
            val stores = HomeStores(HomeStub.profile, events = listOf(entry(quest, "before")))
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            sut.selectCard("q1")
            sut.noteChanged("newest")
            sut.completeSelectedQuest()
            runCurrent()
            sut.selectCard("q1")
            assertEquals("newest", (sut.sheet?.card as QuestDetail).lastJournal?.note)
            sut.noteChanged("draft")

            sut.undoLastRecord()
            runCurrent()

            assertEquals("before", (sut.sheet?.card as QuestDetail).lastJournal?.note)
            assertEquals("draft", sut.sheet?.journal?.note, "The draft stays with the sheet")
        }
}

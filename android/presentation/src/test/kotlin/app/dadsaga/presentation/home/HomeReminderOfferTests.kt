package app.dadsaga.presentation.home

import app.dadsaga.application.NotificationAuthorization
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.onboarding.childScope
import app.dadsaga.presentation.reminder.FakeReminder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalTime

/** Home's cases of the Swift core's `WeeklyReminderPresentationTests`, and the dialog's flag (ADR-0111 §7, §8). */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeReminderOfferTests {
    private val stores = HomeStores(HomeStub.profile)
    private val recording = ControlledRecording(stores)
    private val overview = ControlledOverview(stores.overview())

    private val shown = MutableStateFlow(true)

    private fun TestScope.homeWith(fake: FakeReminder): HomeViewModel =
        home(overview, shown, recording = recording, reminder = fake.useCases(childScope()))

    /** The first quest brings the first title: its card shows first, and the dad closes it (ADR-0055 §6). */
    private fun TestScope.completeFirstQuest(sut: HomeViewModel) {
        record(sut)
        sut.closeTitleCard()
        runCurrent()
    }

    private fun TestScope.reload(sut: HomeViewModel) {
        sut.onForeground()
        runCurrent()
    }

    @Test
    fun `given no quest done yet, when home opens, then there is no offer, and after the first quest there is`() =
        runTest {
            val sut = homeWith(FakeReminder())
            assertNull(sut.loadedState.reminderOffer)

            record(sut)
            // The title card first: the reminder waits behind it.
            assertNotNull(sut.loadedState.titleCard)
            assertNull(sut.loadedState.reminderOffer)

            sut.closeTitleCard()
            runCurrent()

            val saturday = LocalizedText.WeekdayTime(DayOfWeek.SATURDAY, LocalTime.of(10, 0))
            assertEquals(ReminderOffer(Strings.reminderExplainer(saturday)), sut.loadedState.reminderOffer)
        }

    @Test
    fun `given the offer, when the dad says yes, then it is on, the dialog asked for once, and no offer comes back`() =
        runTest {
            val fake = FakeReminder()
            val sut = homeWith(fake)
            completeFirstQuest(sut)

            sut.answerReminderOffer(accept = true)
            assertNull(sut.loadedState.reminderOffer)
            runCurrent()
            assertTrue(sut.loadedState.asksForNotifications)
            sut.notificationsAsked()
            sut.permissionAnswered()
            runCurrent()
            reload(sut)

            assertNull(sut.loadedState.reminderOffer)
            assertFalse(sut.loadedState.asksForNotifications)
            assertEquals(listOf(true), fake.updates.map { it.isEnabled })
            assertEquals(1, fake.answers)
            assertEquals(NotificationAuthorization.ALLOWED, fake.authorization)
        }

    @Test
    fun `given the offer, when the dad says no, then nothing is turned on, no dialog, and no offer comes back`() =
        runTest {
            val fake = FakeReminder()
            val sut = homeWith(fake)
            completeFirstQuest(sut)

            sut.answerReminderOffer(accept = false)
            runCurrent()
            reload(sut)

            assertNull(sut.loadedState.reminderOffer)
            assertFalse(sut.loadedState.asksForNotifications)
            assertEquals(listOf(false), fake.updates.map { it.isEnabled })
            assertTrue(fake.reminder.wasOffered)
            assertEquals(NotificationAuthorization.NOT_DETERMINED, fake.authorization)
        }

    @Test
    fun `given the phone already answered, when the first quest is done, then there is no offer`() =
        runTest {
            val sut = homeWith(FakeReminder(NotificationAuthorization.DENIED))
            completeFirstQuest(sut)
            assertNull(sut.loadedState.reminderOffer)
        }

    @Test
    fun `given the answer still being saved, when home reads again, then the offer doesn't come back`() =
        runTest {
            val fake = FakeReminder()
            val sut = homeWith(fake)
            completeFirstQuest(sut)
            fake.holds = true

            sut.answerReminderOffer(accept = true)
            sut.answerReminderOffer(accept = false)
            reload(sut)
            assertNull(sut.loadedState.reminderOffer)

            fake.held.single().complete(Unit)
            runCurrent()
            assertEquals(listOf(true), fake.updates.map { it.isEnabled })
        }

    @Test
    fun `given yes, when the dad leaves Adventure before the dialog shows, then home doesn't ask on his return`() =
        runTest {
            val fake = FakeReminder()
            val sut = homeWith(fake)
            completeFirstQuest(sut)
            fake.holds = true

            sut.answerReminderOffer(accept = true)
            runCurrent()
            shown.value = false
            runCurrent()
            fake.held.single().complete(Unit)
            runCurrent()
            shown.value = true
            runCurrent()

            assertTrue(fake.reminder.isEnabled)
            assertFalse(sut.loadedState.asksForNotifications)
        }

    @Test
    fun `given the dialog asked for but not shown, when the dad leaves Adventure, then the flag goes`() =
        runTest {
            val sut = homeWith(FakeReminder())
            completeFirstQuest(sut)
            sut.answerReminderOffer(accept = true)
            runCurrent()
            assertTrue(sut.loadedState.asksForNotifications)

            shown.value = false
            runCurrent()

            assertFalse(sut.loadedState.asksForNotifications)
        }

    @Test
    fun `given a title card with the offer behind it, when the quest is undone, then no offer shows`() =
        runTest {
            val sut = homeWith(FakeReminder())
            record(sut)
            assertNotNull(sut.loadedState.titleCard)

            overview.holds = true
            sut.undoLastRecord()
            runCurrent()
            // The card is down and home still reads: the offer mustn't flash meanwhile.
            assertNull(sut.loadedState.titleCard)
            assertNull(sut.loadedState.reminderOffer)

            overview.release()
            runCurrent()
            assertNull(sut.loadedState.reminderOffer)
        }
}

package app.dadsaga.presentation.reminder

import app.dadsaga.application.NotificationAuthorization
import app.dadsaga.domain.UserCalendar
import app.dadsaga.domain.WeeklyReminder
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.home.HomeStub
import app.dadsaga.presentation.onboarding.childScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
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

/**
 * The settings cases of the Swift core's `WeeklyReminderPresentationTests`, the system's dialog in two steps
 * (ADR-0111 §4.1), and Android's own: the dialog asked for once, and a change that outlives the page.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ReminderSettingsViewModelTests {
    private fun TestScope.page(
        fake: FakeReminder,
        calendar: UserCalendar = mondayFirst,
        scope: CoroutineScope = childScope(),
    ): ReminderSettingsViewModel =
        ReminderSettingsViewModel(fake.useCases(childScope()), { calendar }, scope) { HomeStub.today }
            .also { runCurrent() }

    /** The screen's part: the dialog shown if the page asks, and closed. */
    private fun TestScope.answerDialog(sut: ReminderSettingsViewModel) {
        assertTrue(sut.state.value.asksForNotifications)
        sut.notificationsAsked()
        sut.permissionAnswered()
        runCurrent()
    }

    @Test
    fun `given the settings screen, when turning it on and changing day and time, then each change is saved`() =
        runTest {
            val fake = FakeReminder()
            val sut = page(fake)
            assertTrue(sut.state.value.isLoaded)
            assertFalse(sut.state.value.isEnabled)
            assertEquals(
                LocalizedText.WeekdayName(DayOfWeek.MONDAY),
                sut.state.value.weekdays
                    .first()
                    .title,
            )
            assertEquals(
                listOf("2", "3", "4", "5", "6", "7", "1"),
                sut.state.value.weekdays
                    .map { it.id },
            )

            sut.setEnabled(true)
            runCurrent()
            answerDialog(sut)
            sut.setWeekday(1)
            sut.setTime(hour = 18, minute = 30)
            runCurrent()

            assertTrue(sut.state.value.isEnabled)
            assertNull(sut.state.value.deniedMessage)
            assertEquals(3, fake.updates.size)
            assertEquals(
                WeeklyReminder.of(isEnabled = true, weekday = 1, hour = 18, minute = 30, wasOffered = true),
                fake.reminder,
            )
        }

    @Test
    fun `given a Sunday-first phone, when the settings open, then Sunday comes first`() =
        runTest {
            val sut = page(FakeReminder(), mondayFirst.copy(firstWeekday = DayOfWeek.SUNDAY))

            assertEquals(
                listOf("1", "2"),
                sut.state.value.weekdays
                    .map { it.id }
                    .take(2),
            )
        }

    @Test
    fun `given the dad refuses, when turning it on, then the page says notifications are off, until he turns it off`() =
        runTest {
            val sut = page(FakeReminder(allows = false))

            sut.setEnabled(true)
            runCurrent()
            answerDialog(sut)

            assertTrue(sut.state.value.isEnabled)
            assertEquals(Strings.notificationsOffInPhoneSettings, sut.state.value.deniedMessage)

            sut.setEnabled(false)
            runCurrent()
            assertNull(sut.state.value.deniedMessage)
        }

    @Test
    fun `given notifications off in the phone's settings, when allowed there, then the note is scheduled`() =
        runTest {
            val fake = FakeReminder(NotificationAuthorization.DENIED)
            val sut = page(fake)
            sut.setEnabled(true)
            runCurrent()
            assertNotNull(sut.state.value.deniedMessage)
            assertFalse(sut.state.value.asksForNotifications)

            fake.authorization = NotificationAuthorization.ALLOWED
            sut.appBecameActive()
            runCurrent()

            assertNull(sut.state.value.deniedMessage)
            assertTrue(sut.state.value.isEnabled)
            assertEquals(1, fake.schedule.runs)

            fake.authorization = NotificationAuthorization.DENIED
            sut.appBecameActive()
            runCurrent()

            assertNotNull(sut.state.value.deniedMessage)
            assertEquals(1, fake.schedule.runs)
        }

    @Test
    fun `given a change still being saved, when the app becomes active again, then the screen keeps the change`() =
        runTest {
            val fake = FakeReminder(NotificationAuthorization.ALLOWED).apply { holds = true }
            val sut = page(fake)

            sut.setEnabled(true)
            sut.appBecameActive()
            runCurrent()
            assertTrue(sut.state.value.isEnabled)

            fake.held.single().complete(Unit)
            runCurrent()
            assertTrue(sut.state.value.isEnabled)
        }

    @Test
    fun `given a slow first save, when a newer change finishes first, then the screen keeps the newer time`() =
        runTest {
            val fake = FakeReminder(NotificationAuthorization.ALLOWED).apply { holds = true }
            val sut = page(fake)

            sut.setTime(hour = 11, minute = 0)
            sut.setTime(hour = 11, minute = 30)
            runCurrent()
            fake.held[1].complete(Unit)
            runCurrent()
            fake.held[0].complete(Unit)
            runCurrent()

            assertEquals(11 to 30, sut.state.value.run { hour to minute })
        }

    @Test
    fun `given it was on and the dad never asked, when the page opens, then it asks once`() =
        runTest {
            val fake = FakeReminder().apply { reminder = WeeklyReminder.DEFAULT.changed(isEnabled = true) }
            val sut = page(fake)
            assertTrue(sut.state.value.asksForNotifications)

            sut.notificationsAsked()
            assertFalse(sut.state.value.asksForNotifications)
            // The dialog pauses and resumes the app, perhaps before its answer comes.
            sut.appBecameActive()
            runCurrent()

            assertFalse(sut.state.value.asksForNotifications)
        }

    @Test
    fun `given the store can't keep that he was asked, when the dialog closes, then the page doesn't ask again`() =
        runTest {
            val fake = FakeReminder().apply { forgetsAsking = true }
            val sut = page(fake)

            sut.setEnabled(true)
            runCurrent()
            answerDialog(sut)

            assertEquals(1, fake.answers)
            assertFalse(sut.state.value.asksForNotifications)
        }

    @Test
    fun `given it was turned on and off at once, when both are saved, then the dialog isn't asked for`() =
        runTest {
            val sut = page(FakeReminder())

            sut.setEnabled(true)
            sut.setEnabled(false)
            runCurrent()

            assertFalse(sut.state.value.isEnabled)
            assertFalse(sut.state.value.asksForNotifications)
        }

    @Test
    fun `given a change asked for, when the caller goes on, then the change is already in the queue`() =
        runTest {
            val fake = FakeReminder(NotificationAuthorization.ALLOWED).apply { holds = true }
            val useCases = fake.useCases(childScope())

            // As the main thread runs a tap: nothing else is dispatched before the next one.
            val tap = launch(start = CoroutineStart.UNDISPATCHED) { useCases.update(fake.reminder, HomeStub.today) }

            fake.held.single().complete(Unit)
            tap.join()
        }

    @Test
    fun `given a change still waiting, when Settings goes away, then the change is still saved`() =
        runTest {
            val fake = FakeReminder(NotificationAuthorization.ALLOWED).apply { holds = true }
            val settings = childScope()
            val sut = page(fake, scope = settings)

            sut.setWeekday(3)
            runCurrent()
            settings.cancel()
            fake.held.single().complete(Unit)
            runCurrent()

            assertEquals(3, fake.reminder.weekday)
        }
}

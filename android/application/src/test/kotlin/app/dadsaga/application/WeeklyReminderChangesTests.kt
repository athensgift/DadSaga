package app.dadsaga.application

import app.dadsaga.application.ReminderFixture.Companion.tenOClock
import app.dadsaga.application.WeeklyHighlightsUseCaseTests.Companion.date
import app.dadsaga.domain.ChildEdit
import app.dadsaga.domain.ChildField
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.domain.PlayerProfile
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID

/**
 * The Swift core's `WeeklyReminderChangesTests`, an extension of `WeeklyReminderUseCaseTests`: one note a week,
 * whatever the dad changes after this week's has arrived (ADR-0024 §1); and no note names a child who left the family.
 */
class WeeklyReminderChangesTests : ReminderFixture() {
    /** Saturday 21 November, an hour after the note arrived at 10:00. */
    private val saturdayAfterTheNote: Instant = date(2026, 11, 21, 11)

    /** The reminder was on since Wednesday, and this Saturday's note has arrived. */
    private suspend fun noteArrived(scheduler: FakeNotificationScheduler) {
        onboard(listOf(lena))
        enable()
        schedule(scheduler).execute(today)
        scheduler.deliverNext()
    }

    @Test
    fun `given this week's note arrived, when the dad moves it to later this week, then the next comes next week`() =
        runTest {
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)
            noteArrived(scheduler)
            val sunday = settings.fetch().changed(weekday = 1)

            update(scheduler).execute(sunday, saturdayAfterTheNote)

            assertEquals(tenOClock(2026, 11, 29), scheduler.pending.first().time)

            // Leaving the app afterwards reschedules again.
            schedule(scheduler).execute(saturdayAfterTheNote)
            assertEquals(tenOClock(2026, 11, 29), scheduler.pending.first().time)
        }

    @Test
    fun `given this week's note arrived, when turned off and on at a later hour, then none comes this week`() =
        runTest {
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)
            noteArrived(scheduler)

            update(scheduler).execute(settings.fetch().changed(isEnabled = false), saturdayAfterTheNote)
            assertTrue(scheduler.pending.isEmpty())
            val evening = settings.fetch().changed(isEnabled = true, hour = 20)
            update(scheduler).execute(evening, saturdayAfterTheNote)

            assertEquals(LocalDateTime.of(2026, 11, 28, 20, 0), scheduler.pending.first().time)
        }

    @Test
    fun `given last week's note arrived, when rescheduling this week, then this week's note is waiting`() =
        runTest {
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)
            noteArrived(scheduler)

            schedule(scheduler).execute(date(2026, 11, 25))

            assertEquals(tenOClock(2026, 11, 28), scheduler.pending.first().time)
            assertEquals(tenOClock(2026, 11, 28), settings.noteTimes().first())
        }

    @Test
    fun `given this week's note hasn't arrived, when the dad moves it, then it still comes this week, once`() =
        runTest {
            onboard(listOf(lena))
            enable()
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)
            schedule(scheduler).execute(today)
            val sunday = settings.fetch().changed(weekday = 1)

            update(scheduler).execute(sunday, today)

            assertEquals(
                listOf(
                    tenOClock(2026, 11, 22),
                    tenOClock(2026, 11, 29),
                    tenOClock(2026, 12, 6),
                    tenOClock(2026, 12, 13),
                ),
                scheduler.pending.map { it.time },
            )
        }

    @Test
    fun `given the entries cannot be read, when rescheduling, then the notes already waiting stay as they were`() =
        runTest {
            onboard(listOf(lena))
            enable()
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)
            schedule(scheduler).execute(today)
            val waiting = scheduler.pending

            schedule(scheduler, highlights = UnreadableHighlights()).execute(today)

            assertNotEquals(emptyList<PendingReminder>(), waiting)
            assertEquals(waiting, scheduler.pending)
        }

    private fun renew(
        scheduler: FakeNotificationScheduler,
        schedule: ScheduleWeeklyRemindersUseCase = schedule(scheduler),
    ) = DefaultRenewWeeklyRemindersUseCase(schedule, scheduler)

    @Test
    fun `given waiting notes and one shown, when a child is removed, then no note names them`() =
        runTest {
            onboard(listOf(lena, nikos))
            enable()
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)
            val schedule = schedule(scheduler)
            schedule.execute(today)
            scheduler.deliverNext()
            val family = DefaultUpdateFamilyUseCase(profiles, renew(scheduler, schedule)) { ZoneOffset.UTC }

            family.execute(FamilyEdit(removedIDs = setOf(nikos.id)), today)

            assertEquals(emptyList<PendingReminder>(), scheduler.delivered)
            val pending = scheduler.pending
            assertTrue(pending.isNotEmpty())
            assertTrue(pending.all { it.link.childID == lena.id && !it.body.contains(nikos.name) })
        }

    @Test
    fun `given a shown note, when the dad renames a child, then the note stays`() =
        runTest {
            onboard(listOf(lena))
            enable()
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)
            val schedule = schedule(scheduler)
            schedule.execute(today)
            scheduler.deliverNext()
            val renamed = lena.copy(name = "Eleni")
            val family = DefaultUpdateFamilyUseCase(profiles, renew(scheduler, schedule)) { ZoneOffset.UTC }

            family.execute(FamilyEdit(changed = listOf(ChildEdit(renamed, setOf(ChildField.NAME)))), today)

            assertEquals(1, scheduler.delivered.size)
        }

    @Test
    fun `given notes of the family, when a removed child is deleted for good, then the notes are renewed`() =
        runTest {
            profiles.seed(PlayerProfile(testDad, listOf(lena), "chef", removedChildren = listOf(nikos)))
            enable()
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)
            scheduler.deliver(
                PendingReminder(
                    time = tenOClock(2026, 11, 14),
                    due = date(2026, 11, 14, 10),
                    title = "",
                    body = nikos.name,
                    link = AppLink.Quest("q1", nikos.id),
                ),
            )
            val sut =
                DefaultDeleteChildForGoodUseCase(
                    StubContentRepository(catalog),
                    profiles,
                    progress,
                    InMemoryStanding(),
                    FakeSagaOffers(),
                    SpyPhotoStore(),
                    renew(scheduler),
                )

            sut.execute(nikos.id, today)

            assertEquals(emptyList<PendingReminder>(), scheduler.delivered)
            assertEquals(4, scheduler.pending.size)
        }

    /** A saga whose entries cannot be read. */
    private class UnreadableHighlights : GetWeeklyHighlightsUseCase {
        override suspend fun execute(
            childID: UUID?,
            date: Instant,
            photoMaxPixelSize: Int?,
        ): WeeklyHighlights = throw StubError()
    }
}

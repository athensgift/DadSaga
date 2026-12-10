package app.dadsaga.application

import app.dadsaga.application.ReminderFixture.Companion.tenOClock
import app.dadsaga.application.WeeklyHighlightsUseCaseTests.Companion.calendar
import app.dadsaga.application.WeeklyHighlightsUseCaseTests.Companion.date
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.SagaCopy
import app.dadsaga.domain.StoredSaga
import app.dadsaga.domain.UserCalendar
import app.dadsaga.domain.WallClock
import app.dadsaga.domain.WeeklyReminder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

/**
 * The Swift core's `WeeklyReminderUseCaseTests` ("Weekly reminder use cases"). The cases about the system's prompt are
 * the two-step flow of ADR-0111 §4.1: the change saved, then the dialog the screen shows, then its answer. Start over
 * runs against the real reminder (Swift's `SettingsUseCaseTests` extension).
 */
class WeeklyReminderUseCaseTests : ReminderFixture() {
    private val on = WeeklyReminder.DEFAULT.changed(isEnabled = true)

    @Test
    fun `given the reminder on and allowed, when scheduling, then the next four Saturdays carry their week's quest`() =
        runTest {
            onboard(listOf(lena))
            enable()
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)

            schedule(scheduler).execute(today)

            val pending = scheduler.pending
            val saturdays =
                listOf(date(2026, 11, 21, 10), date(2026, 11, 28, 10), date(2026, 12, 5, 10), date(2026, 12, 12, 10))
            assertEquals(saturdays.map { WallClock.time(it, calendar) }, pending.map { it.time })
            assertEquals(saturdays, pending.map { it.due })
            assertEquals(saturdays.map { AppLink.Quest(weeklyQuest(lena, it) ?: "", lena.id) }, pending.map { it.link })
            assertEquals("This week's quest", pending.first().title)
            assertEquals(weeklyQuest(lena, saturdays[0]), pending.first().body)
        }

    @Test
    fun `given this week's quest is done, when scheduling, then this Saturday is skipped and the next three stay`() =
        runTest {
            onboard(listOf(lena))
            enable()
            val questID = checkNotNull(weeklyQuest(lena, today))
            progress.add(event(ProgressEvent.Kind.Quest(questID), lena.id, today))
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)

            schedule(scheduler).execute(today)

            assertEquals(
                listOf(tenOClock(2026, 11, 28), tenOClock(2026, 12, 5), tenOClock(2026, 12, 12)),
                scheduler.pending.map { it.time },
            )
        }

    @Test
    fun `given the reminder is off, or the system does not allow it, when scheduling, then nothing is waiting`() =
        runTest {
            onboard(listOf(lena))
            val off = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)
            schedule(off).execute(today)
            assertTrue(off.pending.isEmpty())

            enable()
            val denied = FakeNotificationScheduler(NotificationAuthorization.DENIED)
            schedule(denied).execute(today)
            assertTrue(denied.pending.isEmpty())
        }

    @Test
    fun `given no family yet, when scheduling, then nothing is waiting`() =
        runTest {
            enable()
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)
            schedule(scheduler).execute(today)
            assertTrue(scheduler.pending.isEmpty())
        }

    @Test
    fun `given two children, when scheduling, then the weeks take turns and the body names the child`() =
        runTest {
            onboard(listOf(lena, nikos))
            enable()
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)

            schedule(scheduler).execute(today)

            val pending = scheduler.pending
            assertEquals(4, pending.size)
            val children = pending.map { it.link.childID }
            assertEquals(setOf(lena.id, nikos.id), children.toSet())
            assertTrue(children.zipWithNext().all { (one, next) -> one != next })
            for (reminder in pending) {
                val child = if (reminder.link.childID == lena.id) lena else nikos
                assertEquals(reminder.due, WallClock.instant(reminder.time, calendar))
                assertEquals("${child.name} · ${weeklyQuest(child, reminder.due) ?: ""}", reminder.body)
            }
        }

    @Test
    fun `given one child past every world, when scheduling, then every week goes to the child who has quests`() =
        runTest {
            onboard(listOf(older, lena))
            enable()
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)

            schedule(scheduler).execute(today)

            assertEquals(List(4) { lena.id }, scheduler.pending.map { it.link.childID })
        }

    @Test
    fun `given the system never asked, when the dad turns it on, then it asks once and the notes are scheduled`() =
        runTest {
            onboard(listOf(lena))
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.NOT_DETERMINED)
            val sut = update(scheduler)

            val saved = sut.execute(on, today)
            assertTrue(saved.needsPermission)
            assertTrue(scheduler.pending.isEmpty())
            scheduler.showDialog()
            val status = sut.permissionAnswered(today)
            val again = turnOn(scheduler, on)

            assertEquals(1, scheduler.promptCount)
            assertFalse(status.canOffer)
            assertFalse(again.needsPermission)
            assertEquals(4, scheduler.pending.size)
        }

    @Test
    fun `given the dad says no to the offer, when saving, then the system isn't asked and the offer never returns`() =
        runTest {
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.NOT_DETERMINED)

            val status = turnOn(scheduler, WeeklyReminder.DEFAULT)

            assertEquals(0, scheduler.promptCount)
            assertFalse(status.needsPermission)
            assertFalse(status.canOffer)
            assertFalse(DefaultGetWeeklyReminderUseCase(settings, scheduler).execute().canOffer)
        }

    @Test
    fun `given the system refuses, when the dad turns it on, then it is saved on and nothing waits`() =
        runTest {
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.NOT_DETERMINED, allowsWhenAsked = false)

            val status = turnOn(scheduler, on)

            assertEquals(NotificationAuthorization.DENIED, status.authorization)
            assertTrue(status.reminder.isEnabled)
            assertFalse(status.needsPermission)
            assertTrue(scheduler.pending.isEmpty())
        }

    @Test
    fun `given Saturday after 10_00, when scheduling, then the first note is next Saturday with next week's quest`() =
        runTest {
            onboard(listOf(lena))
            enable()
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)

            schedule(scheduler).execute(date(2026, 11, 21, 11))

            val first = scheduler.pending.first()
            assertEquals(tenOClock(2026, 11, 28), first.time)
            assertEquals(AppLink.Quest(weeklyQuest(lena, date(2026, 11, 28)) ?: "", lena.id), first.link)
        }

    @Test
    fun `given a dad in Athens, when scheduling, then each note is due at 10_00 on the clock, in no fixed zone`() =
        runTest {
            onboard(listOf(lena))
            enable()
            val athens = UserCalendar(ZoneId.of("Europe/Athens"), DayOfWeek.MONDAY)
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)
            schedule(scheduler, athens).execute(today)

            val first = scheduler.pending.first()
            assertEquals(tenOClock(2026, 11, 21), first.time)
            assertEquals(Instant.parse("2026-11-21T08:00:00Z"), first.due)
        }

    @Test
    fun `given three children and the middle one past every world, when scheduling, then only the other two come up`() =
        runTest {
            onboard(listOf(lena, older, nikos))
            enable()
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)

            schedule(scheduler).execute(today)

            assertEquals(4, scheduler.pending.size)
            assertTrue(setOf(lena.id, nikos.id).containsAll(scheduler.pending.map { it.link.childID }))
        }

    @Test
    fun `given a slow run that started first, when a newer run turns it off, then nothing is left pending`() =
        runTest {
            onboard(listOf(lena))
            enable()
            val scheduler = SlowFirstScheduler()
            val slow = schedule(scheduler)

            val first = launch { slow.execute(today) }
            runCurrent()
            assertEquals(1, scheduler.calls)
            settings.save(WeeklyReminder.DEFAULT)
            slow.execute(today)
            first.join()

            assertTrue(scheduler.pending.isEmpty())
        }

    /**
     * Kotlin only: a reschedule that has taken its turn finishes (ADR-0087 §4). A run cancelled while the system sets
     * its notes must still save their times, or the next run would not know this week has had its note.
     */
    @Test
    fun `given a run cancelled while its notes are set, when it finishes, then the notes and their times stay`() =
        runTest {
            onboard(listOf(lena))
            enable()
            val scheduler = SlowFirstScheduler()

            val job = launch { schedule(scheduler).execute(today) }
            runCurrent()
            assertEquals(1, scheduler.calls)
            job.cancel()
            job.join()

            assertEquals(4, scheduler.pending.size)
            assertEquals(scheduler.pending.map { it.time }, settings.noteTimes())
        }

    @Test
    fun `given the family cannot be read, when rescheduling, then the notes already waiting stay as they were`() =
        runTest {
            onboard(listOf(lena))
            enable()
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)
            schedule(scheduler).execute(today)
            val waiting = scheduler.pending

            schedule(scheduler, profileRepository = UnreadableProfiles()).execute(today)

            assertNotEquals(emptyList<PendingReminder>(), waiting)
            assertEquals(waiting, scheduler.pending)
        }

    @Test
    fun `given a slow first change, when the dad changes the time again meanwhile, then the newer time is saved`() =
        runTest {
            onboard(listOf(lena))
            val slowSettings = SlowFirstSettings()
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)
            val sut = update(scheduler, slowSettings)
            val eleven = on.changed(hour = 11)
            val halfPast = eleven.changed(minute = 30)

            val first = launch { sut.execute(eleven, today) }
            runCurrent()
            assertEquals(1, slowSettings.calls)
            sut.execute(halfPast, today)
            first.join()

            assertEquals(30, slowSettings.fetch().minute)
        }

    private val copies = SpyCopyFiles()
    private val offers = FakeSagaOffers()

    /** Start over against the real weekly reminder, so its notes go through the one reschedule queue. */
    private fun startOver(
        wholeSaga: WholeSagaRepository,
        photos: PhotoStore,
        schedule: ScheduleWeeklyRemindersUseCase,
        scheduler: NotificationScheduler,
    ) = DefaultStartOverUseCase(
        wholeSaga,
        photos,
        settings,
        offers,
        DefaultRenewWeeklyRemindersUseCase(schedule, scheduler),
        copies,
    )

    private fun startOver(
        wholeSaga: WholeSagaRepository,
        photos: PhotoStore,
    ): DefaultStartOverUseCase {
        val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)
        return startOver(wholeSaga, photos, schedule(scheduler), scheduler)
    }

    @Test
    fun `given photos, a reminder, waiting notes and one already shown, when starting over, then all of it is gone`() =
        runTest {
            onboard(listOf(lena))
            enable()
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)
            val schedule = schedule(scheduler)
            schedule.execute(today)
            scheduler.deliverNext()
            val photos = SpyPhotoStore()
            photos.save(bytes(1))
            val wholeSaga = SpyWholeSaga()

            startOver(wholeSaga, photos, schedule, scheduler).execute(today)

            assertEquals(1, wholeSaga.callCount)
            assertEquals(emptyMap<String, List<Byte>>(), photos.stored)
            assertEquals(WeeklyReminder.DEFAULT, settings.fetch())
            assertTrue(scheduler.pending.isEmpty())
            assertTrue(scheduler.delivered.isEmpty())
            assertEquals(1, copies.discards)
        }

    @Test
    fun `given the store cannot be erased, when starting over, then it throws and photos, reminder and notes stay`() =
        runTest {
            onboard(listOf(lena))
            enable()
            val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)
            val schedule = schedule(scheduler)
            schedule.execute(today)
            val photos = SpyPhotoStore()
            photos.save(bytes(1))
            val reminder = settings.fetch()

            assertThrows<SpyWholeSaga.Failure> {
                startOver(SpyWholeSaga(fails = true), photos, schedule, scheduler).execute(today)
            }

            assertEquals(1, photos.stored.size)
            assertEquals(reminder, settings.fetch())
            assertEquals(4, scheduler.pending.size)
            assertEquals(0, copies.discards)
        }

    @Test
    fun `given film offers the dad answered, when starting over, then none is remembered`() =
        runTest {
            onboard(listOf(lena))
            val answer = DefaultAnswerSagaOfferUseCase(offers)
            answer.execute("lena/birthday/1")
            answer.execute("lena/world/w1")

            startOver(SpyWholeSaga(), SpyPhotoStore()).execute(today)

            assertEquals(emptySet<String>(), offers.answered)
        }

    @Test
    fun `given the store cannot be erased, when starting over, then the answered film offers stay answered`() =
        runTest {
            onboard(listOf(lena))
            DefaultAnswerSagaOfferUseCase(offers).execute("lena/birthday/1")

            assertThrows<SpyWholeSaga.Failure> {
                startOver(SpyWholeSaga(fails = true), SpyPhotoStore()).execute(today)
            }

            assertEquals(setOf("lena/birthday/1"), offers.answered)
        }

    @Test
    fun `given a slow reschedule already under way, when starting over, then nothing is left waiting once both end`() =
        runTest {
            onboard(listOf(lena))
            enable()
            val scheduler = SlowFirstScheduler()
            val schedule = schedule(scheduler)

            val leaving = launch { schedule.execute(today) }
            runCurrent()
            assertEquals(1, scheduler.calls)
            startOver(SpyWholeSaga(), SpyPhotoStore(), schedule, scheduler).execute(today)
            leaving.join()

            assertTrue(scheduler.pending.isEmpty())
        }

    /**
     * Kotlin only: a start over that has started finishes (ADR-0087 §4). A store that erased the saga and is
     * cancelled on its way back must still see the film answers and the photos go. The photo store yields before it
     * deletes, as a real one suspends, so a deletion outside the block would see the cancel.
     */
    @Test
    fun `given start over cancelled while the store is erased, when the store finishes, then the rest goes too`() =
        runTest {
            offers.markAnswered("lena/birthday/1")
            val photos = SpyPhotoStore()
            photos.save(bytes(1))
            val wholeSaga = SpyWholeSaga()
            val gate = CompletableDeferred<Unit>()

            val job = launch { startOver(ErasesThenWaits(wholeSaga, gate), YieldingPhotos(photos)).execute(today) }
            runCurrent()
            job.cancel()
            gate.complete(Unit)
            job.join()

            assertEquals(1, wholeSaga.callCount)
            assertEquals(emptySet<String>(), offers.answered)
            assertEquals(emptyMap<String, List<Byte>>(), photos.stored)
            assertEquals(1, copies.discards)
        }

    /** Erases through [base], then waits at [gate]: a store that has committed and is on its way back. */
    private class ErasesThenWaits(
        private val base: SpyWholeSaga,
        private val gate: CompletableDeferred<Unit>,
    ) : WholeSagaRepository {
        override suspend fun readAll(): StoredSaga? = base.readAll()

        override suspend fun eraseAll() {
            base.eraseAll()
            gate.await()
        }

        override suspend fun replaceAll(saga: StoredSaga): Unit = error("Not expected")
    }

    /** The copy files, counting the deletions of the copy made in the cache (ADR-0109 §7); nothing else is called. */
    private class SpyCopyFiles : SagaCopyFiles {
        var discards = 0

        override suspend fun write(
            copy: SagaCopy,
            photo: suspend (id: String) -> ByteArray,
            progress: (Double) -> Unit,
        ): MadeSagaCopy = error("not called")

        override suspend fun read(
            file: PickedFile,
            adopt: suspend (photo: ByteArray) -> String,
            progress: (Double) -> Unit,
        ): SagaCopy = error("not called")

        override suspend fun save(
            made: MadeSagaCopy,
            to: PickedFile,
            progress: (Double) -> Unit,
        ) = error("not called")

        override suspend fun discardTemporaryFiles() {
            discards += 1
        }
    }
}

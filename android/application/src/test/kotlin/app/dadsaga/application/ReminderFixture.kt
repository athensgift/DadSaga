package app.dadsaga.application

import app.dadsaga.application.WeeklyHighlightsUseCaseTests.Companion.date
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.FamilyFacts
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.Quest
import app.dadsaga.domain.Skill
import app.dadsaga.domain.UserCalendar
import app.dadsaga.domain.WeeklyQuest
import app.dadsaga.domain.WeeklyReminder
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset

/**
 * What the Swift core's `WeeklyReminderUseCaseTests` and its extension `WeeklyReminderChangesTests` share: one family,
 * the settings and the use cases over them. Both Kotlin suites extend it, where Swift extends one suite.
 */
abstract class ReminderFixture {
    companion object {
        private fun text(value: String) = LocalizedText(el = value, en = value)

        /** One world, three quests, so the weeks show different quests. */
        val catalog =
            ContentCatalog(
                worlds = listOf(World("w1", 1, text("w"), text("w"), WorldSpan.Months(min = 0, max = 24))),
                quests =
                    listOf("q1", "q2", "q3").map {
                        Quest(it, "w1", text(it), text(it), Skill.CARE, xp = 15, minAgeMonths = 0)
                    },
                bosses = emptyList(),
                firsts = emptyList(),
            )

        /** The wall-clock time a note is due: that day at 10:00, with no time zone. */
        fun tenOClock(
            year: Int,
            month: Int,
            day: Int,
        ): LocalDateTime = LocalDateTime.of(year, month, day, 10, 0)
    }

    /** Wednesday 18 November 2026, noon UTC. */
    val today: Instant = date(2026, 11, 18)
    val lena = Child(name = "Lena", birthDay = CalendarDay.of(date(2026, 1, 1), ZoneOffset.UTC))
    val nikos = Child(name = "Nikos", birthDay = CalendarDay.of(date(2025, 6, 1), ZoneOffset.UTC))
    val older = Child(name = "Eleni", birthDay = CalendarDay.of(date(2018, 1, 1), ZoneOffset.UTC))
    val profiles = SpyProfileRepository()
    val progress = SpyProgressRepository()
    val settings = FakeReminderSettings()

    fun highlights(calendar: UserCalendar = WeeklyHighlightsUseCaseTests.calendar) =
        DefaultGetWeeklyHighlightsUseCase(StubContentRepository(catalog), profiles, progress, SpyPhotoStore()) {
            calendar
        }

    fun schedule(
        scheduler: NotificationScheduler,
        calendar: UserCalendar = WeeklyHighlightsUseCaseTests.calendar,
        profileRepository: ProfileRepository = profiles,
        highlights: GetWeeklyHighlightsUseCase = highlights(calendar),
    ) = DefaultScheduleWeeklyRemindersUseCase(
        settings,
        scheduler,
        profileRepository,
        highlights,
        EnglishReminderText(),
    ) {
        calendar
    }

    fun update(
        scheduler: NotificationScheduler,
        settings: ReminderSettingsRepository = this.settings,
    ) = DefaultUpdateWeeklyReminderUseCase(settings, scheduler, schedule(scheduler))

    fun onboard(children: List<Child>) = profiles.seed(profile(children))

    suspend fun enable() {
        settings.save(WeeklyReminder.DEFAULT.changed(isEnabled = true))
    }

    /**
     * The dad turns the reminder on as the screen does it: the change saved, then, if the system never asked, its
     * dialog shown and answered (ADR-0111 §4.1).
     */
    suspend fun turnOn(
        scheduler: FakeNotificationScheduler,
        reminder: WeeklyReminder,
        date: Instant = today,
    ): WeeklyReminderStatus {
        val sut = update(scheduler)
        val status = sut.execute(reminder, date)
        if (!status.needsPermission) return status
        scheduler.showDialog()
        return sut.permissionAnswered(date)
    }

    /** The quest the widget shows for this child in the week of [date]. */
    fun weeklyQuest(
        child: Child,
        date: Instant,
    ): String? {
        val calendar = WeeklyHighlightsUseCaseTests.calendar
        val everyone = FamilyFacts(hasPartner = true, hasOlderSibling = true, hasYoungerSibling = true)
        return WeeklyQuest.pick(child, everyone, catalog, WeeklyQuest.week(date, calendar), calendar)?.id
    }
}

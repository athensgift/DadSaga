package app.dadsaga.data

import app.dadsaga.application.DefaultGetWeeklyHighlightsUseCase
import app.dadsaga.application.DefaultScheduleWeeklyRemindersUseCase
import app.dadsaga.application.EnglishReminderText
import app.dadsaga.application.FakeNotificationScheduler
import app.dadsaga.application.FakeReminderSettings
import app.dadsaga.application.NotificationAuthorization
import app.dadsaga.application.PendingReminder
import app.dadsaga.application.SpyPhotoStore
import app.dadsaga.application.SpyProfileRepository
import app.dadsaga.application.SpyProgressRepository
import app.dadsaga.application.StubContentRepository
import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.bool
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.firstDifference
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.requireInt
import app.dadsaga.contractreplay.requireString
import app.dadsaga.data.ContractValues.child
import app.dadsaga.data.ContractValues.events
import app.dadsaga.data.ContractValues.instant
import app.dadsaga.data.ContractValues.uuid
import app.dadsaga.data.ContractValues.zone
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.UserCalendar
import app.dadsaga.domain.Weekday
import app.dadsaga.domain.WeeklyReminder
import app.dadsaga.domain.uuidString
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * `contract/rules/weekly-reminder-schedule.json`, recorded by the Swift suite of the same name through
 * `DefaultScheduleWeeklyRemindersUseCase` on the fixture catalog (ADR-0111 §12). Each scenario seeds `:application`'s
 * test fixtures with its family, settings and note times and runs the Kotlin use case of the same name, so a Swift
 * change to what is scheduled, or when, fails here. The body is the quest's English title, after the child's name with
 * siblings, as both sides' `EnglishReminderText` writes it.
 */
class ContractWeeklyReminderScheduleTests {
    private val recorded = Contract.json("rules/weekly-reminder-schedule.json")

    /** The wall clock with no zone, as the golden writes it. */
    private val wallClock = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm")

    @Test
    fun `given the fixture catalog, when scheduling the weekly notes, then they are what the recorded file holds`() {
        ContractReplay.check(ContractReplay.WEEKLY_REMINDER_SCHEDULE) {
            runTest {
                val catalog = ContractCatalog.load()
                val replayed =
                    JsonObject(
                        mapOf("scenarios" to JsonArray(recorded.cases("scenarios").map { answer(it, catalog) })),
                    )
                assertNull(firstDifference(recorded, replayed))
            }
        }
    }

    @Test
    fun `given the recorded file, when reading its scenarios, then some have notes waiting and some leave weeks out`() {
        val scenarios = recorded.cases("scenarios")
        assertTrue(scenarios.any { it.cases("pending").size == DefaultScheduleWeeklyRemindersUseCase.WEEKS_AHEAD })
        assertTrue(scenarios.any { it.cases("pending").size < DefaultScheduleWeeklyRemindersUseCase.WEEKS_AHEAD })
        assertTrue(scenarios.any { it.getValue("noteTimes").jsonArray.isNotEmpty() })
    }

    private suspend fun answer(
        case: JsonObject,
        catalog: ContentCatalog,
    ): JsonObject {
        val profiles = SpyProfileRepository()
        profiles.seed(
            PlayerProfile(
                id = uuid(case.requireString("playerID")),
                children = case.cases("children").map(::child),
                heroClassID = "h",
            ),
        )
        val progress = SpyProgressRepository()
        events(case).forEach { progress.add(it) }
        val settings = FakeReminderSettings()
        settings.save(reminder(case.getValue("reminder").jsonObject))
        settings.saveNoteTimes(case.getValue("noteTimes").jsonArray.map { time(it.jsonPrimitive.content) })
        val scheduler = FakeNotificationScheduler(NotificationAuthorization.ALLOWED)
        val calendar =
            UserCalendar(zone(case.requireString("zone")), Weekday.dayOfWeek(case.requireInt("firstWeekday")))
        val highlights =
            DefaultGetWeeklyHighlightsUseCase(StubContentRepository(catalog), profiles, progress, SpyPhotoStore()) {
                calendar
            }

        DefaultScheduleWeeklyRemindersUseCase(
            settings,
            scheduler,
            profiles,
            highlights,
            EnglishReminderText(),
        ) { calendar }
            .execute(instant(case.requireString("now")))

        return case.answered(
            listOf("name", "playerID", "children", "events", "reminder", "noteTimes", "zone", "firstWeekday", "now"),
            "pending" to JsonArray(scheduler.pending.map(::json)),
            "savedNoteTimes" to json(settings.noteTimes().map(wallClock::format)),
        )
    }

    private fun json(note: PendingReminder): JsonObject =
        JsonObject(
            mapOf(
                "time" to JsonPrimitive(wallClock.format(note.time)),
                "questID" to JsonPrimitive(note.link.id),
                "childID" to JsonPrimitive(note.link.childID.uuidString),
                "body" to JsonPrimitive(note.body),
            ),
        )

    private fun time(text: String): LocalDateTime = LocalDateTime.parse(text, wallClock)

    private fun reminder(json: JsonObject): WeeklyReminder =
        WeeklyReminder.of(
            isEnabled = json.bool("isEnabled"),
            weekday = json.requireInt("weekday"),
            hour = json.requireInt("hour"),
            minute = json.requireInt("minute"),
            wasOffered = json.bool("wasOffered"),
        )
}

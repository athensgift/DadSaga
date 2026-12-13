package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.bool
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.firstDifference
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.replayed
import app.dadsaga.contractreplay.requireInt
import app.dadsaga.contractreplay.requireString
import app.dadsaga.data.ContractValues.instant
import app.dadsaga.data.ContractValues.text
import app.dadsaga.data.ContractValues.zone
import app.dadsaga.domain.UserCalendar
import app.dadsaga.domain.Weekday
import app.dadsaga.domain.WeeklyReminder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/rules/weekly-reminder.json`, recorded by the Swift suite of the same name: the reminder's clamping and the
 * dates of the one weekly note (ADR-0024), the weekday numbered from Sunday (ADR-0084 §7), each date at its
 * wall-clock time across clock changes. The Swift core answers `calendars` under other calendar systems too; Android
 * has only the Gregorian one, and it must give the same dates.
 */
class ContractWeeklyReminderTests {
    private val recorded = Contract.json("rules/weekly-reminder.json")

    @Test
    fun `given the reminder cases, when clamping and finding dates, then it is what the recorded file holds`() {
        ContractReplay.check(ContractReplay.WEEKLY_REMINDER) {
            assertNull(firstDifference(recorded, replayed(recorded, ::answer)))
        }
    }

    @Test
    fun `given the recorded file, when reading its sections, then each has cases`() {
        assertTrue(recorded.isNotEmpty())
        recorded.keys.forEach { assertTrue(recorded.cases(it).isNotEmpty(), it) }
    }

    private fun answer(
        section: String,
        case: JsonObject,
    ): JsonObject =
        when (section) {
            "default" -> {
                json(WeeklyReminder.DEFAULT)
            }

            "reminders" -> {
                val input = case.getValue("input").jsonObject
                val set =
                    WeeklyReminder.DEFAULT
                        .changed(weekday = input.requireInt("weekday"))
                        .changed(hour = input.requireInt("hour"))
                        .changed(minute = input.requireInt("minute"))
                case.answered(listOf("input"), "made" to json(reminder(input)), "set" to json(set))
            }

            "dates", "calendars" -> {
                case.answered(listOf("calendar", "run"), "dates" to dates(case.getValue("run").jsonObject))
            }

            else -> {
                error("No replay for the section $section")
            }
        }

    private fun dates(run: JsonObject): JsonArray {
        val calendar =
            UserCalendar(zone(run.requireString("zone")), Weekday.dayOfWeek(run.requireInt("firstWeekday")))
        val dates =
            reminder(run.getValue("reminder").jsonObject)
                .nextDates(instant(run.requireString("after")), run.requireInt("count"), calendar)
        return JsonArray(dates.map { JsonPrimitive(text(it)) })
    }

    private fun reminder(json: JsonObject): WeeklyReminder =
        WeeklyReminder.of(
            isEnabled = json.bool("isEnabled"),
            weekday = json.requireInt("weekday"),
            hour = json.requireInt("hour"),
            minute = json.requireInt("minute"),
            wasOffered = json.bool("wasOffered"),
        )

    private fun json(reminder: WeeklyReminder): JsonObject =
        JsonObject(
            mapOf(
                "isEnabled" to json(reminder.isEnabled),
                "weekday" to JsonPrimitive(reminder.weekday),
                "hour" to JsonPrimitive(reminder.hour),
                "minute" to JsonPrimitive(reminder.minute),
                "wasOffered" to json(reminder.wasOffered),
            ),
        )
}

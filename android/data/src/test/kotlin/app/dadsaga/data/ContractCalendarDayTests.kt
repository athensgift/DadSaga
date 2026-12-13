package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.firstDifference
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.replayed
import app.dadsaga.contractreplay.requireInt
import app.dadsaga.contractreplay.requireString
import app.dadsaga.data.ContractValues.day
import app.dadsaga.data.ContractValues.instant
import app.dadsaga.data.ContractValues.text
import app.dadsaga.data.ContractValues.zone
import app.dadsaga.domain.CalendarDay
import kotlinx.serialization.json.JsonObject
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/rules/calendar-day.json`, recorded by the Swift suite of the same name: `CalendarDay` on the days that
 * trap a port. Each case's inputs are answered through `:domain`, and the whole file is compared.
 */
class ContractCalendarDayTests {
    private val recorded = Contract.json("rules/calendar-day.json")

    @Test
    fun `given the calendar day cases, when answering them, then it is what the recorded file holds`() {
        ContractReplay.check(ContractReplay.CALENDAR_DAY) {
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
            "validity" -> {
                val valid =
                    CalendarDay.of(case.requireInt("year"), case.requireInt("month"), case.requireInt("day")) != null
                case.answered(listOf("year", "month", "day"), "isValid" to json(valid))
            }

            "instants" -> {
                val day = CalendarDay.of(instant(case.requireString("date")), zone(case.requireString("zone")))
                case.answered(listOf("date", "zone"), "day" to json(text(day)))
            }

            "starts" -> {
                val zone = zone(case.requireString("zone"))
                val start = day(case.requireString("day")).start(zone)
                case.answered(
                    listOf("day", "zone"),
                    "start" to json(text(start)),
                    "dayOfStart" to json(text(CalendarDay.of(start, zone))),
                    "dayBefore" to json(text(CalendarDay.of(start.minusSeconds(1), zone))),
                )
            }

            "addingDays" -> {
                val result = day(case.requireString("day")).addingDays(case.requireInt("days"))
                case.answered(listOf("day", "days"), "result" to json(text(result)))
            }

            "daysUntil" -> {
                val days = day(case.requireString("day")).daysUntil(day(case.requireString("later")))
                case.answered(listOf("day", "later"), "days" to json(days))
            }

            "addingMonths" -> {
                val result = day(case.requireString("day")).addingMonths(case.requireInt("months"))
                case.answered(listOf("day", "months"), "result" to json(text(result)))
            }

            "monthsUntil" -> {
                val months = day(case.requireString("day")).monthsUntil(day(case.requireString("later")))
                case.answered(listOf("day", "later"), "months" to json(months))
            }

            else -> {
                error("No replay for the section $section")
            }
        }
}

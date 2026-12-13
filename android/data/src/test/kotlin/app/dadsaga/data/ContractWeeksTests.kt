package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.firstDifference
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.replayed
import app.dadsaga.contractreplay.requireString
import app.dadsaga.data.ContractValues.calendar
import app.dadsaga.data.ContractValues.instant
import app.dadsaga.data.ContractValues.text
import app.dadsaga.domain.WeeklyQuest
import kotlinx.serialization.json.JsonObject
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration

/**
 * `contract/rules/weeks.json`, recorded by the Swift suite of the same name: the weeks every weekly rule stands on
 * (ADR-0023), under every first weekday, 1 = Sunday (ADR-0084 §7). The Swift core answers `calendars` under other
 * calendar systems too; Android has only the Gregorian one, and it must give the same weeks.
 */
class ContractWeeksTests {
    private val recorded = Contract.json("rules/weeks.json")

    @Test
    fun `given the week cases, when finding each week and its number, then it is what the recorded file holds`() {
        ContractReplay.check(ContractReplay.WEEKS) {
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
    ): JsonObject {
        val calendar = calendar(case)
        val week = WeeklyQuest.week(instant(case.requireString("date")), calendar)
        return when (section) {
            "weeks" -> {
                case.answered(
                    listOf("zone", "firstWeekday", "date"),
                    "start" to json(text(week.start)),
                    "end" to json(text(week.end)),
                    "seconds" to json(Math.toIntExact(Duration.between(week.start, week.end).seconds)),
                    "number" to json(WeeklyQuest.weekNumber(week, calendar)),
                )
            }

            "calendars" -> {
                case.answered(
                    listOf("calendar", "zone", "firstWeekday", "date"),
                    "start" to json(text(week.start)),
                    "end" to json(text(week.end)),
                )
            }

            else -> {
                error("No replay for the section $section")
            }
        }
    }
}

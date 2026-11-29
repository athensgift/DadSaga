package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/**
 * The Swift core's `ChildAgeTests.oneAgeRule`, without its saga periods (Android's 4.1a): the age, the day of each
 * month and the current world agree on every day for seven years.
 */
class ChildAgeTests {
    private val catalog =
        ContentCatalog(
            worlds =
                listOf(
                    World("w1", 1, text, text, WorldSpan.Months(0, 11)),
                    World("w2", 2, text, text, WorldSpan.Months(12, 47)),
                ),
            quests = emptyList(),
            bosses = emptyList(),
            firsts = emptyList(),
        )

    @ParameterizedTest
    @ValueSource(strings = ["2024-01-31", "2024-02-29"])
    fun `given a birth on 31 January or 29 February, when counting each day for seven years, then ages agree`(
        text: String,
    ) {
        val (year, month, date) = text.split("-").map(String::toInt)
        val birth = day(year, month, date)
        val child = Child(name = "Άννα", birthDay = birth)
        var day = birth
        while (day < birth.addingMonths(84)) {
            val age = checkNotNull(child.age(day).months)
            val turned = checkNotNull(child.day(atMonths = age))
            val next = checkNotNull(child.day(atMonths = age + 1))
            assertTrue(turned <= day && day < next, "$day")
            val current = UnlockRules.currentWorld(catalog, ChildAge.Months(age))?.id
            assertEquals(if (age < 12) "w1" else "w2", current, "$day")
            assertEquals(age >= 48, UnlockRules.isBeyondContent(catalog, ChildAge.Months(age)), "$day")
            day = day.addingDays(1)
        }
    }

    @ParameterizedTest
    @ValueSource(ints = [0, 1, 5])
    fun `given a child not born yet or a day before the birth, when reading the age, then it is before the birth`(
        days: Int,
    ) {
        val birth = day(2026, 3, 15)
        assertEquals(ChildAge.BeforeBirth, Child(name = "", birthDay = null).age(birth.addingDays(days)))
        assertEquals(ChildAge.BeforeBirth, Child(name = "", birthDay = birth).age(birth.addingDays(-days - 1)))
    }
}

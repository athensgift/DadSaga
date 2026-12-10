package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.time.ZoneId

/** The Swift core's `ChildAgeTests`: one age rule for the child's age, the years, the worlds and the birthdays. */
class ChildAgeTests {
    @Test
    fun `given a birth day picked in Auckland, when the phone is in Los Angeles, then the birthday is on that day`() {
        val losAngeles = ZoneId.of("America/Los_Angeles")
        val child = Child(name = "Άννα", birthDay = day(2025, 3, 15))
        val catalog = SagaFixtures().catalog
        val april = day(2025, 4, 15).start(losAngeles).plusSeconds(12 * 3_600)
        val events = listOf(event(ProgressEvent.Kind.Quest("q1"), child.id, april.epochSecond))
        val march14 = day(2026, 3, 14).start(losAngeles).plusSeconds(12 * 3_600)
        val march15 = day(2026, 3, 15).start(losAngeles)

        assertNull(SagaOccasions.latest(child, events, catalog, march14, losAngeles))
        val onTheDay = SagaOccasions.latest(child, events, catalog, march15, losAngeles)
        assertEquals(SagaOccasion.Kind.Birthday(1), onTheDay?.kind)
        assertEquals(march15, onTheDay?.date)
    }

    @ParameterizedTest
    @ValueSource(strings = ["2024-01-31", "2024-02-29"])
    fun `given a birth on 31 January or 29 February, when counting each day for seven years, then all agree`(
        text: String,
    ) {
        val (year, month, date) = text.split("-").map(String::toInt)
        val birth = day(year, month, date)
        val catalog = SagaFixtures().catalog
        val child = Child(name = "Άννα", birthDay = birth)
        val zone = ZoneId.of("Europe/Athens")
        var day = birth
        while (day < birth.addingMonths(84)) {
            val age = checkNotNull(child.age(day).months)
            val turned = checkNotNull(child.day(atMonths = age))
            val next = checkNotNull(child.day(atMonths = age + 1))
            assertTrue(turned <= day && day < next, "$day")
            val start = day.start(zone)
            val told = checkNotNull(SagaPeriod.Year(age / 12 + 1).interval(child, catalog, start, zone))
            assertTrue(told.holds(start), "$day")
            val world =
                catalog.worlds.firstOrNull {
                    SagaPeriod.World(it.id).interval(child, catalog, start, zone)?.holds(start) ?: false
                }
            val months = ChildAge.Months(age)
            val current =
                UnlockRules.currentWorld(catalog, months).takeUnless { UnlockRules.isBeyondContent(catalog, months) }
            assertEquals(current, world, "$day")
            assertEquals(age >= 72, world == null, "$day")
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

package app.dadsaga.presentation.onboarding

import app.dadsaga.application.day
import app.dadsaga.presentation.shared.ChildDraft
import app.dadsaga.presentation.shared.calendarDay
import app.dadsaga.presentation.shared.localDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID

/**
 * The birth day in onboarding (ADR-0097 §4, §13), named as iOS's suite "Birth day in the editors" in
 * `BirthDayEditorTests.swift`. My family's cases come with 2.9a.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BirthDayEditorTests {
    private val auckland = ZoneId.of("Pacific/Auckland")

    @Test
    fun `given onboarding late in the evening in Auckland, when finishing, then the child's birth day is that day`() =
        runTest {
            val save = SpySaveProfile()
            val evening = ZonedDateTime.of(2025, 3, 15, 23, 30, 0, 0, auckland).toInstant()
            val sut = onboarding(save, clock = TestClock(evening), zone = auckland)
            sut.readyToFinish(name = "Άννα")

            sut.finish()
            runCurrent()

            assertEquals(
                day(2025, 3, 15),
                save.saved
                    .single()
                    .children[0]
                    .birthDay,
            )
        }

    @Test
    fun `given onboarding just after midnight in Auckland, when finishing, then the day is Auckland's, not UTC's`() =
        runTest {
            val save = SpySaveProfile()
            // 11:30 on 15 March in UTC.
            val night = ZonedDateTime.of(2025, 3, 16, 0, 30, 0, 0, auckland).toInstant()
            val sut = onboarding(save, clock = TestClock(night), zone = auckland)
            sut.readyToFinish(name = "Άννα")

            sut.finish()
            runCurrent()

            assertEquals(
                day(2025, 3, 16),
                save.saved
                    .single()
                    .children[0]
                    .birthDay,
            )
        }

    @Test
    fun `given the date dialog, when the dad picks 15 March, then the child is born that day, shown so`() {
        val draft = ChildDraft(id = UUID.randomUUID(), name = "Άννα", birthDay = day(2024, 1, 1))

        val picked = draft.pickingBirthDay(LocalDate.of(2025, 3, 15).calendarDay)

        assertEquals(day(2025, 3, 15), picked.birthDay)
        assertEquals(LocalDate.of(2025, 3, 15), picked.birthDay.localDate)
    }

    @Test
    fun `given a child not born yet, when unticking it the day after, then the new day, but a picked day stays`() {
        val draft =
            ChildDraft(id = UUID.randomUUID(), name = "Άννα", birthDay = day(2025, 3, 15), isBorn = false)

        val born = draft.settingBorn(true, today = day(2025, 3, 16))
        assertEquals(day(2025, 3, 16), born.birthDay)

        // A day he picked is his, however he moves the switch after.
        val kept =
            born
                .pickingBirthDay(day(2025, 3, 14))
                .settingBorn(false, today = day(2025, 3, 16))
                .settingBorn(true, today = day(2025, 3, 17))
        assertEquals(day(2025, 3, 14), kept.birthDay)
    }

    @Test
    fun `given today, when a day after it is picked, then it is ignored, and today itself is taken`() =
        runTest {
            val sut = onboarding()
            val child = sut.loaded.children[0]
            val today = sut.loaded.latestBirthDay

            sut.pickBirthDay(child.id, today.plusDays(1))
            assertEquals(child, sut.loaded.children[0])

            sut.pickBirthDay(child.id, today.minusYears(1))
            sut.pickBirthDay(child.id, today)
            assertEquals(today, sut.loaded.children[0].birthDay)
        }
}

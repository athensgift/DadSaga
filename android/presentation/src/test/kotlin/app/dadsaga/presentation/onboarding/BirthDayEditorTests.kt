package app.dadsaga.presentation.onboarding

import app.dadsaga.application.day
import app.dadsaga.application.testDad
import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildField
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.presentation.family.SpyUpdateFamily
import app.dadsaga.presentation.family.StubGetFamily
import app.dadsaga.presentation.family.form
import app.dadsaga.presentation.family.myFamily
import app.dadsaga.presentation.shared.ChildDraft
import app.dadsaga.presentation.shared.calendarDay
import app.dadsaga.presentation.shared.localDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID

/**
 * The birth day in onboarding (ADR-0097 §4, §13) and in My family (ADR-0108 §8), named as iOS's suite "Birth day in
 * the editors" in `BirthDayEditorTests.swift`: the day the dad picked, wherever the phone is (ADR-0048 §2).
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

    @Test
    fun `given a child born on 15 March, when My family opens in Los Angeles and saves, then 15 March stays`() =
        runTest {
            val update = SpyUpdateFamily()
            val anna = Child(name = "Άννα", birthDay = day(2025, 3, 15))
            val sut =
                myFamily(
                    getFamily =
                        StubGetFamily(PlayerProfile(id = testDad, children = listOf(anna), heroClassID = "h-cool")),
                    update = update,
                    zone = { ZoneId.of("America/Los_Angeles") },
                )

            assertEquals(LocalDate.of(2025, 3, 15), sut.form.children[0].birthDay)
            sut.save()
            runCurrent()

            // Saved unchanged: the day stays as stored, so the edit sets none.
            assertTrue(update.saved!!.isEmpty)
        }

    @Test
    fun `given My family opened in Athens, when the phone moves to London and a name changes, then the days stay`() =
        runTest {
            val update = SpyUpdateFamily()
            val children =
                listOf(
                    Child(name = "Άννα", birthDay = day(2025, 3, 15)),
                    Child(name = "Λευτέρης", birthDay = day(2026, 5, 21)),
                )
            var zone = ZoneId.of("Europe/Athens")
            val sut =
                myFamily(
                    getFamily =
                        StubGetFamily(PlayerProfile(id = testDad, children = children, heroClassID = "h-cool")),
                    update = update,
                    clock = TestClock(ZonedDateTime.of(2026, 6, 1, 0, 30, 0, 0, zone).toInstant()),
                    zone = { zone },
                )

            zone = ZoneId.of("Europe/London")
            sut.screenStarted()
            sut.setName(children[0].id, "Αννούλα")
            sut.save()
            runCurrent()

            val saved = update.saved!!
            assertEquals(listOf(children[0].id), saved.changed.map { it.child.id })
            assertEquals(setOf(ChildField.NAME), saved.changed.first().fields)
        }

    @Test
    fun `given a child not born yet in My family, when unticking it the next day, then the dialog is at that day`() =
        runTest {
            val clock = TestClock(ZonedDateTime.of(2025, 3, 15, 12, 0, 0, 0, auckland).toInstant())
            val baby = Child(name = "Μωρό", birthDay = null)
            val sut =
                myFamily(
                    getFamily =
                        StubGetFamily(PlayerProfile(id = testDad, children = listOf(baby), heroClassID = "h-cool")),
                    clock = clock,
                    zone = { auckland },
                )
            assertEquals(LocalDate.of(2025, 3, 15), sut.form.children[0].birthDay)

            clock.now = clock.now.plus(Duration.ofDays(1))
            sut.screenStarted()
            sut.setBorn(baby.id, true)

            assertTrue(sut.form.children[0].isBorn)
            assertEquals(LocalDate.of(2025, 3, 16), sut.form.children[0].birthDay)
        }

    @Test
    fun `given a stored birth day in My family, when ticking not born and unticking it, then that day is back`() =
        runTest {
            val anna = Child(name = "Άννα", birthDay = day(2025, 3, 15))
            val sut =
                myFamily(
                    getFamily =
                        StubGetFamily(PlayerProfile(id = testDad, children = listOf(anna), heroClassID = "h-cool")),
                    clock = TestClock(ZonedDateTime.of(2025, 6, 1, 12, 0, 0, 0, ZoneId.of("UTC")).toInstant()),
                )

            sut.setBorn(anna.id, false)
            sut.setBorn(anna.id, true)

            assertEquals(LocalDate.of(2025, 3, 15), sut.form.children[0].birthDay)
            assertFalse(sut.form.hasUnsavedChanges)
        }
}

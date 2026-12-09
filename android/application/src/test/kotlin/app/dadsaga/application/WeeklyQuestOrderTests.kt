package app.dadsaga.application

import app.dadsaga.application.WeeklyHighlights.QuestSlot
import app.dadsaga.application.WeeklyHighlightsUseCaseTests.Companion.calendar
import app.dadsaga.application.WeeklyHighlightsUseCaseTests.Companion.date
import app.dadsaga.application.WeeklyHighlightsUseCaseTests.Companion.text
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Quest
import app.dadsaga.domain.Skill
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.util.UUID

/**
 * The Swift core's `WeeklyQuestOrderTests` ("Weekly quest over the weeks"): over the weeks, a card comes back only
 * after every other card on offer that week has come up since (ADR-0072).
 */
class WeeklyQuestOrderTests {
    private companion object {
        fun quest(
            id: String,
            world: String = "w1",
            from: Int = 0,
            evergreen: Boolean = false,
        ) = Quest(id, world, text, text, Skill.CARE, xp = 15, minAgeMonths = from, isEvergreen = evergreen)

        /** Six cards from birth, three more at one month; then World 2 from three months, one of them evergreen. */
        val catalog =
            ContentCatalog(
                worlds =
                    listOf(
                        World("w0", 0, text, text, WorldSpan.BeforeBirth),
                        World("w1", 1, text, text, WorldSpan.Months(min = 0, max = 2)),
                        World("w2", 2, text, text, WorldSpan.Months(min = 3, max = 12)),
                    ),
                quests =
                    (1..3).map { quest("z$it", world = "w0") } +
                        (1..5).map { quest("a$it") } + quest("e1", evergreen = true) +
                        (1..3).map { quest("b$it", from = 1) } +
                        (1..4).map { quest("c$it", world = "w2", from = 3) },
                bosses = emptyList(),
                firsts = emptyList(),
            )

        val newborn = setOf("a1", "a2", "a3", "a4", "a5", "e1")
        val oneMonth = newborn + setOf("b1", "b2", "b3")
        val threeMonths = setOf("c1", "c2", "c3", "c4", "e1")

        /** Wednesday 4 March 2026; its week is the birth week. */
        val birthDay: CalendarDay = day(2026, 3, 4)
        val children = (1..20).map { UUID.fromString("00000000-0000-4000-8000-%012d".format(it)) }

        const val FIRST_MONTH_WEEK = 5
        const val THIRD_MONTH_WEEK = 14
    }

    private val progress = SpyProgressRepository()

    /** The Wednesday of a week, counted from the birth week. */
    private fun wednesday(week: Int): Instant = date(2026, 3, 4).plus(Duration.ofDays(7L * week))

    /** Worked out by hand: one month on 4 April (a Saturday, so from week 5), three on 4 June (a Thursday, week 14). */
    private fun offered(week: Int): Set<String> =
        when {
            week < FIRST_MONTH_WEEK -> newborn
            week < THIRD_MONTH_WEEK -> oneMonth
            else -> threeMonths
        }

    private suspend fun picks(
        childID: UUID,
        birthDay: CalendarDay? = Companion.birthDay,
        weeks: List<Int>,
    ): List<String> {
        val profiles = SpyProfileRepository()
        profiles.seed(profile(listOf(Child(id = childID, name = "Lena", birthDay = birthDay))))
        val sut =
            DefaultGetWeeklyHighlightsUseCase(StubContentRepository(catalog), profiles, progress, SpyPhotoStore()) {
                calendar
            }
        return weeks.mapNotNull { week ->
            (sut.execute(childID, wednesday(week), photoMaxPixelSize = null)?.quest as? QuestSlot.Suggested)?.quest?.id
        }
    }

    @Test
    fun `given cards joining with age and a new world, when weeks pass, then a card returns only after the others`() =
        runTest {
            for (child in children) {
                val shown = picks(child, weeks = (0 until 40).toList())
                assertEquals(40, shown.size)
                shown.forEachIndexed { week, id ->
                    assertTrue(id in offered(week), "week $week: $id")
                    val before = shown.subList(0, week).lastIndexOf(id)
                    if (before < 0) return@forEachIndexed
                    val since = shown.subList(before + 1, week).toSet()
                    assertTrue(since.containsAll(offered(week) - id), "week $week: $id came back early")
                }
            }
        }

    @Test
    fun `given any week, when asking out of order, or after doing quests, then each week's quest is the same`() =
        runTest {
            val child = children[0]
            val weeks = (0 until 20).toList()
            val shown = picks(child, weeks = weeks)

            shown.forEachIndexed { week, id ->
                if (week % 3 == 0) progress.add(event(ProgressEvent.Kind.Quest(id), child, wednesday(week)))
            }
            val backwards = picks(child, weeks = weeks.reversed())

            assertEquals(shown.reversed(), backwards)
        }

    @Test
    fun `given a child not born yet, when the birth day is set, then the weeks before the birth keep their quest`() =
        runTest {
            val child = children[0]
            val weeks = (-9 until 0).toList()
            val unborn = picks(child, birthDay = null, weeks = weeks)

            assertEquals(setOf("z1", "z2", "z3"), unborn.take(3).toSet())
            assertEquals(unborn, picks(child, weeks = weeks))
        }

    @Test
    fun `given a child not born yet, when asking about weeks far back or ahead, then there is a quest`() =
        runTest {
            assertEquals(2, picks(children[0], birthDay = null, weeks = listOf(-1880, 3860)).size)
        }

    @Test
    fun `given two children, when the weeks pass, then their orders differ`() =
        runTest {
            val weeks = (0 until 9).toList()
            assertNotEquals(picks(children[0], weeks = weeks), picks(children[1], weeks = weeks))
        }
}

package app.dadsaga.presentation.home

import app.dadsaga.domain.BossFight
import app.dadsaga.domain.ChildAge
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.Skill
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.SagaTexts
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import app.dadsaga.localization.LocalizedText as Text

/**
 * Home's text (ADR-0098 §5), iOS's "Home text in both languages": here, the `Strings` member and argument chosen; the
 * read-back checks each in both languages on the emulator. A world's ages, ideal start and what was kept there are
 * the map's (ADR-0106 §7).
 */
class HomeStringsTests {
    private fun years(text: String) = Text.Verbatim(text)

    private fun world(span: WorldSpan) = World("w", 1, HomeStub.text, HomeStub.text, span)

    @Test
    fun `given each kind of span, when saying its ages, then months up to two years, then whole and half years`() {
        assertEquals(Strings.beforeBirth, SagaTexts.ageRange(WorldSpan.BeforeBirth))
        assertEquals(Strings.monthsRange(0, 8), SagaTexts.ageRange(WorldSpan.Months(0, 8)))
        assertEquals(Strings.monthsRange(9, 24), SagaTexts.ageRange(WorldSpan.Months(9, 24)))
        assertEquals(Strings.yearsRange(years("2"), years("3½")), SagaTexts.ageRange(WorldSpan.Months(25, 41)))
        assertEquals(Strings.fromYears(years("0½")), SagaTexts.ageRange(WorldSpan.Months(9, null)))
        assertEquals(Strings.fromYears(years("6")), SagaTexts.ageRange(WorldSpan.Months(72, null)))
    }

    @Test
    fun `given a world ahead, when saying when it is ideal, then from its start, and nothing before birth`() {
        assertNull(SagaTexts.idealStart(world(WorldSpan.BeforeBirth)))
        assertEquals(Strings.ideallyAfterTheBirth, SagaTexts.idealStart(world(WorldSpan.Months(0, 8))))
        assertEquals(Strings.ideallyFromMonths(1), SagaTexts.idealStart(world(WorldSpan.Months(1, 8))))
        assertEquals(Strings.ideallyFromMonths(9), SagaTexts.idealStart(world(WorldSpan.Months(9, 24))))
        assertEquals(Strings.ideallyFromYears(years("2")), SagaTexts.idealStart(world(WorldSpan.Months(25, 41))))
        assertEquals(Strings.ideallyFromYears(years("3½")), SagaTexts.idealStart(world(WorldSpan.Months(42, null))))
    }

    @Test
    fun `given what was kept in a world, when saying it, then its quests and bosses, never what is left`() {
        assertEquals(
            Text.Joined(listOf(Strings.questsCount(7), Strings.bossesCount(1))),
            SagaTexts.worldProgress(7, 1),
        )
        assertEquals(
            Text.Joined(listOf(Strings.questsCount(1), Strings.bossesCount(2))),
            SagaTexts.worldProgress(1, 2),
        )
    }

    @Test
    fun `given a quest done once and three times, then the done line is the plural with the count`() {
        assertEquals(Strings.doneTimes(1), SagaTexts.doneTimes(1))
        assertEquals(Strings.doneTimes(3), SagaTexts.doneTimes(3))
    }

    @Test
    fun `given a child on the way and of 0, 1, 5 and 30 months, then the age is on the way, newborn, months, years`() {
        val ages =
            listOf(
                ChildAge.BeforeBirth,
                ChildAge.Months(0),
                ChildAge.Months(1),
                ChildAge.Months(5),
                ChildAge.Months(30),
            )

        assertEquals(
            listOf(Strings.onTheWay, Strings.newborn, Strings.monthsOld(1), Strings.monthsOld(5), Strings.yearsOld(2)),
            ages.map(SagaTexts::age),
        )
        assertEquals(Strings.monthsOld(23), SagaTexts.age(ChildAge.Months(23)))
        assertEquals(Strings.yearsOld(2), SagaTexts.age(ChildAge.Months(24)))
    }

    @Test
    fun `given a boss for when life changes, once recorded, then you were there, every other defeated`() {
        fun boss(isSituational: Boolean) =
            BossFight(
                id = "b",
                worldID = "w",
                title = HomeStub.text,
                intro = HomeStub.text,
                guide = emptyList(),
                badge = LocalizedText(el = "Σταθερό έδαφος", en = "Solid Ground"),
                skill = Skill.RESILIENCE,
                xp = 100,
                minAgeMonths = 0,
                isSituational = isSituational,
            )
        val badge = Text.Bilingual("Σταθερό έδαφος", "Solid Ground")

        assertEquals(Text.Joined(listOf(Strings.youWereThere, badge)), SagaTexts.recorded(boss(isSituational = true)))
        assertEquals(Text.Joined(listOf(Strings.defeated, badge)), SagaTexts.recorded(boss(isSituational = false)))
    }
}

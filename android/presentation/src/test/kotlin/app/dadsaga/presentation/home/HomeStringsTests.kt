package app.dadsaga.presentation.home

import app.dadsaga.domain.BossFight
import app.dadsaga.domain.ChildAge
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.Skill
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.SagaTexts
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import app.dadsaga.localization.LocalizedText as Text

/**
 * Home's text (ADR-0098 §5), iOS's "Home text in both languages": here, the `Strings` member and argument chosen; the
 * read-back checks each in both languages on the emulator.
 */
class HomeStringsTests {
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

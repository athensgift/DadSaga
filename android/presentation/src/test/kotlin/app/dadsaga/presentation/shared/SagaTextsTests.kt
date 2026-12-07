package app.dadsaga.presentation.shared

import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.home.HomeStub
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** A world's ages, ideal start and what was kept there (ADR-0106 §7), as iOS's `HomeStrings`. */
class SagaTextsTests {
    private fun years(text: String) = LocalizedText.Verbatim(text)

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
        assertEquals(Strings.ideallyFromMonths(9), SagaTexts.idealStart(world(WorldSpan.Months(9, 24))))
        assertEquals(Strings.ideallyFromYears(years("2")), SagaTexts.idealStart(world(WorldSpan.Months(25, 41))))
        assertEquals(Strings.ideallyFromYears(years("3½")), SagaTexts.idealStart(world(WorldSpan.Months(42, null))))
    }

    @Test
    fun `given what was kept in a world, when saying it, then its quests and bosses, never what is left`() {
        assertEquals(
            LocalizedText.Joined(listOf(Strings.questsCount(7), Strings.bossesCount(1))),
            SagaTexts.worldProgress(7, 1),
        )
    }
}

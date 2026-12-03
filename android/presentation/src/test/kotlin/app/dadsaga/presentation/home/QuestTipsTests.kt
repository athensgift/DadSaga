package app.dadsaga.presentation.home

import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.Quest
import app.dadsaga.domain.QuestTip
import app.dadsaga.domain.Skill
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
import app.dadsaga.localization.Strings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import app.dadsaga.localization.LocalizedText as Text

/** Quest tips and evergreen quests on home, iOS's "HomeViewModel, quest tips and evergreen quests", the cards' part. */
@OptIn(ExperimentalCoroutinesApi::class)
class QuestTipsTests {
    private val text = HomeStub.text
    private val tip =
        QuestTip(
            title = LocalizedText(el = "Ο καναπές είναι παγίδα", en = "The sofa is a trap"),
            steps = listOf(LocalizedText(el = "Βήμα ένα", en = "Step one")),
            isMedical = true,
        )
    private val catalog =
        ContentCatalog(
            worlds =
                listOf(
                    World("w1", 1, text, text, WorldSpan.Months(0, 8)),
                    World("w2", 2, text, text, WorldSpan.Months(9, 24)),
                ),
            quests =
                listOf(
                    Quest("q1", "w1", text, text, Skill.CARE, 20, 0, tip = tip, isEvergreen = true),
                    Quest("q2", "w2", text, text, Skill.PLAY, 20, 9),
                ),
            bosses = emptyList(),
            firsts = emptyList(),
            heroClasses = HomeStub.catalog.heroClasses,
        )

    @Test
    fun `given an evergreen quest from an earlier world, when appearing, then it follows the current world's quests`() =
        runTest {
            val cards = home(HomeStores(HomeStub.profile, catalog).overview()).loaded.cards

            assertEquals(listOf("q2", "q1"), cards.map { it.id })
        }

    @Test
    fun `given a quest with a tip, when showing its card, then the card is marked with the tip's title`() =
        runTest {
            val cards = home(HomeStores(HomeStub.profile, catalog).overview()).loaded.cards

            assertEquals(
                listOf(null, Text.Bilingual("Ο καναπές είναι παγίδα", "The sofa is a trap")),
                cards.map { it.hint },
            )
        }

    @Test
    fun medicalTip() =
        runTest {
            val sut = home(HomeStores(HomeStub.profile, catalog).overview())

            sut.selectCard("q1")

            val quest = sut.sheet?.card as QuestDetail
            assertEquals(
                TipDetail(
                    Text.Bilingual("Ο καναπές είναι παγίδα", "The sofa is a trap"),
                    listOf(Text.Bilingual("Βήμα ένα", "Step one")),
                ),
                quest.tip,
            )
            assertEquals(Strings.medicalDisclaimer, quest.footer)
        }

    @Test
    fun noTip() =
        runTest {
            val sut = home(HomeStores(HomeStub.profile, catalog).overview())

            sut.selectCard("q2")

            val quest = sut.sheet?.card as QuestDetail
            assertNull(quest.tip)
            assertNull(quest.footer)
        }
}

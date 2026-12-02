package app.dadsaga.presentation.home

import app.dadsaga.domain.ProgressEvent
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Home's title line with its level, and the dad's four skills (ADR-0059), iOS's "HomeViewModel, level and skills". */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeSkillsTests {
    private val inWaiting = LocalizedText.Bilingual("Σε αναμονή", "In waiting")
    private val skillNames = listOf(Strings.care, Strings.play, Strings.patience, Strings.resilience)

    @Test
    fun `given a new dad, when home loads, then he is Level 0 and all four skills are there, in order, not grown`() =
        runTest {
            val content = home(HomeStores(HomeStub.profile).overview()).loaded

            assertEquals(LocalizedText.Joined(listOf(Strings.level(0), inWaiting)), content.title?.text)
            assertEquals(LocalizedText.Joined(listOf(Strings.level(0), inWaiting), ", "), content.title?.spoken)
            assertEquals(skillNames, content.skills.marks.map { it.name })
            assertEquals(
                listOf(CardSymbol.CARE, CardSymbol.PLAY, CardSymbol.PATIENCE, CardSymbol.RESILIENCE),
                content.skills.marks.map { it.symbol },
            )
            assertTrue(content.skills.marks.all { it.growth == 0.0 })
        }

    @Test
    fun `given the skills row, when TalkBack reads it, then it hears Your skills and the four names, no number`() =
        runTest {
            val skills = home(HomeStores(HomeStub.profile).overview()).loaded.skills

            assertEquals(
                LocalizedText.Joined(listOf(Strings.yourSkills, LocalizedText.AndList(skillNames)), ", "),
                skills.spoken,
            )
            assertTrue(numbers(skills.spoken).isEmpty())
        }

    @Test
    fun `given the first quest brings a title, then the line reads its level and name, in both languages`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview())
            stores.add(HomeStub.entry(ProgressEvent.Kind.Quest("q1")))
            sut.onForeground()
            runCurrent()

            val parts = listOf(Strings.level(1), LocalizedText.Bilingual("Νέος στο ταξίδι", "New to the journey"))
            assertEquals(TitleLine(LocalizedText.Joined(parts), LocalizedText.Joined(parts, ", ")), sut.loaded.title)
            // One quest of 20 care XP, half grown at 80; the mark waiting for its celebration is 2.6c's.
            assertEquals(
                listOf(20.0 / 100.0, 0.0, 0.0, 0.0),
                sut.loaded.skills.marks
                    .map { it.growth },
            )
        }

    @Test
    fun `given a first captured, when home loads, then it counts toward the title but grows no skill`() =
        runTest {
            val stores = HomeStores(HomeStub.profile, events = listOf(HomeStub.entry(ProgressEvent.Kind.First("f1"))))

            val content = home(stores.overview()).loaded

            assertEquals(Strings.level(1), (content.title?.text as LocalizedText.Joined).parts.first())
            assertTrue(content.skills.marks.all { it.growth == 0.0 })
        }

    /** Every number inside [text]'s arguments: none may be read for a skill (ADR-0059 §2). */
    private fun numbers(text: LocalizedText): List<Any> =
        when (text) {
            is LocalizedText.Resource -> text.args.flatMap { if (it is LocalizedText) numbers(it) else listOf(it) }
            is LocalizedText.Plural -> listOf(text.count)
            is LocalizedText.Joined -> text.parts.flatMap(::numbers)
            is LocalizedText.AndList -> text.parts.flatMap(::numbers)
            is LocalizedText.Day -> listOf(text.date)
            is LocalizedText.Verbatim -> text.text.filter(Char::isDigit).toList()
            is LocalizedText.Bilingual -> (text.el + text.en).filter(Char::isDigit).toList()
        }
}

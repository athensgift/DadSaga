package app.dadsaga.presentation.home

import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Quest
import app.dadsaga.domain.Skill
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.CardSymbol
import app.dadsaga.presentation.shared.SagaTexts
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.milliseconds

/**
 * Home's title line with its level, and the dad's four skills, their marks waiting under a celebration and then rising
 * (ADR-0059, ADR-0100 §5), iOS's "HomeViewModel, level and skills".
 */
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
            is LocalizedText.DayMonth -> listOf(text.date)
            is LocalizedText.MonthYear -> listOf(text.month)
            is LocalizedText.DateTime -> listOf(text.instant)
            is LocalizedText.FileSize -> listOf(text.bytes)
            is LocalizedText.Verbatim -> text.text.filter(Char::isDigit).toList()
            is LocalizedText.Bilingual -> (text.el + text.en).filter(Char::isDigit).toList()
        }

    @Test
    fun `given a quest just recorded, when its celebration shows, then its mark waits, then rises once it goes`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))

            record(sut)
            assertTrue(sut.growths.all { it == 0.0 })
            assertEquals(listOf(0, 0, 0, 0), sut.rises)
            // Not even if home is read again meanwhile.
            sut.onForeground()
            runCurrent()
            assertTrue(sut.growths.all { it == 0.0 })

            pass(HomeViewModel.CELEBRATION_TIME)

            assertTrue(sut.growths[0] > 0.0)
            assertEquals(listOf(1, 0, 0, 0), sut.rises)
        }

    @Test
    fun `given a quest just recorded, when undone under its celebration, then its mark never moved, nothing rises`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            record(sut)

            sut.undoLastRecord()
            runCurrent()
            pass(HomeViewModel.CELEBRATION_TIME)

            assertTrue(sut.growths.all { it == 0.0 })
            assertEquals(listOf(0, 0, 0, 0), sut.rises)
        }

    @Test
    fun `given a quest whose mark has risen, when it is undone, then the mark is lower at once, with no new rise`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            record(sut)
            pass(HomeViewModel.CELEBRATION_TIME)

            sut.undoLastRecord()
            runCurrent()

            assertTrue(sut.growths.all { it == 0.0 })
            assertEquals(listOf(1, 0, 0, 0), sut.rises)
        }

    @Test
    fun `given a quest under its celebration, when undoing it fails, then its mark shows what it grew, with no rise`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val recording = ControlledRecording(stores)
            val sut = home(stores.overview(), recording = recording)
            record(sut)
            recording.undoFails = true

            sut.undoLastRecord()
            runCurrent()

            assertTrue(sut.growths[0] > 0.0)
            assertEquals(listOf(0, 0, 0, 0), sut.rises)
        }

    @Test
    fun `given a mark waiting, when its entries are deleted meanwhile, then it is lower at once`() =
        runTest {
            val stores =
                HomeStores(HomeStub.profile, events = listOf(HomeStub.entry(ProgressEvent.Kind.Quest("q1"))))
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            val before = sut.growths[0]
            assertTrue(before > 0.0)
            record(sut)
            assertEquals(before, sut.growths[0])

            // As from the timeline: both care entries go.
            stores.progress.fetchEvents().forEach { stores.progress.delete(it.id) }
            sut.onForeground()
            runCurrent()

            assertEquals(0.0, sut.growths[0])
            assertEquals(listOf(0, 0, 0, 0), sut.rises)
        }

    @Test
    fun `given two quick cards, when each celebration goes, then the mark rises one card at a time`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))

            record(sut)
            pass(500.milliseconds)
            record(sut)
            // The first's celebration was replaced: its mark rose to one card.
            val oneCard = sut.growths[0]
            assertTrue(oneCard > 0.0)
            assertEquals(listOf(1, 0, 0, 0), sut.rises)

            pass(HomeViewModel.CELEBRATION_TIME)
            assertTrue(sut.growths[0] > oneCard)
            assertEquals(listOf(2, 0, 0, 0), sut.rises)
        }

    @Test
    fun `given a boss, when its celebration goes, then its skill's mark rises too`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))

            record(sut, "b1")
            assertEquals(0.0, sut.growths[0])
            pass(HomeViewModel.CELEBRATION_TIME)

            assertTrue(sut.growths[0] > 0.0)
            assertEquals(listOf(1, 0, 0, 0), sut.rises)
        }

    @Test
    fun `given a quest of each skill, when each celebration goes, then each grows its own mark and says so`() =
        runTest {
            val quests =
                listOf(Skill.PLAY, Skill.PATIENCE, Skill.RESILIENCE).map { skill ->
                    Quest("q-$skill", "w1", HomeStub.text, HomeStub.text, skill, xp = 20, minAgeMonths = 0)
                }
            val stores = HomeStores(HomeStub.profile, HomeStub.catalogWith(quests = HomeStub.catalog.quests + quests))
            val sut = home(stores.overview(), recording = ControlledRecording(stores))

            quests.forEachIndexed { index, quest ->
                record(sut, quest.id)
                assertEquals(SagaTexts.grew(quest.skill), sut.loadedState.celebration?.skill)
                assertEquals(0.0, sut.growths[index + 1])
                pass(HomeViewModel.CELEBRATION_TIME)
                assertTrue(sut.growths[index + 1] > 0.0)
                assertEquals(1, sut.rises[index + 1])
            }
            assertEquals(0.0, sut.growths[0])
        }

    @Test
    fun `given a celebration, when the dad leaves for another tab, then it waits and its mark rises on his return`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val shown = MutableStateFlow(true)
            val sut = home(stores.overview(), shown = shown, recording = ControlledRecording(stores))
            record(sut)

            pass(1_000.milliseconds)
            shown.value = false
            runCurrent()
            pass(HomeViewModel.CELEBRATION_TIME)
            assertNotNull(sut.loadedState.celebration)
            assertEquals(0.0, sut.growths[0])

            shown.value = true
            runCurrent()
            pass(2_000.milliseconds)
            assertNotNull(sut.loadedState.celebration)
            pass(200.milliseconds)
            assertNull(sut.loadedState.celebration)
            assertTrue(sut.growths[0] > 0.0)
            assertEquals(listOf(1, 0, 0, 0), sut.rises)
        }

    @Test
    fun `given a save that ends after the dad left, when time passes, then its celebration waits for his return`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val shown = MutableStateFlow(true)
            val recording = ControlledRecording(stores).apply { holds = true }
            val sut = home(stores.overview(), shown = shown, recording = recording)
            sut.selectCard("q1")
            sut.completeSelectedQuest()
            runCurrent()

            shown.value = false
            runCurrent()
            recording.release()
            runCurrent()
            pass(HomeViewModel.CELEBRATION_TIME)
            assertNotNull(sut.loadedState.celebration)
            assertEquals(0.0, sut.growths[0])

            shown.value = true
            runCurrent()
            pass(HomeViewModel.CELEBRATION_TIME)
            assertNull(sut.loadedState.celebration)
            assertTrue(sut.growths[0] > 0.0)
        }
}

package app.dadsaga.presentation.film

import app.dadsaga.application.SagaFilm
import app.dadsaga.application.SagaFilmFixture
import app.dadsaga.application.event
import app.dadsaga.application.profile
import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildLook
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.SagaPeriod
import app.dadsaga.domain.photoID
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.CompanionStage
import app.dadsaga.presentation.shared.childFeatures
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The Swift core's `SagaFilmScriptBuilder` tests: what each card of the film says, and the film's file name
 * (ADR-0036 §5, ADR-0037 §2, ADR-0041). No age and no XP on any card (ADR-0006).
 */
class SagaFilmScriptBuilderTests {
    private val fixture = SagaFilmFixture()
    private val zone: ZoneId = ZoneOffset.UTC

    /** Άννα's film of everything: a quest with a photo, a first with a cover, a note and a further photo. */
    private suspend fun film(): SagaFilm {
        fixture.family()
        fixture.progress.add(
            event(ProgressEvent.Kind.Quest("q1"), fixture.anna.id, fixture.date(1)).copy(photoIDs = listOf("quest")),
        )
        fixture.progress.add(
            event(ProgressEvent.Kind.First("f-walk"), fixture.anna.id, fixture.date(3))
                .copy(photoIDs = listOf("cover", "more"), note = "  First steps!\n"),
        )
        return checkNotNull(fixture.sut().execute(null, SagaPeriod.Everything, fixture.date(4)))
    }

    private fun script(
        film: SagaFilm,
        showsDates: Boolean = true,
    ) = SagaFilmScriptBuilder(zone).script(film, SagaFilmFormat.VERTICAL, false, showsDates, SagaFilmFixture.music)

    @Test
    fun `given a film, when scripted, then each storyboard scene is one scene as long, in order`() =
        runTest {
            val film = film()

            val script = script(film)

            assertEquals(film.storyboard.scenes.map { it.seconds }, script.scenes.map { it.seconds })
            assertEquals(
                film.storyboard.scenes.map { it.kind::class.simpleName },
                listOf("Opening", "Entry", "Entry", "Photo", "Credits"),
            )
            assertEquals(film.storyboard.scenes.map { it.photoID }, script.scenes.map { it.card.photoID })
            assertEquals("DadSaga-Anna", script.title)
            assertEquals(SagaFilmFixture.music, script.music)
        }

    @Test
    fun `given the dates switch on, when scripted, then the opening and the first say when, in the sheet's zone`() =
        runTest {
            val film = film()

            val scenes = script(film).scenes.map { it.card }

            val opening = scenes.first() as SagaFilmCard.Opening
            assertEquals(LocalizedText.Verbatim("Άννα"), opening.name)
            assertEquals(Strings.theWholeSaga, opening.period)
            val span = film.storyboard.span
            assertEquals(LocalizedText.MonthSpan(span.start, span.end, zone), opening.dates)
            val first = scenes.filterIsInstance<SagaFilmCard.First>().single()
            assertEquals("👣", first.emoji)
            assertEquals(LocalizedText.LongDay(fixture.date(3).atZone(zone).toLocalDate()), first.date)
            // The note as the dad wrote it, without the spaces around it.
            assertEquals("First steps!", first.note)
            assertEquals("cover", first.photoID)
            assertEquals(
                listOf(SagaFilmCard.Photo("quest"), SagaFilmCard.Photo("more")),
                scenes.filterIsInstance<SagaFilmCard.Photo>(),
            )
        }

    @Test
    fun `given the dates switch off, when scripted, then no card says when`() =
        runTest {
            val cards = script(film(), showsDates = false).scenes.map { it.card }

            assertNull((cards.first() as SagaFilmCard.Opening).dates)
            assertNull(cards.filterIsInstance<SagaFilmCard.First>().single().date)
        }

    @Test
    fun `given a quest and no boss, when the credits are written, then no bosses are counted and the music is named`() =
        runTest {
            val credits = script(film()).scenes.last().card as SagaFilmCard.Credits

            assertEquals(
                listOf(Strings.starring, Strings.theHero, Strings.title, Strings.together, Strings.music),
                credits.lines.map { it.role },
            )
            assertEquals(LocalizedText.Verbatim("Άννα"), credits.lines.first().name)
            // One quest, and no "0 bosses" (ADR-0006).
            assertEquals(LocalizedText.Joined(listOf(Strings.questsCount(1)), " · "), credits.lines[3].name)
            assertEquals(
                LocalizedText.Joined(
                    listOf(LocalizedText.Bilingual(el = "Θέμα", en = "Theme"), LocalizedText.Verbatim("Dad")),
                    " · ",
                ),
                credits.lines.last().name,
            )
            assertEquals(Strings.madeWithDadsaga, credits.signature)
        }

    @Test
    fun `given the child's age at the film's end, when the family is drawn, then the child is at that stage`() =
        runTest {
            val film = film()

            val family = (script(film).scenes.first().card as SagaFilmCard.Opening).family

            assertEquals(CompanionStage.of(film.storyboard.childAge), family.child.stage)
            assertEquals(CompanionStage.BABY, family.child.stage)
            assertEquals(film.medalCount, family.hero.medals)
        }

    @Test
    fun `given a child with a look, when the family is drawn, then the child has it`() =
        runTest {
            val look = ChildLook(hair = ChildLook.Hair.CURLY, glasses = ChildLook.Glasses.ROUND)
            val baby = Child(name = "Μπέμπης", birthDay = null, look = look)
            fixture.profiles.seed(profile(listOf(baby)))
            fixture.progress.add(event(ProgressEvent.Kind.First("f-walk"), baby.id, fixture.date(1)))
            val film = checkNotNull(fixture.sut().execute(baby.id, SagaPeriod.Everything, fixture.date(2)))

            val opening = script(film).scenes.first().card as SagaFilmCard.Opening

            assertEquals(look.childFeatures, opening.family.child.features)
        }

    @Test
    fun `given two worlds and a boss, when scripted, then chapters are numbered and the boss has its day`() =
        runTest {
            fixture.family()
            fixture.progress.add(
                event(
                    ProgressEvent.Kind.Quest("q1"),
                    fixture.anna.id,
                    fixture.date(1),
                ).copy(photoIDs = listOf("quest")),
            )
            fixture.progress.add(event(ProgressEvent.Kind.Boss("b1"), fixture.anna.id, fixture.date(10)))
            val film = checkNotNull(fixture.sut().execute(null, SagaPeriod.Everything, fixture.date(11)))

            val cards = script(film).scenes.map { it.card }

            val chapters = cards.filterIsInstance<SagaFilmCard.Chapter>()
            assertTrue(chapters.isNotEmpty())
            assertEquals(chapters.indices.map { Strings.chapter(it + 1) }, chapters.map { it.heading })
            val boss = cards.filterIsInstance<SagaFilmCard.Boss>().single()
            assertEquals(LocalizedText.LongDay(fixture.date(10).atZone(zone).toLocalDate()), boss.date)
            assertNull(boss.photoID)
            // The boss comes after the chapter of its world.
            assertTrue(cards.indexOf(chapters.last()) < cards.indexOf(boss))
        }

    @Test
    fun `given a child not born yet with a first, when scripted, then the opening draws the mark`() =
        runTest {
            val baby = Child(name = "Μπέμπης", birthDay = null)
            fixture.profiles.seed(profile(listOf(baby)))
            fixture.progress.add(event(ProgressEvent.Kind.First("f-walk"), baby.id, fixture.date(1)))
            val film = checkNotNull(fixture.sut().execute(baby.id, SagaPeriod.Everything, fixture.date(2)))

            val opening = script(film, showsDates = false).scenes.first().card as SagaFilmCard.Opening

            assertEquals(LocalizedText.Verbatim("Μπέμπης"), opening.name)
            assertEquals(CompanionStage.ON_THE_WAY, opening.family.child.stage)
        }

    @Test
    fun `given a Greek name, when named, then it is written in Latin letters after the app's name`() {
        assertEquals("DadSaga-Nikos", SagaFilmScriptBuilder.fileName("Νίκος"))
        assertEquals("DadSaga-Anna", SagaFilmScriptBuilder.fileName("  Άννα  "))
        assertEquals("DadSaga-Thodoris", SagaFilmScriptBuilder.fileName("Θοδωρής"))
        assertEquals("DadSaga-Chloi", SagaFilmScriptBuilder.fileName("Χλόη"))
        assertEquals("DadSaga-Psychi", SagaFilmScriptBuilder.fileName("Ψυχή"))
        assertEquals("DadSaga-Xenia", SagaFilmScriptBuilder.fileName("Ξένια"))
        assertEquals("DadSaga-Eythymios", SagaFilmScriptBuilder.fileName("Ευθύμιος"))
        assertEquals("DadSaga-Rafail", SagaFilmScriptBuilder.fileName("Ραφαήλ"))
        assertEquals("DadSaga-Paisios", SagaFilmScriptBuilder.fileName("Παΐσιος"))
        assertEquals("DadSaga-Anna-Maria", SagaFilmScriptBuilder.fileName("Άννα Μαρία"))
    }

    @Test
    fun `given accents and other scripts, when named, then accents are dropped and the rest becomes one dash`() {
        assertEquals("DadSaga-Zoe", SagaFilmScriptBuilder.fileName("Zoë"))
        assertEquals("DadSaga-Jose-Maria", SagaFilmScriptBuilder.fileName("José María"))
        assertEquals("DadSaga-Francois", SagaFilmScriptBuilder.fileName("François"))
        assertEquals("DadSaga-Mary-Jane", SagaFilmScriptBuilder.fileName("Mary - Jane"))
        assertEquals("DadSaga-A-B-C", SagaFilmScriptBuilder.fileName("A/B:C"))
        assertEquals("DadSaga-A-B", SagaFilmScriptBuilder.fileName("A\nB\t"))
        assertEquals("DadSaga-Leo2", SagaFilmScriptBuilder.fileName("Leo2"))
        assertEquals("DadSaga-Chloi", SagaFilmScriptBuilder.fileName("👶 Χλόη 👶"))
        assertEquals("DadSaga-Ma-ia", SagaFilmScriptBuilder.fileName("Ma😀ia"))
    }

    @Test
    fun `given nothing a file name can keep, when named, then it is the app's name alone`() {
        assertEquals("DadSaga", SagaFilmScriptBuilder.fileName(""))
        assertEquals("DadSaga", SagaFilmScriptBuilder.fileName("   "))
        assertEquals("DadSaga", SagaFilmScriptBuilder.fileName("👨‍👩‍👧"))
        assertEquals("DadSaga", SagaFilmScriptBuilder.fileName("小明"))
        assertEquals("DadSaga", SagaFilmScriptBuilder.fileName("Ø ß"))
        // Only Α to ω are Greek letters here: ϴ, though its small letter is θ, and ϑ are not.
        assertEquals("DadSaga", SagaFilmScriptBuilder.fileName("ϴ ϑ"))
        // Beyond the first plane: neither is α nor "A", though each one's low half would read as one.
        assertEquals("DadSaga", SagaFilmScriptBuilder.fileName("\uD800\uDFB1"))
        assertEquals("DadSaga", SagaFilmScriptBuilder.fileName("\uD800\uDC41"))
        assertEquals("DadSaga-a-b", SagaFilmScriptBuilder.fileName("a\uD800b"))
    }

    @Test
    fun `given iOS's examples, when named, then each is named as iOS names it`() {
        val examples =
            listOf(
                "Νίκος" to "DadSaga-Nikos",
                "Άννα Μαρία" to "DadSaga-Anna-Maria",
                "Zoë" to "DadSaga-Zoe",
                "José" to "DadSaga-Jose",
                "Θοδωρής" to "DadSaga-Thodoris",
                "ΘΟΔΩΡΗΣ" to "DadSaga-ThODORIS",
                "Ψάρης" to "DadSaga-Psaris",
                "Ἀλέξανδρος" to "DadSaga-Alexandros",
                "Χλόη 👶" to "DadSaga-Chloi",
                "Άννα 2" to "DadSaga-Anna-2",
                "-Άννα-" to "DadSaga-Anna",
                "Άννα/Μαρία: η μικρή" to "DadSaga-Anna-Maria-i-mikri",
                "Łukasz" to "DadSaga-ukasz",
                "👶" to "DadSaga",
                "👨‍👩‍👧" to "DadSaga",
                "" to "DadSaga",
                "   " to "DadSaga",
                "Άννα ".repeat(60) to "DadSaga-Anna-Anna-Anna-Anna-Anna-Anna-Anna-Anna",
            )

        examples.forEach { (child, file) -> assertEquals(file, SagaFilmScriptBuilder.fileName(child), child) }
    }

    @Test
    fun `given any name, when named, then the file name is ASCII letters, digits and dashes only`() {
        val names = listOf("Νίκος", "Zoë", "👨‍👩‍👧", "", "Άννα\u200DΜαρία", "a/b:c\n", "Straße", "Łukasz")

        names.map(SagaFilmScriptBuilder::fileName).forEach { name ->
            assertTrue(name.matches(Regex("DadSaga(-[A-Za-z0-9]+)*")), name)
        }
    }

    @Test
    fun `given a long name, when named, then at most 40 of its characters are kept and no dash ends it`() {
        assertEquals("DadSaga-" + "a".repeat(40), SagaFilmScriptBuilder.fileName("ά".repeat(100)))
        assertEquals("DadSaga-" + "a".repeat(39), SagaFilmScriptBuilder.fileName("a".repeat(39) + " b"))
        assertEquals("DadSaga-" + "a".repeat(40), SagaFilmScriptBuilder.fileName("a".repeat(41)))
        assertEquals("DadSaga-" + "Th".repeat(20), SagaFilmScriptBuilder.fileName("Θ".repeat(30)))
        // A cut inside "th" keeps its first letter alone, as iOS's does.
        assertEquals("DadSaga-a" + "Th".repeat(19) + "T", SagaFilmScriptBuilder.fileName("a" + "Θ".repeat(30)))
    }
}

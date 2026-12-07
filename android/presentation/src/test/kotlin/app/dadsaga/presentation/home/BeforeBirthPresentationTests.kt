package app.dadsaga.presentation.home

import app.dadsaga.application.event
import app.dadsaga.application.testDad
import app.dadsaga.domain.Audience
import app.dadsaga.domain.BossFight
import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.FirstMoment
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Quest
import app.dadsaga.domain.Skill
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.map.WorldStatus
import app.dadsaga.presentation.map.map
import app.dadsaga.presentation.map.mapContent
import app.dadsaga.presentation.shared.CompanionStage
import app.dadsaga.presentation.shared.HomeChoice
import app.dadsaga.presentation.shared.SagaTexts
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import app.dadsaga.localization.LocalizedText as Text

/** Home before birth and for each family (ADR-0053), iOS's "Screens before birth and for each family", home's part. */
@OptIn(ExperimentalCoroutinesApi::class)
class BeforeBirthPresentationTests {
    private object Harbour {
        val text = LocalizedText(el = "x", en = "x")

        fun named(
            el: String,
            en: String,
        ) = LocalizedText(el = el, en = en)

        val catalog =
            ContentCatalog(
                worlds =
                    listOf(
                        World("w0", 0, named("Λιμάνι", "Harbour"), text, WorldSpan.BeforeBirth),
                        World("w1", 1, named("Βάλτος", "Swamp"), text, WorldSpan.Months(0, 8)),
                        World("w2", 2, named("Πεδιάδα", "Plains"), text, WorldSpan.Months(9, null)),
                    ),
                quests =
                    listOf(
                        Quest("q-w0-bag", "w0", named("Τσάντα", "Bag"), text, Skill.CARE, 20, 0),
                        Quest("q-w0-talk", "w0", text, text, Skill.CARE, 20, 0, onlyFor = setOf(Audience.PARTNER)),
                        Quest("q-w1-feed", "w1", text, text, Skill.CARE, 20, 0),
                        Quest("q-w1-date", "w1", text, text, Skill.CARE, 20, 0, onlyFor = setOf(Audience.PARTNER)),
                        Quest("q-w1-tummy", "w1", text, text, Skill.PLAY, 20, 0, isRetired = true),
                    ),
                bosses =
                    listOf(
                        boss("b-w0-birth", "w0"),
                        boss("b-w1-fever", "w1"),
                        boss("b-w1-double", "w1", badge = named("Διπλή βάρδια", "Double shift"), isEvergreen = true),
                        boss("b-w1-move", "w1", isSituational = true),
                    ),
                firsts =
                    listOf(
                        FirstMoment("f-found-out", 1, "💛", text, 30, null, isBeforeBirth = true),
                        FirstMoment("f-smile", 3, "😊", text, 30, null),
                    ),
                heroClasses = HomeStub.catalog.heroClasses,
            )

        fun boss(
            id: String,
            worldID: String,
            badge: LocalizedText = text,
            isEvergreen: Boolean = false,
            isSituational: Boolean = false,
        ) = BossFight(
            id = id,
            worldID = worldID,
            title = text,
            intro = text,
            guide = listOf(text),
            badge = badge,
            skill = Skill.CARE,
            xp = 100,
            minAgeMonths = 0,
            isSituational = isSituational,
            isEvergreen = isEvergreen,
        )

        val unborn = Child(name = "Μπέμπης", birthDay = null)
        val born = Child(name = "Νίκος", birthDay = HomeStub.todayDay.addingMonths(-2))
    }

    private fun profile(
        children: List<Child>,
        partner: Boolean = true,
    ) = PlayerProfile(id = testDad, children = children, heroClassID = "h-cool", hasPartner = partner)

    @Test
    fun `given a child not born yet, when home loads, then on the way, the mark, World 0 and the arrival line`() =
        runTest {
            val content = home(HomeStores(profile(listOf(Harbour.unborn)), Harbour.catalog).overview()).loaded
            val name = Text.Verbatim("Μπέμπης")

            assertEquals(Text.Joined(listOf(name, Strings.onTheWay)), content.companionLine)
            assertNull(content.heroTagline)
            assertEquals(CompanionStage.ON_THE_WAY, content.companions.first().stage)
            assertEquals(Strings.namedOnTheWay(name), content.companions.first().spokenName)
            assertEquals(Text.Bilingual("Λιμάνι", "Harbour"), content.worldTitle)
            assertEquals(Strings.unbornHint, content.arrivalLine)
            assertEquals(listOf("q-w0-bag", "q-w0-talk", "b-w0-birth"), content.cards.map { it.id })
            assertNull(content.emptyMessage)
            assertEquals(Strings.firstsEmptyUnborn, content.moments.emptyText)
        }

    @Test
    fun `given a born child, when home loads, then the tagline, no arrival line, no situational card`() =
        runTest {
            val content = home(HomeStores(profile(listOf(Harbour.born)), Harbour.catalog).overview()).loaded

            assertNull(content.arrivalLine)
            assertEquals(Text.Bilingual("x", "x"), content.heroTagline)
            assertEquals(listOf("q-w1-feed", "q-w1-date", "b-w1-fever", "b-w1-double"), content.cards.map { it.id })
            assertEquals(Strings.firstsEmpty, content.moments.emptyText)
        }

    @Test
    fun `given a dad without a partner, when home loads, then the partner cards are not there`() =
        runTest {
            val content =
                home(HomeStores(profile(listOf(Harbour.born), partner = false), Harbour.catalog).overview()).loaded

            assertEquals(listOf("q-w1-feed", "b-w1-fever", "b-w1-double"), content.cards.map { it.id })
        }

    @Test
    fun `given an evergreen boss beaten in its own world, when a later world shows, then it reads Defeated`() =
        runTest {
            val older = Child(name = "Ελένη", birthDay = HomeStub.todayDay.addingMonths(-10))
            val beaten =
                event(ProgressEvent.Kind.Boss("b-w1-double"), older.id, HomeStub.today.minus(Duration.ofDays(90)))

            val content = home(HomeStores(profile(listOf(older)), Harbour.catalog, listOf(beaten)).overview()).loaded

            assertEquals(Text.Bilingual("Πεδιάδα", "Plains"), content.worldTitle)
            assertEquals(
                Text.Joined(listOf(Strings.defeated, Text.Bilingual("Διπλή βάρδια", "Double shift"))),
                content.cards.first { it.id == "b-w1-double" }.doneLine,
            )
        }

    @Test
    fun situationalRow() =
        runTest {
            val stores = HomeStores(profile(listOf(Harbour.born)), Harbour.catalog)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            assertEquals(listOf("b-w1-move"), sut.loaded.situational.map { it.id })
            assertNull(
                sut.loaded.situational
                    .single()
                    .doneLine,
            )

            sut.selectCard("b-w1-move")
            assertNull((sut.sheet?.card as BossDetail).recorded)
            sut.defeatSelectedBoss()
            runCurrent()

            val there = Text.Joined(listOf(Strings.youWereThere, Text.Bilingual("x", "x")))
            assertEquals(
                there,
                sut.loaded.situational
                    .single()
                    .doneLine,
            )
            sut.selectCard("b-w1-move")
            assertEquals(there, (sut.sheet?.card as BossDetail).recorded)
        }

    @Test
    fun situationalRowStaysOpenThroughASave() =
        runTest {
            val stores = HomeStores(profile(listOf(Harbour.born, Harbour.unborn)), Harbour.catalog)
            val shown = MutableStateFlow(true)
            val sut = home(stores.overview(), shown, recording = ControlledRecording(stores))
            assertFalse(sut.loadedState.situationalOpen)

            sut.setSituationalOpen(true)
            sut.selectCard("b-w1-move")
            sut.defeatSelectedBoss()
            runCurrent()
            assertTrue(sut.loadedState.situationalOpen)

            // Coming back, and midnight, which reads as coming back does.
            sut.onForeground()
            runCurrent()
            assertTrue(sut.loadedState.situationalOpen)

            shown.value = false
            runCurrent()
            shown.value = true
            runCurrent()
            assertFalse(sut.loadedState.situationalOpen)

            sut.setSituationalOpen(true)
            sut.selectChild(Harbour.unborn.id)
            runCurrent()
            assertFalse(sut.loadedState.situationalOpen)
        }

    @Test
    fun `given a situational boss recorded, when home loads, then its card is folded, reading You were there`() =
        runTest {
            val stores = HomeStores(profile(listOf(Harbour.born)), Harbour.catalog)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))

            record(sut, "b-w1-move")

            val card = sut.loaded.situational.single()
            assertEquals(Text.Joined(listOf(Strings.youWereThere, Text.Bilingual("x", "x"))), card.doneLine)
            assertTrue(sut.loadedState.isFolded(card))
        }

    @Test
    fun `given the row and a card open, when a read brings another world, then the visit ends`() =
        runTest {
            var now = HomeStub.today
            val sut = home(HomeStores(profile(listOf(Harbour.born)), Harbour.catalog).overview(), now = { now })
            sut.setSituationalOpen(true)
            sut.openDoneCard("q-w1-feed")

            // Midnight, eight months on: the child is ten months old, in the Plains.
            now = now.plus(Duration.ofDays(EIGHT_MONTHS_IN_DAYS))
            sut.onForeground()
            runCurrent()

            assertEquals(Text.Bilingual("Πεδιάδα", "Plains"), sut.loaded.worldTitle)
            assertFalse(sut.loadedState.situationalOpen)
            assertTrue(sut.loadedState.openedDoneCards.isEmpty())
        }

    private companion object {
        const val EIGHT_MONTHS_IN_DAYS = 250L
    }

    @Test
    fun `given a child not born yet, when opening the map, then World 0 is current and the rest ahead, ideal starts`() =
        runTest {
            val map = map(HomeStores(profile(listOf(Harbour.unborn)), Harbour.catalog).overview()).mapContent

            assertEquals(Text.Joined(listOf(Text.Verbatim("Μπέμπης"), Strings.onTheWay)), map.subtitle)
            assertEquals(listOf(WorldStatus.CURRENT, WorldStatus.AHEAD, WorldStatus.AHEAD), map.stops.map { it.status })
            assertEquals(
                listOf(Strings.beforeBirth, Strings.monthsRange(0, 8), Strings.fromYears(Text.Verbatim("0½"))),
                map.stops.map { it.ageRange },
            )
            assertEquals(
                listOf(null, Strings.ideallyAfterTheBirth, Strings.ideallyFromMonths(9)),
                map.stops.map { it.idealLine },
            )
            assertEquals(listOf(null, null), map.stops.drop(1).map { it.progress })
        }

    @Test
    fun `given a card of World 1 done before the birth, on the map, then its progress follows the ideal line`() =
        runTest {
            val done = HomeStub.entry(ProgressEvent.Kind.Quest("q-w1-feed"), Harbour.unborn)
            val stores = HomeStores(profile(listOf(Harbour.unborn)), Harbour.catalog, listOf(done))

            val swamp = map(stores.overview()).mapContent.stops[1]

            assertEquals(WorldStatus.AHEAD, swamp.status)
            assertEquals(Strings.ideallyAfterTheBirth, swamp.idealLine)
            assertEquals(SagaTexts.worldProgress(1, 0), swamp.progress)
        }

    @Test
    fun `given a child not born yet, when the dad opens World 1 from the map, then all its cards are offered`() =
        runTest {
            val overview = HomeStores(profile(listOf(Harbour.unborn)), Harbour.catalog).overview()
            val choice = HomeChoice()
            val homeShown = MutableStateFlow(false)
            val sut = home(overview, homeShown, choice = choice)
            map(overview, choice).choose("w1")

            homeShown.value = true
            runCurrent()

            val content = sut.loaded
            assertEquals(Text.Bilingual("Βάλτος", "Swamp"), content.worldTitle)
            assertEquals(Strings.ideallyAfterTheBirth, content.idealLine)
            assertTrue(content.showsAnotherWorld)
            assertFalse(content.cards.isEmpty())
        }

    @Test
    fun `given a born child, when opening the map, then World 0 is a visited world that counts what was done in it`() =
        runTest {
            val done = HomeStub.entry(ProgressEvent.Kind.Quest("q-w0-bag"), Harbour.born)
            val stores = HomeStores(profile(listOf(Harbour.born)), Harbour.catalog, listOf(done))

            val map = map(stores.overview()).mapContent

            assertEquals(
                listOf(WorldStatus.VISITED, WorldStatus.CURRENT, WorldStatus.AHEAD),
                map.stops.map { it.status },
            )
            assertEquals(SagaTexts.worldProgress(1, 0), map.stops[0].progress)
            assertEquals(listOf(null, null, Strings.ideallyFromMonths(9)), map.stops.map { it.idealLine })
        }
}

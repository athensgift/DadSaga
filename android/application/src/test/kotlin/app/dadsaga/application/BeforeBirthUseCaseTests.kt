package app.dadsaga.application

import app.dadsaga.domain.Audience
import app.dadsaga.domain.BossFight
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildAge
import app.dadsaga.domain.ChildEdit
import app.dadsaga.domain.ChildField
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.domain.Quest
import app.dadsaga.domain.Skill
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

/**
 * The Swift core's `BeforeBirthUseCaseTests`, home's three: a child not born yet, a dad without a partner and the
 * bosses for when life changes (ADR-0053). And the family update; the weekly quest's comes with 3.1a.
 */
class BeforeBirthUseCaseTests {
    private val text = Stub.text
    private val catalog =
        ContentCatalog(
            worlds =
                listOf(
                    World("w0", 0, text, text, WorldSpan.BeforeBirth),
                    World("w1", 1, text, text, WorldSpan.Months(min = 0, max = null)),
                ),
            quests =
                listOf(
                    Quest("q-w0-bag", "w0", text, text, Skill.CARE, xp = 20, minAgeMonths = 0),
                    Quest(
                        "q-w0-talk",
                        "w0",
                        text,
                        text,
                        Skill.CARE,
                        xp = 20,
                        minAgeMonths = 0,
                        onlyFor = setOf(Audience.PARTNER),
                    ),
                    Quest("q-w1-feed", "w1", text, text, Skill.CARE, xp = 20, minAgeMonths = 0),
                    Quest(
                        "q-w1-date",
                        "w1",
                        text,
                        text,
                        Skill.CARE,
                        xp = 20,
                        minAgeMonths = 0,
                        onlyFor = setOf(Audience.PARTNER),
                    ),
                    Quest("q-w1-tummy", "w1", text, text, Skill.PLAY, xp = 20, minAgeMonths = 0, isRetired = true),
                ),
            bosses =
                listOf(
                    boss("b-w0-birth", "w0", Skill.CARE),
                    boss("b-w1-fever", "w1", Skill.CARE),
                    boss("b-w1-move", "w1", Skill.RESILIENCE, isSituational = true),
                ),
            firsts = emptyList(),
        )

    private fun boss(
        id: String,
        worldID: String,
        skill: Skill,
        isSituational: Boolean = false,
    ) = BossFight(
        id,
        worldID,
        text,
        text,
        emptyList(),
        text,
        skill,
        xp = 100,
        minAgeMonths = 0,
        isSituational = isSituational,
    )

    private val today = Instant.ofEpochSecond(1_795_000_000)
    private val profiles = SpyProfileRepository()
    private val home =
        DefaultGetHomeOverviewUseCase(
            StubContentRepository(catalog),
            profiles,
            SpyProgressRepository(),
            SpyOutfitRepository(),
            InMemoryStanding(),
            FakeSagaOffers(),
            timeZone = { ZoneOffset.UTC },
        )
    private val born =
        Child(name = "Νίκος", birthDay = CalendarDay.of(today.minus(Duration.ofDays(30)), ZoneOffset.UTC))

    @Test
    fun `Given a child not born yet, when reading home, then World 0 and its cards show, and no situational row`() =
        runTest {
            profiles.seed(profile(listOf(Child(name = "Μπέμπης", birthDay = null))))

            val overview = checkNotNull(home.execute(null, null, today))

            assertEquals(ChildAge.BeforeBirth, overview.adventure.age)
            assertEquals("w0", overview.shownWorld?.id)
            assertEquals(listOf("q-w0-bag", "q-w0-talk"), overview.quests.map { it.id })
            assertEquals(listOf("b-w0-birth"), overview.bosses.map { it.id })
            assertTrue(overview.situationalBosses.isEmpty())
        }

    @Test
    fun `Given no partner, when reading home, then the partner cards are gone and the retired card never shows`() =
        runTest {
            profiles.seed(profile(listOf(born)).copy(hasPartner = false))

            val overview = checkNotNull(home.execute(null, null, today))
            val harbour = checkNotNull(home.execute(null, "w0", today))

            assertEquals(listOf("q-w1-feed"), overview.quests.map { it.id })
            assertEquals(listOf("q-w0-bag"), harbour.quests.map { it.id })
            assertFalse(overview.family.hasPartner)
        }

    @Test
    fun `Given a situational boss, when reading home, then it is apart from the other bosses`() =
        runTest {
            profiles.seed(profile(listOf(born)))

            val overview = checkNotNull(home.execute(null, null, today))

            assertEquals(listOf("b-w1-fever"), overview.bosses.map { it.id })
            assertEquals(listOf("b-w1-move"), overview.situationalBosses.map { it.id })
        }

    @Test
    fun `Given a child on the way, when saving a birth day and no partner, then the child is born, the answer kept`() =
        runTest {
            val coming = Child(name = "Μπέμπης", birthDay = null)
            profiles.seed(profile(listOf(coming)).copy(heroClassID = "h"))
            val born = coming.copy(birthDay = CalendarDay.of(today, ZoneOffset.UTC))

            DefaultUpdateFamilyUseCase(profiles, NoReminders()) { ZoneOffset.UTC }
                .execute(
                    FamilyEdit(changed = listOf(ChildEdit(born, setOf(ChildField.BIRTH_DAY))), hasPartner = false),
                    today,
                )

            val profile = checkNotNull(profiles.fetchProfile())
            assertEquals(listOf(coming.id), profile.children.map { it.id })
            assertEquals(CalendarDay.of(today, ZoneOffset.UTC), profile.children.first().birthDay)
            assertFalse(profile.hasPartner)
        }
}

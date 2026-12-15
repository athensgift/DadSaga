package app.dadsaga.application

import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.DadTitle
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.domain.GearItem
import app.dadsaga.domain.HeroClass
import app.dadsaga.domain.HeroEdit
import app.dadsaga.domain.LookOption
import app.dadsaga.domain.LookPart
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProfileValidationError
import app.dadsaga.domain.ProfileValidationException
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Quest
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkinTone
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import java.time.ZoneOffset

/** The Swift core's `EditProfileUseCaseTests` (in `SettingsUseCaseTests`): the hero page and "My family". */
class EditProfileUseCaseTests {
    private val today = Instant.ofEpochSecond(1_000_000)
    private val anna = Child(name = "Άννα", birthDay = CalendarDay.of(Instant.ofEpochSecond(500_000), ZoneOffset.UTC))
    private val nikos = Child(name = "Νίκος", birthDay = CalendarDay.of(Instant.ofEpochSecond(600_000), ZoneOffset.UTC))
    private val text = Stub.text
    private val content =
        StubContentRepository(
            ContentCatalog(
                worlds = emptyList(),
                quests = listOf(Quest("q1", "w1", text, text, Skill.CARE, xp = 20, minAgeMonths = 0)),
                bosses = emptyList(),
                firsts = emptyList(),
                heroClasses =
                    listOf(
                        HeroClass("h1", order = 1, title = text, tagline = text, look = "hero"),
                        HeroClass("h2", order = 2, title = text, tagline = text, look = "chef"),
                    ),
                gear = listOf(GearItem("cloth", Skill.CARE, look = "burpCloth", title = text)),
                titles =
                    listOf(
                        DadTitle("t0", order = 0, minCards = 0, minXP = 0, name = text),
                        DadTitle("t1", order = 1, minCards = 1, minXP = 20, gearIDs = listOf("cloth"), name = text),
                    ),
                lookOptions = listOf(LookOption(LookPart.Dad(DadAppearance.Part.BEARD), "none", text)),
            ),
        )
    private val shavedNoBeard =
        DadAppearance(
            DadAppearance.Hair.SHAVED,
            DadAppearance.HairColor.GREY,
            DadAppearance.Beard.NONE,
            DadAppearance.Glasses.ROUND_UNDER_HEROS,
        )

    /** Every hero field, as the hero page sends when the dad changes all of them. */
    private fun everything(
        heroID: String,
        tone: SkinTone,
        look: DadAppearance,
    ) = HeroEdit(heroID, tone, look.hair, look.hairColor, look.beard, look.glasses)

    private fun lookOnly(look: DadAppearance) =
        HeroEdit(hair = look.hair, hairColor = look.hairColor, beard = look.beard, glasses = look.glasses)

    /** Built with the constructor, so the look is the standard one for the light tone. */
    private fun stored(profiles: SpyProfileRepository): PlayerProfile {
        val profile = PlayerProfile(testDad, listOf(anna, nikos), "h1", dadSkinTone = SkinTone.LIGHT)
        profiles.seed(profile)
        return profile
    }

    private fun hero(
        profiles: ProfileRepository,
        content: ContentRepository = this.content,
    ) = DefaultUpdateHeroUseCase(content, profiles)

    private fun family(profiles: ProfileRepository) =
        DefaultUpdateFamilyUseCase(profiles, NoReminders()) { ZoneOffset.UTC }

    @Test
    fun `Given a family of two, when changing the hero, tone and look, then all three are stored, the children stay`() =
        runTest {
            val profiles = SpyProfileRepository()
            stored(profiles)

            hero(profiles).execute(everything("h2", SkinTone.DARK, shavedNoBeard))

            val profile = checkNotNull(profiles.fetchProfile())
            assertEquals("h2", profile.heroClassID)
            assertEquals(SkinTone.DARK, profile.dadSkinTone)
            assertEquals(shavedNoBeard, profile.dadAppearance)
            assertEquals(listOf(anna.id, nikos.id), profile.children.map { it.id })
        }

    @Test
    fun `Given an unknown hero class, when changing the hero, then it throws and the profile is unchanged`() =
        runTest {
            val profiles = SpyProfileRepository()
            val before = stored(profiles)

            val thrown =
                assertThrows<ProfileValidationException> {
                    hero(profiles).execute(everything("nope", SkinTone.DARK, shavedNoBeard))
                }

            assertEquals(ProfileValidationError.UnknownHeroClass("nope"), thrown.error)
            assertEquals(before, profiles.fetchProfile())
        }

    @Test
    fun `Given the hero h1 with a light tone and a look, when a child is removed, then hero, tone and look are kept`() =
        runTest {
            val profiles = SpyProfileRepository()
            stored(profiles)
            hero(profiles).execute(lookOnly(shavedNoBeard))

            family(profiles).execute(FamilyEdit(removedIDs = setOf(nikos.id)), today)

            val expected =
                PlayerProfile(
                    testDad,
                    listOf(anna),
                    "h1",
                    dadSkinTone = SkinTone.LIGHT,
                    dadAppearance = shavedNoBeard,
                    removedChildren = listOf(nikos),
                )
            assertEquals(expected, profiles.fetchProfile())
        }

    @Test
    fun `Given no profile, when editing either part, then it throws noProfile`() =
        runTest {
            val profiles = SpyProfileRepository()

            val heroEdit =
                assertThrows<ProfileEditException> {
                    hero(
                        profiles,
                    ).execute(HeroEdit(beard = DadAppearance.Beard.FULL))
                }
            val familyEdit =
                assertThrows<ProfileEditException> {
                    family(profiles).execute(FamilyEdit(removedIDs = setOf(anna.id)), today)
                }

            assertEquals(ProfileEditError.NoProfile, heroEdit.error)
            assertEquals(ProfileEditError.NoProfile, familyEdit.error)
        }

    @Test
    fun `Given earned gear and a chosen outfit, when changing the hero and look, then wardrobe and XP stay the same`() =
        runTest {
            val profiles = SpyProfileRepository()
            stored(profiles)
            val progress = SpyProgressRepository()
            progress.add(event(ProgressEvent.Kind.Quest("q1"), anna.id, today))
            val outfit = SpyOutfitRepository()
            outfit.setChoice(OutfitChoice.Item("cloth"), Skill.CARE)
            val wardrobe = DefaultGetWardrobeUseCase(content, profiles, progress, outfit, InMemoryStanding())
            val before = wardrobe.execute()

            hero(profiles).execute(everything("h2", SkinTone.DARK, shavedNoBeard))

            val after = wardrobe.execute()
            assertEquals(before.outfit, after.outfit)
            assertEquals(listOf("cloth"), after.equipped.map { it.id })
            assertEquals(before.equipped, after.equipped)
            assertEquals(1, progress.fetchEvents().size)
        }

    @Test
    fun `Given a stored hero the content no longer has, when the family is saved, then it saves and keeps that hero`() =
        runTest {
            val profiles = SpyProfileRepository()
            profiles.seed(PlayerProfile(testDad, listOf(anna, nikos), "gone", dadSkinTone = SkinTone.LIGHT))

            family(profiles).execute(FamilyEdit(removedIDs = setOf(nikos.id)), today)

            val profile = checkNotNull(profiles.fetchProfile())
            assertEquals(listOf(anna.id), profile.children.map { it.id })
            assertEquals("gone", profile.heroClassID)
        }

    @Test
    fun `Given a stored hero the content lacks, when the hero page changes the look, then it saves, the hero stays`() =
        runTest {
            val profiles = SpyProfileRepository()
            profiles.seed(PlayerProfile(testDad, listOf(anna), "gone", dadSkinTone = SkinTone.LIGHT))

            val choice = checkNotNull(DefaultGetHeroChoiceUseCase(content, profiles).execute())
            assertEquals("h1", choice.heroClassID)
            hero(profiles).execute(lookOnly(shavedNoBeard))

            val profile = checkNotNull(profiles.fetchProfile())
            // A newer version may know it again (ADR-0065 §1): it changes only when the dad picks another hero.
            assertEquals("gone", profile.heroClassID)
            assertEquals(shavedNoBeard, profile.dadAppearance)
        }

    @Test
    fun `Given content that fails to load, when only the beard changes, then it saves without asking the content`() =
        runTest {
            val profiles = SpyProfileRepository()
            stored(profiles)

            hero(profiles, StubContentRepository(Result.failure(StubError())))
                .execute(HeroEdit(beard = DadAppearance.Beard.FULL))

            val profile = checkNotNull(profiles.fetchProfile())
            assertEquals(DadAppearance.Beard.FULL, profile.dadAppearance.beard)
            assertEquals("h1", profile.heroClassID)
        }

    @Test
    fun `Given a hero stored before it was renamed, when the hero page opens, then the renamed hero is selected`() =
        runTest {
            val renamed =
                StubContentRepository(
                    ContentCatalog(
                        worlds = emptyList(),
                        quests = emptyList(),
                        bosses = emptyList(),
                        firsts = emptyList(),
                        heroClasses =
                            listOf(
                                HeroClass("h1", order = 1, title = text, tagline = text, look = "hero"),
                                HeroClass("h2", 2, text, text, look = "chef", formerIDs = listOf("h-old")),
                            ),
                    ),
                )
            val profiles = SpyProfileRepository()
            profiles.seed(profile(listOf(anna)).copy(heroClassID = "h-old"))

            val choice = checkNotNull(DefaultGetHeroChoiceUseCase(renamed, profiles).execute())

            assertEquals("h2", choice.heroClassID)
        }

    @Test
    fun `Given a stored profile, when reading the hero choice, then it has the classes, id, tone and look`() =
        runTest {
            val profiles = SpyProfileRepository()
            stored(profiles)
            val sut = DefaultGetHeroChoiceUseCase(content, profiles)

            val choice = checkNotNull(sut.execute())
            assertEquals(listOf("h1", "h2"), choice.heroClasses.map { it.id })
            assertEquals("h1", choice.heroClassID)
            assertEquals(SkinTone.LIGHT, choice.skinTone)
            assertEquals(DadAppearance.standard(SkinTone.LIGHT), choice.appearance)
            assertEquals(listOf("none"), choice.lookOptions.map { it.id })
            assertNull(DefaultGetHeroChoiceUseCase(content, SpyProfileRepository()).execute())
        }

    /** Kotlin only: the profile is read first, as Swift's `guard` returns before awaiting the catalog. */
    @Test
    fun `Given no profile and unreadable content, when reading the hero choice, then there is none, not an error`() =
        runTest {
            val unreadable = StubContentRepository(Result.failure(StubError()))

            assertNull(DefaultGetHeroChoiceUseCase(unreadable, SpyProfileRepository()).execute())
        }
}

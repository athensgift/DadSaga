package app.dadsaga.application

import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildLook
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.domain.HeroClass
import app.dadsaga.domain.HeroEdit
import app.dadsaga.domain.LookOption
import app.dadsaga.domain.LookPart
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProfileValidationError
import app.dadsaga.domain.ProfileValidationException
import app.dadsaga.domain.SkinTone
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/** The Swift core's `ProfileUseCaseTests`: onboarding's save, the read, and the edits a big family needs. */
class ProfileUseCaseTests {
    private val today = Instant.ofEpochSecond(1_000_000)
    private val content =
        StubContentRepository(
            ContentCatalog(
                worlds = emptyList(),
                quests = emptyList(),
                bosses = emptyList(),
                firsts = emptyList(),
                heroClasses = listOf(HeroClass("h1", order = 1, title = Stub.text, tagline = Stub.text, look = "hero")),
            ),
        )

    private fun save(repository: ProfileRepository) = DefaultSaveProfileUseCase(content, repository) { ZoneOffset.UTC }

    private fun family(repository: ProfileRepository) =
        DefaultUpdateFamilyUseCase(repository, NoReminders()) {
            ZoneOffset.UTC
        }

    @Test
    fun `Given no stored profile, when getting it, then nil is returned`() =
        runTest {
            assertNull(DefaultGetProfileUseCase(SpyProfileRepository()).execute())
        }

    @Test
    fun `Given a valid profile, when saving, then the trimmed profile is stored and can be read back`() =
        runTest {
            val repository = SpyProfileRepository()
            val child = Child(name = " Νίκος ", birthDay = CalendarDay.of(today, ZoneOffset.UTC))

            save(repository).execute(profile(listOf(child)), today)

            val stored = DefaultGetProfileUseCase(repository).execute()
            assertEquals(profile(listOf(child.copy(name = "Νίκος"))), stored)
        }

    @Test
    fun `Given an unknown hero class, when saving, then it throws and nothing is stored`() =
        runTest {
            val repository = SpyProfileRepository()
            val child = Child(name = "Νίκος", birthDay = CalendarDay.of(today, ZoneOffset.UTC))
            val profile = profile(listOf(child)).copy(heroClassID = "nope")

            val thrown = assertThrows<ProfileValidationException> { save(repository).execute(profile, today) }

            assertEquals(ProfileValidationError.UnknownHeroClass("nope"), thrown.error)
            assertNull(repository.fetchProfile())
        }

    @Test
    fun `Given five children from a copy, when the hero and the family are edited, then both save and the id stays`() =
        runTest {
            val repository = SpyProfileRepository()
            val id = UUID.randomUUID()
            val five = (1..5).map { Child(name = "Παιδί $it", birthDay = null) }
            repository.seed(PlayerProfile(id = id, children = five, heroClassID = "h1"))

            DefaultUpdateHeroUseCase(content, repository).execute(HeroEdit(dadSkinTone = SkinTone.DARK))
            family(repository).execute(FamilyEdit(removedIDs = setOf(five[4].id), hasPartner = false), today)

            val stored = checkNotNull(repository.fetchProfile())
            assertEquals(id, stored.id)
            assertEquals(five.dropLast(1), stored.children)
            assertEquals(SkinTone.DARK, stored.dadSkinTone)
            assertFalse(stored.hasPartner)
            val again =
                assertThrows<ProfileValidationException> {
                    family(repository).execute(FamilyEdit(added = listOf(five[4])), today)
                }
            assertEquals(ProfileValidationError.TooManyChildren, again.error)
            val sixth =
                assertThrows<ProfileValidationException> {
                    family(repository).execute(FamilyEdit(added = listOf(Child(name = "Έκτο", birthDay = null))), today)
                }
            assertEquals(ProfileValidationError.TooManyChildren, sixth.error)
            assertEquals(five.dropLast(1), repository.fetchProfile()?.children)
        }

    @Test
    fun `Given a stored family, when an empty edit saves, then nothing reaches the store`() =
        runTest {
            val repository = SpyProfileRepository()
            repository.seed(profile(listOf(Child(name = "Λένα", birthDay = null))))

            family(repository).execute(FamilyEdit(), today)
            DefaultUpdateHeroUseCase(content, repository).execute(HeroEdit())

            assertEquals(0, repository.editCount)
        }

    @Test
    fun `Given a family of one, when an edit removes that child, then noChildren is thrown and the child stays`() =
        runTest {
            val repository = SpyProfileRepository()
            val lena = Child(name = "Λένα", birthDay = null)
            repository.seed(profile(listOf(lena)))

            val thrown =
                assertThrows<ProfileValidationException> {
                    family(repository).execute(FamilyEdit(removedIDs = setOf(lena.id)), today)
                }

            assertEquals(ProfileValidationError.NoChildren, thrown.error)
            assertEquals(listOf(lena), repository.fetchProfile()?.children)
        }

    @Test
    fun `Given a stored family, when read, then it has the profile and the child's options, not the dad's`() =
        runTest {
            val dads = LookOption(LookPart.Dad(DadAppearance.Part.HAIR), "short", Stub.text)
            val childs =
                listOf(
                    LookOption(LookPart.Child(ChildLook.Part.GLASSES), "round", Stub.text),
                    LookOption(LookPart.Child(ChildLook.Part.HAIR), "curly", Stub.text),
                )
            val content =
                StubContentRepository(
                    ContentCatalog(
                        worlds = emptyList(),
                        quests = emptyList(),
                        bosses = emptyList(),
                        firsts = emptyList(),
                        lookOptions = listOf(dads) + childs,
                    ),
                )
            val repository = SpyProfileRepository()
            val sut = DefaultGetFamilyUseCase(content, repository)
            assertNull(sut.execute())
            val stored = profile(listOf(Child(name = "Νίκος", birthDay = null)))
            repository.seed(stored)

            assertEquals(FamilyOverview(stored, childs), sut.execute())
        }

    @Test
    fun `Given a stored family and unreadable content, when reading it, then it fails, not a family with no looks`() =
        runTest {
            val repository = SpyProfileRepository()
            repository.seed(profile(listOf(Child(name = "Νίκος", birthDay = null))))
            val sut = DefaultGetFamilyUseCase(StubContentRepository(Result.failure(StubError())), repository)

            assertThrows<StubError> { sut.execute() }
        }

    /** Kotlin only: the profile is read before the empty edit returns, as the Swift core's `guard` comes first. */
    @Test
    fun `Given no profile, when an empty family edit saves, then it throws noProfile`() =
        runTest {
            val thrown =
                assertThrows<ProfileEditException> { family(SpyProfileRepository()).execute(FamilyEdit(), today) }

            assertEquals(ProfileEditError.NoProfile, thrown.error)
        }
}

package app.dadsaga.application

import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.domain.HeroEdit
import app.dadsaga.domain.ProfileRules
import java.time.Instant
import java.time.ZoneId

/** Why an edit of the profile is refused (the Swift core's `ProfileEditError`). */
sealed interface ProfileEditError {
    /** There is nothing to edit before onboarding. */
    data object NoProfile : ProfileEditError

    /** Onboarding over a stored player: there is one per phone (ADR-0065 §5). */
    data object ProfileExists : ProfileEditError

    /**
     * No child removed from the family has this id: bringing back and deleting for good act on a removed child only
     * (ADR-0065 §4).
     */
    data object NotRemoved : ProfileEditError
}

/** What a use case or a store throws for a [ProfileEditError]: the error as a value that compares. */
class ProfileEditException(
    val error: ProfileEditError,
) : Exception(error.toString())

/**
 * Changes what the dad changed of his hero, skin tone and look, and nothing else. Progress and wardrobe are untouched:
 * a class is only an identity and a look (ADR-0008, ADR-0030, ADR-0044).
 */
fun interface UpdateHeroUseCase {
    suspend fun execute(edit: HeroEdit)
}

/** Changes what the dad changed of the children and the partner answer, and keeps the dad's hero. */
fun interface UpdateFamilyUseCase {
    suspend fun execute(
        edit: FamilyEdit,
        date: Instant,
    )
}

class DefaultUpdateHeroUseCase(
    private val contentRepository: ContentRepository,
    private val profileRepository: ProfileRepository,
) : UpdateHeroUseCase {
    /**
     * A hero the edit names must be one the content has now: the page only offers those. An edit that names no hero
     * keeps the stored one, even one the content no longer has (ADR-0065 §1).
     */
    override suspend fun execute(edit: HeroEdit) {
        if (edit.isEmpty) return
        if (edit.heroClassID != null) {
            ProfileRules.validated(edit, contentRepository.fetchCatalog().heroClasses)
        }
        profileRepository.save(edit)
    }
}

/**
 * Keeps the stored hero as it is, even one the content no longer has: editing the family never asks for a hero
 * (ADR-0048 §5). A removal renews the weekly reminder, so no note names the child.
 *
 * @param timeZone read on every edit, so a zone changed while the app runs is the one the day is in.
 */
class DefaultUpdateFamilyUseCase(
    private val profileRepository: ProfileRepository,
    private val renewReminders: RenewWeeklyRemindersUseCase,
    private val timeZone: () -> ZoneId = ZoneId::systemDefault,
) : UpdateFamilyUseCase {
    /**
     * Checked against the family as it stands; an empty edit saves nothing. Removing a child leaves no note naming
     * them.
     */
    override suspend fun execute(
        edit: FamilyEdit,
        date: Instant,
    ) {
        val profile = profileRepository.fetchProfile() ?: throw ProfileEditException(ProfileEditError.NoProfile)
        if (edit.isEmpty) return
        val valid = ProfileRules.validated(edit, profile.children, CalendarDay.of(date, timeZone()))
        profileRepository.save(valid)
        if (valid.removedIDs.isNotEmpty()) renewReminders.execute(date)
    }
}

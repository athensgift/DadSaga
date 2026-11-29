package app.dadsaga.application

import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProfileRules
import java.time.Instant
import java.time.ZoneId

/** Onboarding: validates the profile against the profile rules and the known hero classes, then creates it. */
fun interface SaveProfileUseCase {
    suspend fun execute(
        profile: PlayerProfile,
        date: Instant,
    )
}

/** @param timeZone read on every save, so a zone changed while the app runs is the one the day is in. */
class DefaultSaveProfileUseCase(
    private val contentRepository: ContentRepository,
    private val profileRepository: ProfileRepository,
    private val timeZone: () -> ZoneId = ZoneId::systemDefault,
) : SaveProfileUseCase {
    /** Creates the validated profile, its names trimmed, never the one given. */
    override suspend fun execute(
        profile: PlayerProfile,
        date: Instant,
    ) {
        val catalog = contentRepository.fetchCatalog()
        val valid = ProfileRules.validated(profile, CalendarDay.of(date, timeZone()), catalog.heroClasses)
        profileRepository.create(valid)
    }
}

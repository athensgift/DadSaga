package app.dadsaga.application

import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadProgress
import app.dadsaga.domain.DadStanding
import app.dadsaga.domain.DadTitle
import app.dadsaga.domain.FamilyMoments
import app.dadsaga.domain.FirstMoment
import app.dadsaga.domain.GearItem
import app.dadsaga.domain.GearRules
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.SagaCast
import app.dadsaga.domain.SagaOccasions
import app.dadsaga.domain.SagaPeriod
import app.dadsaga.domain.SagaStoryboard
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/**
 * Everything a saga film shows for one child and one period (ADR-0036): its scenes, and the hero and the child as they
 * were when the period ended. The film sheet's one query (ADR-0028).
 */
data class SagaFilm(
    val profile: PlayerProfile,
    /** The child the film is about. */
    val child: Child,
    val catalog: ContentCatalog,
    val storyboard: SagaStoryboard,
    /** The periods the dad can choose instead, in order: only those with something in them, and everything. */
    val availablePeriods: List<SagaPeriod>,
    /** Bosses beaten with any child before the storyboard's `asOf`, as home counts the hero's medals. */
    val medalCount: Int,
    /** This child's firsts captured before the storyboard's `asOf`, in content order: what the child is drawn doing. */
    val childFirsts: List<FirstMoment>,
    /** What the hero wore then: the gear he had by then, chosen with today's wardrobe. */
    val equippedGear: List<GearItem>,
    /** The dad's title then, for the credits (ADR-0055 §9). Today's for a film that runs to today. */
    val title: DadTitle?,
    /** Every bundled track, in order: the choices (ADR-0046 §2). */
    val soundtracks: List<Soundtrack>,
    /** The remembered one, or the first when none was chosen or it is no longer bundled (ADR-0046 §4). */
    val soundtrack: Soundtrack,
    /** Whether the film shows its dates: the switch on the film sheet, remembered (ADR-0041 §5). */
    val showsDates: Boolean,
) {
    val period: SagaPeriod get() = storyboard.period
}

/** Why a film can't be read (the Swift core's `SagaFilmError`). */
sealed interface SagaFilmError {
    /** No music is bundled: the app is broken, not the saga. */
    data object NoSoundtrack : SagaFilmError
}

/** What [GetSagaFilmUseCase] throws for a [SagaFilmError]: the error as a value that compares. */
class SagaFilmException(
    val error: SagaFilmError,
) : Exception(error.toString())

fun interface GetSagaFilmUseCase {
    /**
     * [childID] falls back to the first child when it is `null` or no longer in the family. [period] falls back to
     * today's occasion (a birthday or a new world, answered or not), else to everything; a period that hasn't started
     * also means everything. `null` while there is no family.
     */
    suspend fun execute(
        childID: UUID?,
        period: SagaPeriod?,
        date: Instant,
    ): SagaFilm?
}

/**
 * Reads once, one read after another in the order the Swift core awaits them: the profile first, so with no family
 * nothing else is read (ADR-0087 §7).
 *
 * @param timeZone read on every call, so a zone changed while the app runs is the one the film's days are in.
 */
@Suppress("LongParameterList") // The Swift core's initializer.
class DefaultGetSagaFilmUseCase(
    private val contentRepository: ContentRepository,
    private val profileRepository: ProfileRepository,
    private val progressRepository: ProgressRepository,
    private val outfitRepository: OutfitRepository,
    private val standingRepository: StandingRepository,
    private val soundtrackRepository: SoundtrackRepository,
    private val choicesRepository: SagaFilmChoicesRepository,
    private val timeZone: () -> ZoneId = ZoneId::systemDefault,
) : GetSagaFilmUseCase {
    override suspend fun execute(
        childID: UUID?,
        period: SagaPeriod?,
        date: Instant,
    ): SagaFilm? {
        val profile = profileRepository.fetchProfile()
        val child = profile?.child(childID) ?: return null
        val soundtracks = soundtrackRepository.fetchSoundtracks()
        val first = soundtracks.firstOrNull() ?: throw SagaFilmException(SagaFilmError.NoSoundtrack)
        val chosenID = choicesRepository.soundtrackID()
        val catalog = contentRepository.fetchCatalog()
        val events = progressRepository.fetchEvents()
        val zone = timeZone()

        val chosen =
            period
                ?: SagaOccasions.latest(child, events, catalog, date, zone)?.period
                ?: SagaPeriod.Everything
        val storyboard =
            checkNotNull(
                listOf(chosen, SagaPeriod.Everything).firstNotNullOfOrNull {
                    SagaStoryboard.make(events, SagaCast(profile, child), it, catalog, date, zone)
                },
            ) { "Everything always has an interval" }
        val before = events.filter { it.date < storyboard.asOf }
        // The hero, his title, gear and medals are the dad's own; the child's firsts are the family's (ADR-0065 §3).
        val progress = DadProgress.of(profile, before, catalog)
        val firsts = FamilyMoments(before, catalog).capturedFirstIDs(child.id)
        val kept = standingRepository.fetchKept()
        // A film that runs to today shows the dad as home does, so it never shows a lower title (ADR-0055 §9).
        val standing =
            if (storyboard.asOf >= date) {
                DadStanding.of(DadProgress.of(profile, events, catalog), catalog, kept)
            } else {
                DadStanding.asOf(progress, catalog)
            }
        return SagaFilm(
            profile = profile,
            child = child,
            catalog = catalog,
            storyboard = storyboard,
            availablePeriods = SagaPeriod.available(child, events, catalog, date, zone),
            medalCount = progress.allDefeatedBossIDs.size,
            childFirsts = catalog.firsts.filter { it.id in firsts },
            equippedGear = GearRules.equipped(standing.gear, outfitRepository.fetchOutfit()),
            title = standing.title,
            soundtracks = soundtracks,
            soundtrack = soundtracks.firstOrNull { it.id == chosenID } ?: first,
            showsDates = choicesRepository.showsDates(),
        )
    }
}

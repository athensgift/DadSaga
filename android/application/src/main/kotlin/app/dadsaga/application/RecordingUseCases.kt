package app.dadsaga.application

import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.UnlockRules
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/**
 * Records that the dad did a quest in real life, with one of his children, and anything he wrote or photographed.
 * Quests are repeatable and always give their XP. [date] is the day it happened: any day up to [now], from the child's
 * birth day for a card after the birth (`EntryDating`).
 */
fun interface CompleteQuestUseCase {
    suspend fun execute(
        questID: String,
        childID: UUID,
        date: Instant,
        journal: JournalInput,
        now: Instant,
    ): ProgressChange
}

class DefaultCompleteQuestUseCase(
    contentRepository: ContentRepository,
    progressRepository: ProgressRepository,
    profileRepository: ProfileRepository,
    photoStore: PhotoStore,
    private val timeZone: () -> ZoneId = ZoneId::systemDefault,
) : CompleteQuestUseCase {
    private val recorder = ProgressRecorder(contentRepository, progressRepository, profileRepository, photoStore)

    override suspend fun execute(
        questID: String,
        childID: UUID,
        date: Instant,
        journal: JournalInput,
        now: Instant,
    ): ProgressChange =
        recorder.record(ProgressEvent.Kind.Quest(questID), childID, date, journal, unknown = {
            ProgressException(ProgressError.UnknownQuest(questID))
        }) { player, catalog, kind ->
            EntryDating(timeZone(), now).check(date, kind, childID, player, catalog)
        }
}

/**
 * Records that the dad got through a boss fight in real life with one of his children. Each boss gives its badge and
 * XP once per child; confirming an already defeated boss changes nothing. [date] is as for a quest.
 */
fun interface DefeatBossUseCase {
    suspend fun execute(
        bossID: String,
        childID: UUID,
        date: Instant,
        journal: JournalInput,
        now: Instant,
    ): ProgressChange
}

class DefaultDefeatBossUseCase(
    contentRepository: ContentRepository,
    progressRepository: ProgressRepository,
    profileRepository: ProfileRepository,
    photoStore: PhotoStore,
    private val timeZone: () -> ZoneId = ZoneId::systemDefault,
) : DefeatBossUseCase {
    private val recorder = ProgressRecorder(contentRepository, progressRepository, profileRepository, photoStore)

    override suspend fun execute(
        bossID: String,
        childID: UUID,
        date: Instant,
        journal: JournalInput,
        now: Instant,
    ): ProgressChange =
        recorder.record(ProgressEvent.Kind.Boss(bossID), childID, date, journal, unknown = {
            ProgressException(ProgressError.UnknownBoss(bossID))
        }) { player, catalog, kind ->
            EntryDating(timeZone(), now).check(date, kind, childID, player, catalog)
        }
}

/** Why capturing a first is refused (the Swift core's `MomentError`). */
sealed interface MomentError {
    data class UnknownFirst(
        val firstID: String,
    ) : MomentError

    data class AlreadyCaptured(
        val firstID: String,
    ) : MomentError

    data object DateInFuture : MomentError

    /** A first of after the birth, dated before the child's birth day (ADR-0053 §3). */
    data object DateBeforeBirth : MomentError

    /**
     * A first that isn't offered to this child today: a retired one, or one of after the birth for a child not born
     * yet.
     */
    data class NotOffered(
        val firstID: String,
    ) : MomentError

    /** A child who isn't in the family: there is no birth day to date the first from. */
    data object UnknownChild : MomentError

    /** Editing as a moment an entry that isn't a first. */
    data object UnknownMoment : MomentError
}

/** What a use case throws for a [MomentError]: the error as a value that compares. */
class MomentException(
    val error: MomentError,
) : Exception(error.toString())

data class CaptureMomentRequest(
    val firstID: String,
    val childID: UUID,
    val date: Instant,
    /** The note and photos saved with it, in the same write (ADR-0104 §3). */
    val journal: JournalInput,
)

/**
 * Records a legendary moment (a first) for one child, with its note and photos, all or nothing (ADR-0104 §3). Each
 * first counts once per child and gives its XP then. The date is when it happened, so a dad can catch up on firsts from
 * before he had the app: any day up to today for a first before birth, from the birth day for every other. Only a
 * first offered to the child today is captured (`UnlockRules.firsts`, ADR-0053 §3). A refused first writes no photo.
 */
fun interface CaptureMomentUseCase {
    suspend fun execute(
        request: CaptureMomentRequest,
        now: Instant,
    ): ProgressChange
}

/** @param timeZone read on every capture, so a zone changed while the app runs is the one its days are in. */
class DefaultCaptureMomentUseCase(
    contentRepository: ContentRepository,
    progressRepository: ProgressRepository,
    profileRepository: ProfileRepository,
    photoStore: PhotoStore,
    private val timeZone: () -> ZoneId = ZoneId::systemDefault,
) : CaptureMomentUseCase {
    private val recorder = ProgressRecorder(contentRepository, progressRepository, profileRepository, photoStore)

    override suspend fun execute(
        request: CaptureMomentRequest,
        now: Instant,
    ): ProgressChange {
        if (request.date > now) refuse(MomentError.DateInFuture)
        val zone = timeZone()
        val today = CalendarDay.of(now, zone)
        val change =
            recorder.record(
                ProgressEvent.Kind.First(request.firstID),
                request.childID,
                request.date,
                request.journal,
                unknown = { MomentException(MomentError.UnknownFirst(request.firstID)) },
            ) { player, catalog, kind ->
                request.refusal(player, catalog, kind, today, zone)?.let(::refuse)
            }
        if (change.eventID == null) refuse(MomentError.AlreadyCaptured(request.firstID))
        return change
    }

    private fun refuse(error: MomentError): Nothing = throw MomentException(error)

    /**
     * Why the first can't be captured for the child today, asked with the content's current id: not in the family, not
     * offered, or dated before the birth. `null` when it can, or when the catalog has no such first (the recorder
     * refuses that).
     */
    private fun CaptureMomentRequest.refusal(
        player: PlayerProfile,
        catalog: ContentCatalog,
        kind: ProgressEvent.Kind,
        today: CalendarDay,
        zone: ZoneId,
    ): MomentError? {
        val first = catalog.first(kind.id)
        val child = player.children.firstOrNull { it.id == childID }
        return when {
            first == null -> null

            child == null -> MomentError.UnknownChild

            UnlockRules.firsts(catalog, child.age(today)).none { it.id == first.id } -> MomentError.NotOffered(first.id)

            !UnlockRules.canDate(
                first.isBeforeBirth,
                CalendarDay.of(date, zone),
                child,
                today,
            ) -> MomentError.DateBeforeBirth

            else -> null
        }
    }
}

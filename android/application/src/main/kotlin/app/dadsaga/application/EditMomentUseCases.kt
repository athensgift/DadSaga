package app.dadsaga.application

import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.UnlockRules
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/**
 * Corrects a captured moment: when it happened, the note and the photos. The first and the child stay the same. The
 * day follows the first's rule (`UnlockRules.canDate`, ADR-0053 §3): never before its earliest day, except that a
 * moment already dated earlier keeps its day or moves later. Only the player's own: another parent's moment throws
 * `ProgressError.NotYourEntry` (ADR-0065 §3.4).
 */
fun interface UpdateMomentUseCase {
    /** @param photos every photo the moment keeps, in order (see [EntryPhoto]). */
    suspend fun execute(
        momentID: UUID,
        date: Instant,
        note: String?,
        photos: List<EntryPhoto>,
        now: Instant,
    )
}

/** @param timeZone read on every edit, so a zone changed while the app runs is the one its days are in. */
class DefaultUpdateMomentUseCase(
    private val contentRepository: ContentRepository,
    private val profileRepository: ProfileRepository,
    private val progressRepository: ProgressRepository,
    private val photoStore: PhotoStore,
    private val timeZone: () -> ZoneId = ZoneId::systemDefault,
) : UpdateMomentUseCase {
    override suspend fun execute(
        momentID: UUID,
        date: Instant,
        note: String?,
        photos: List<EntryPhoto>,
        now: Instant,
    ) {
        val found = OwnEntries(profileRepository, progressRepository, photoStore).find(momentID)
        val event = found.entry
        val firstID = (event.kind as? ProgressEvent.Kind.First)?.id ?: refuse(MomentError.UnknownMoment)
        if (date > now) refuse(MomentError.DateInFuture)
        val zone = timeZone()
        // A first the content no longer has, or a child no longer in the family, has no rule to ask.
        val first = contentRepository.fetchCatalog().first(firstID)
        val child = found.player.children.firstOrNull { it.id == event.childID }
        if (first != null && child != null) {
            val allowed =
                UnlockRules.canDate(
                    first.isBeforeBirth,
                    CalendarDay.of(date, zone),
                    child,
                    CalendarDay.of(now, zone),
                    current = CalendarDay.of(event.date, zone),
                )
            if (!allowed) refuse(MomentError.DateBeforeBirth)
        }
        EventRecorder(progressRepository, photoStore).update(event, date, note, photos)
    }

    private fun refuse(error: MomentError): Nothing = throw MomentException(error)
}

/** An entry's photo, decoded only as large as it is shown, so a small row never holds a full photo in memory. */
fun interface GetPhotoUseCase {
    /** @param maxPixelSize the longest side, in pixels, the photo is shown at. */
    suspend fun execute(
        id: String,
        maxPixelSize: Int,
    ): ByteArray?
}

/** A JPEG, not a decoded image: `:application` can't name `Bitmap`, and Swift returns `Data?`. */
class DefaultGetPhotoUseCase(
    private val photoStore: PhotoStore,
) : GetPhotoUseCase {
    override suspend fun execute(
        id: String,
        maxPixelSize: Int,
    ): ByteArray? = photoStore.thumbnail(id, maxPixelSize)
}

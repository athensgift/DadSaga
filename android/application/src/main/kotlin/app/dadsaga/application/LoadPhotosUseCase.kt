package app.dadsaga.application

import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** A photo brought into an entry's form: its draft copy, and when it was taken when that was asked for and known. */
class LoadedPhoto(
    val data: ByteArray,
    val takenDate: Instant?,
)

/**
 * Brings the photos the dad picks or takes into an entry's form, each as a draft copy (ADR-0103 §2–§4). A picked photo
 * may also say when it was taken, as an instant: its wall clock on that day in the phone's zone (ADR-0101 §4).
 */
interface LoadPhotosUseCase {
    /** [photo] as a draft copy; `null` when it couldn't be read. Its taken date is read only when [readsTakenDate]. */
    suspend fun picked(
        photo: PickedFile,
        readsTakenDate: Boolean,
    ): LoadedPhoto?

    /** A new place for the phone's camera app to write one photo; `null` when there is no room for one. */
    suspend fun newCameraShot(): CameraShot?

    /** The photo the camera app wrote for [shot]; `null` when it wrote nothing usable. */
    suspend fun cameraShot(shot: CameraShot): ByteArray?

    /** Forgets [shot], when the camera app came back with nothing. */
    suspend fun discard(shot: CameraShot)
}

/**
 * The photos come in through [files]; the rule for a taken time is this class's own (ADR-0103 §5). The zone is read
 * on every call, so a phone that moved zones dates the next photo where it is now. The offset some cameras write is
 * ignored: the day a photo was taken is the day where it was taken, the one the dad remembers.
 */
class DefaultLoadPhotosUseCase(
    private val files: IncomingPhotoFiles,
    private val timeZone: () -> ZoneId = ZoneId::systemDefault,
) : LoadPhotosUseCase {
    override suspend fun picked(
        photo: PickedFile,
        readsTakenDate: Boolean,
    ): LoadedPhoto? {
        val incoming = files.picked(photo, readsTakenTime = readsTakenDate) ?: return null
        val date = if (readsTakenDate) incoming.takenTime?.let { takenDate(it, timeZone()) } else null
        return LoadedPhoto(incoming.data, date)
    }

    override suspend fun newCameraShot(): CameraShot? = files.newCameraShot()

    override suspend fun cameraShot(shot: CameraShot): ByteArray? = files.cameraShot(shot)

    override suspend fun discard(shot: CameraShot) = files.discard(shot)

    companion object {
        private val MONTHS = 1..12
        private val DAYS = 1..31
        private val HOURS = 0..23
        private val MINUTES = 0..59

        /** Up to a leap second, as EXIF may write it: it rolls into the next minute, as Swift's calendar does. */
        private val SECONDS = 0..60

        /**
         * [time]'s wall clock on the Gregorian calendar in [zone] (Swift's `DefaultGetPhotoTakenDateUseCase.date`). A
         * day that doesn't exist (30 February, month 13, the zeros a camera with no clock writes) gives `null`; so does
         * a time that lands on another day, through a clock change that skipped it or a leap second at midnight. A
         * time a clock change skipped moves forward by the gap; one it repeated takes the earlier offset.
         */
        fun takenDate(
            time: PhotoTakenTime,
            zone: ZoneId,
        ): Instant? {
            val local = wallClock(time) ?: return null
            val zoned = ZonedDateTime.ofLocal(local, zone, null)
            // The day as written: `wallClock` has checked it exists.
            val day = LocalDate.of(time.year, time.month, time.day)
            return zoned.toInstant().takeIf { zoned.toLocalDate() == day }
        }

        /** [time] as a local date and time, a leap second rolled on; `null` when its day or clock can't be. */
        private fun wallClock(time: PhotoTakenTime): LocalDateTime? {
            val plausible =
                time.year >= 1 && time.month in MONTHS && time.day in DAYS && time.hour in HOURS &&
                    time.minute in MINUTES && time.second in SECONDS
            if (!plausible) return null
            return try {
                LocalDateTime
                    .of(time.year, time.month, time.day, time.hour, time.minute)
                    .plusSeconds(time.second.toLong())
            } catch (_: DateTimeException) {
                null
            }
        }
    }
}

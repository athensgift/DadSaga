package app.dadsaga.data.sagacopy

import app.dadsaga.application.MadeSagaCopy
import app.dadsaga.domain.uuidOrNull
import java.time.Instant
import java.time.ZoneId

/**
 * The file Android's copy of the saga is (ADR-0090): a ZIP whose entries come in this order: `mimetype` (stored),
 * `manifest.json`, `saga.json`, one stored `photos/<id>.jpg` per photo, `checksums.json`.
 *
 * Format 1 is frozen with Android 1.0, and a change to what a copy holds is a new version (ADR-0090 §8). Format 2
 * (ADR-0131 §5) differs in `saga.json` alone, and changes in place until a 1.1 build is sent to Play.
 */
internal object SagaCopyFormat {
    /** The first entry's content, so the file's first bytes say what it is (ADR-0090 §2). */
    const val MEDIA_TYPE = MadeSagaCopy.MEDIA_TYPE

    /** What the manifest calls itself. Not iOS's `app.dadsaga.saga-copy`: the two formats share nothing. */
    const val KIND = "app.dadsaga.android-copy"

    /**
     * The newest version this build reads and writes. It writes the lowest one that can name the whole saga, so a copy
     * of a saga with no new look still opens on 1.0 (ADR-0131 §5).
     */
    const val CURRENT_VERSION = 2

    const val MIMETYPE_PATH = "mimetype"
    const val MANIFEST_PATH = "manifest.json"
    const val SAGA_PATH = "saga.json"
    const val CHECKSUMS_PATH = "checksums.json"
    private const val PHOTO_FOLDER = "photos/"
    private const val PHOTO_EXTENSION = ".jpg"

    private const val KIB = 1024
    private const val MIB = 1024 * KIB

    /**
     * Each entry is refused past its own limit, by the size its header gives and by the bytes actually read: a copy
     * can't make the app hold more than one entry's limit. The writer refuses the same (ADR-0090 §4).
     */
    const val MANIFEST_LIMIT = 64 * KIB
    const val SAGA_LIMIT = 16 * MIB
    const val PHOTO_LIMIT = 16 * MIB
    const val CHECKSUMS_LIMIT = 16 * MIB

    /**
     * The most values (each key, each element and each container) one JSON entry may hold: the bytes alone don't bound
     * what its tree costs, and 16 MiB of `[0,0,…]` is 8 million values (ADR-0090 §4). A saga of 15,000 entries, each
     * with a photo, holds about 270,000.
     */
    const val JSON_VALUE_LIMIT = 400_000

    /** The folder in the app's cache the copy is written to, which no backup or device transfer carries. */
    const val FOLDER_NAME = "SagaCopies"

    /** Android's own: iOS's importer greys the file out, and file managers don't offer to extract it (ADR-0091). */
    const val FILE_EXTENSION = "dadsaga-android"

    /** `DadSaga 2026-12-01.dadsaga-android`: the day the copy was made, on the phone's calendar. */
    fun fileName(
        madeAt: Instant,
        zone: ZoneId,
    ): String = "DadSaga ${madeAt.atZone(zone).toLocalDate()}.$FILE_EXTENSION"

    val mediaTypeBytes: ByteArray = MEDIA_TYPE.toByteArray(Charsets.US_ASCII)

    fun photoPath(id: String): String = PHOTO_FOLDER + id + PHOTO_EXTENSION

    /** The photo id in [path], only for `photos/<UUID>.jpg`: never a folder, `..` or anything else. */
    fun photoID(path: String): String? {
        if (!path.startsWith(PHOTO_FOLDER) || !path.endsWith(PHOTO_EXTENSION)) return null
        val id = path.substring(PHOTO_FOLDER.length, path.length - PHOTO_EXTENSION.length)
        return id.takeIf { uuidOrNull(it) != null }
    }
}

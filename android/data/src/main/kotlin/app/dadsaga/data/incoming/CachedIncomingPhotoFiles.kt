package app.dadsaga.data.incoming

import android.content.ContentResolver
import app.dadsaga.application.CameraShot
import app.dadsaga.application.IncomingPhoto
import app.dadsaga.application.IncomingPhotoFiles
import app.dadsaga.application.PickedFile
import app.dadsaga.application.StoredPhoto
import app.dadsaga.data.deleteQuietly
import app.dadsaga.data.deleteTreeQuietly
import app.dadsaga.data.files.ContentResolverOpener
import app.dadsaga.data.files.PickedFileOpener
import app.dadsaga.data.persistence.AndroidPhotoCodec
import app.dadsaga.data.persistence.PhotoCodec
import app.dadsaga.domain.uuidString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.util.UUID

/**
 * The photos the dad picks or takes, each made a draft copy as it arrives (ADR-0103 §2–§4). A pick is copied once into
 * [picked], read for its taken time when asked, then decoded upright at most the store's size and written as a JPEG
 * at [DRAFT_JPEG_QUALITY] with none of its metadata; the cached copy is deleted however that ends. The phone's camera
 * app writes each shot into [cameraShots] through the app's own provider, whose Uri [uriFor] makes. Both folders are
 * in the app's cache, out of cloud backup and transfer, and emptied at each start. Every call runs on the IO
 * dispatcher.
 */
class CachedIncomingPhotoFiles internal constructor(
    private val picked: Path,
    private val cameraShots: Path,
    private val opener: PickedFileOpener,
    private val codec: PhotoCodec,
    private val times: TakenTimeReader,
    private val uriFor: (File) -> String,
    private val maxPickedBytes: Long = MAX_PICKED_BYTES,
) : IncomingPhotoFiles {
    override suspend fun picked(
        photo: PickedFile,
        readsTakenTime: Boolean,
    ): IncomingPhoto? =
        withContext(Dispatchers.IO) {
            val file = picked.resolve(UUID.randomUUID().uuidString)
            try {
                if (!copy(photo, file)) return@withContext null
                val time = if (readsTakenTime) times.takenTime(file) else null
                codec.jpeg(file, StoredPhoto.LONGEST_SIDE, DRAFT_JPEG_QUALITY)?.let { IncomingPhoto(it, time) }
            } finally {
                deleteQuietly(file)
            }
        }

    override suspend fun newCameraShot(): CameraShot? =
        withContext(Dispatchers.IO) {
            val id = UUID.randomUUID()
            try {
                Files.createDirectories(cameraShots)
                CameraShot(id, uriFor(shotFile(id).toFile()))
            } catch (_: IOException) {
                null
            } catch (_: IllegalArgumentException) {
                // The provider maps no such file: its paths and this folder disagree.
                null
            }
        }

    /** The shot's file is deleted under `NonCancellable`, so a cancel, even before the read starts, never leaves it. */
    override suspend fun cameraShot(shot: CameraShot): ByteArray? {
        val file = shotFile(shot.id)
        try {
            return withContext(Dispatchers.IO) {
                try {
                    val written = Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) && Files.size(file) > 0
                    if (written) codec.jpeg(file, StoredPhoto.LONGEST_SIDE, DRAFT_JPEG_QUALITY) else null
                } catch (_: IOException) {
                    null
                }
            }
        } finally {
            withContext(NonCancellable + Dispatchers.IO) { deleteQuietly(file) }
        }
    }

    override suspend fun discard(shot: CameraShot) {
        withContext(NonCancellable + Dispatchers.IO) { deleteQuietly(shotFile(shot.id)) }
    }

    override suspend fun discardLeftovers() {
        withContext(Dispatchers.IO) {
            deleteTreeQuietly(picked)
            deleteTreeQuietly(cameraShots)
        }
    }

    private fun shotFile(id: UUID): Path = cameraShots.resolve("${id.uuidString}$SHOT_EXTENSION")

    /**
     * Streams [photo] into [file], checking for a cancel between chunks; `false` when it can't be opened or read
     * (a cloud item, a grant that ended) or passes [maxPickedBytes]. What it wrote is the caller's to delete. The
     * opener's provider may throw any unchecked exception (`PickedFileOpener`); a cancel is rethrown.
     */
    @Suppress("TooGenericExceptionCaught")
    private suspend fun copy(
        photo: PickedFile,
        file: Path,
    ): Boolean =
        try {
            Files.createDirectories(picked)
            opener.open(photo).use { input ->
                Files.newOutputStream(file, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use { output ->
                    stream(input, output)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            false
        } catch (_: RuntimeException) {
            false
        }

    /** [input] into [output] in chunks, checking for a cancel between them; `false` past [maxPickedBytes]. */
    private suspend fun stream(
        input: InputStream,
        output: OutputStream,
    ): Boolean {
        val buffer = ByteArray(CHUNK_BYTES)
        var total = 0L
        var read = 0
        while (read >= 0 && total <= maxPickedBytes) {
            currentCoroutineContext().ensureActive()
            read = input.read(buffer)
            if (read > 0) {
                total += read
                if (total <= maxPickedBytes) output.write(buffer, 0, read)
            }
        }
        return total <= maxPickedBytes
    }

    companion object {
        /** The camera app's folder in the cache, the one `CameraShotProvider` maps (`res/xml/camera_shots.xml`). */
        const val CAMERA_SHOTS_FOLDER = "CameraShots"

        /** The picks' folder in the cache: each lives there for one call. */
        const val PICKED_FOLDER = "PickedPhotos"

        /** A pick larger than this isn't a photo the phone should decode (ADR-0103 §4). */
        const val MAX_PICKED_BYTES = 128L * 1024 * 1024

        /** A draft copy's JPEG quality: the store decodes it again at 82, the one loss that counts (ADR-0103 §4). */
        const val DRAFT_JPEG_QUALITY = 95

        private const val CHUNK_BYTES = 64 * 1024
        private const val SHOT_EXTENSION = ".jpg"

        /** In [cacheDir], reading picks through [resolver]; [uriFor] gives a camera shot's file its provider's Uri. */
        fun inCache(
            cacheDir: File,
            resolver: ContentResolver,
            uriFor: (File) -> String,
        ): CachedIncomingPhotoFiles =
            CachedIncomingPhotoFiles(
                cacheDir.toPath().resolve(PICKED_FOLDER),
                cacheDir.toPath().resolve(CAMERA_SHOTS_FOLDER),
                ContentResolverOpener(resolver),
                AndroidPhotoCodec,
                ExifTakenTimeReader,
                uriFor,
            )
    }
}

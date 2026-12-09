package app.dadsaga.data.sagacopy

import android.content.ContentResolver
import app.dadsaga.application.MadeSagaCopy
import app.dadsaga.application.PickedFile
import app.dadsaga.application.SagaCopyError
import app.dadsaga.application.SagaCopyException
import app.dadsaga.application.SagaCopyFiles
import app.dadsaga.data.deleteTreeQuietly
import app.dadsaga.data.files.ContentResolverOpener
import app.dadsaga.data.files.ContentResolverSink
import app.dadsaga.data.files.PickedFileOpener
import app.dadsaga.data.files.PickedFileSink
import app.dadsaga.data.persistence.PhotoFileError
import app.dadsaga.data.persistence.PhotoFileException
import app.dadsaga.domain.SagaCopy
import app.dadsaga.domain.uuidString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.time.ZoneId
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

/**
 * [SagaCopyFiles] on Android's own copy format (ADR-0090, ADR-0091): the file it writes, and the file the dad picked,
 * read where it is. It owns the copy's folder in the cache, which holds one copy at a time, and maps what the writer
 * and reader pass through: the picked file's failures are `Unreadable`, a full disk `NotEnoughSpace`.
 */
class ZipSagaCopyFiles internal constructor(
    /** `cacheDir/SagaCopies`: each copy in a folder of its own, `<UUID>/`, so its name can be the day's. */
    private val folder: Path,
    /** The versionName and versionCode that write it, for the manifest. */
    private val app: String,
    /** The phone's zone when the copy is named. */
    private val zone: () -> ZoneId,
    private val opener: PickedFileOpener,
    private val sink: PickedFileSink,
) : SagaCopyFiles {
    /**
     * Any copy made before goes first. Whatever stops the writing, a cancel included, the copy's folder goes with it.
     * A disk that fills is `NotEnoughSpace`; anything else passes through for the use case to map.
     */
    override suspend fun write(
        copy: SagaCopy,
        photo: suspend (id: String) -> ByteArray,
        progress: (Double) -> Unit,
    ): MadeSagaCopy {
        val place = folder.resolve(UUID.randomUUID().uuidString)
        var returned = false
        try {
            return withContext(Dispatchers.IO) {
                deleteTreeQuietly(folder)
                Files.createDirectories(place)
                val file = place.resolve(SagaCopyFormat.fileName(copy.madeAt, zone()))
                val output = Files.newOutputStream(file, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)
                BufferedOutputStream(output).use { SagaCopyZipWriter(app).write(copy, it, photo, progress) }
                MadeSagaCopy(file.toFile(), Files.size(file))
            }.also { returned = true }
        } catch (error: IOException) {
            throw if (isDiskFull(error)) SagaCopyException(SagaCopyError.NotEnoughSpace, cause = error) else error
        } finally {
            // Outside the write's own context: a cancel that lands as it ends drops a whole copy, which goes too.
            if (!returned) withContext(NonCancellable) { withContext(Dispatchers.IO) { deleteTreeQuietly(place) } }
        }
    }

    /**
     * Opened, then read once, front to back: a file that can't be opened, or whose input fails on the way, is
     * `Unreadable`. What [adopt] throws is mapped where it is called, so it is never taken for the input's failure.
     */
    @Suppress("TooGenericExceptionCaught") // A provider may throw any unchecked exception from `openInputStream`.
    override suspend fun read(
        file: PickedFile,
        adopt: suspend (photo: ByteArray) -> String,
        progress: (Double) -> Unit,
    ): SagaCopy =
        withContext(Dispatchers.IO) {
            val input =
                try {
                    opener.open(file)
                } catch (error: IOException) {
                    throw unreadable(error)
                } catch (error: RuntimeException) {
                    // A provider's refusal: `SecurityException`, or another unchecked one sent across Binder.
                    throw unreadable(error)
                }
            try {
                SagaCopyZipReader.read(BufferedInputStream(input), adopt = { adopting(adopt, it) }, progress)
            } catch (error: IOException) {
                throw unreadable(error)
            } finally {
                closeQuietly(input)
            }
        }

    /**
     * Streams the copy into the document, a buffer at a time, with its progress; the stream is closed before it
     * returns, so a failure at close surfaces. Whatever stops it, a cancel included, the document is deleted again. A
     * full disk is `NotEnoughSpace`; anything else passes through for the use case to map.
     */
    @Suppress("TooGenericExceptionCaught") // A provider may throw any unchecked exception from its stream.
    override suspend fun save(
        made: MadeSagaCopy,
        to: PickedFile,
        progress: (Double) -> Unit,
    ) {
        var saved = false
        try {
            withContext(Dispatchers.IO) {
                sink.open(to).use { output ->
                    Files.newInputStream(made.file.toPath()).use { input ->
                        val buffer = ByteArray(SAVE_BUFFER_BYTES)
                        var written = 0L
                        val total = made.byteCount.coerceAtLeast(1)
                        while (true) {
                            ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            written += read
                            progress((written.toDouble() / total).coerceAtMost(1.0))
                        }
                    }
                }
            }
            saved = true
            progress(1.0)
        } catch (error: Exception) {
            throw if (error !is CancellationException && isDiskFull(error)) {
                SagaCopyException(SagaCopyError.NotEnoughSpace, cause = error)
            } else {
                error
            }
        } finally {
            if (!saved) withContext(NonCancellable + Dispatchers.IO) { sink.delete(to) }
        }
    }

    override suspend fun discardTemporaryFiles() {
        withContext(Dispatchers.IO) { deleteTreeQuietly(folder) }
    }

    /** A photo the store won't take is a damaged copy; a full disk says so; anything else failed. */
    @Suppress("TooGenericExceptionCaught") // Swift's `SagaCopyError(error)`: the store's own failure, whatever it is.
    private suspend fun adopting(
        adopt: suspend (photo: ByteArray) -> String,
        photo: ByteArray,
    ): String =
        try {
            adopt(photo)
        } catch (error: CancellationException) {
            throw error
        } catch (error: SagaCopyException) {
            throw error
        } catch (error: PhotoFileException) {
            val failure =
                when (error.error) {
                    PhotoFileError.NotAnImage -> SagaCopyError.Damaged
                }
            throw SagaCopyException(failure, cause = error)
        } catch (error: Exception) {
            val failure = if (isDiskFull(error)) SagaCopyError.NotEnoughSpace else SagaCopyError.Failed
            throw SagaCopyException(failure, cause = error)
        }

    private fun unreadable(error: Exception) = SagaCopyException(SagaCopyError.Unreadable, cause = error)

    private fun closeQuietly(input: InputStream) {
        try {
            input.close()
        } catch (_: IOException) {
            // Read to its end or given up on: nothing more comes from it.
        }
    }

    companion object {
        private const val SAVE_BUFFER_BYTES = 64 * 1024

        /**
         * The copies in `cacheDir/SagaCopies`, the picked file read and the saved document written through [resolver].
         * For the container (2.5a, 2.9b).
         */
        fun inCache(
            cacheDir: File,
            resolver: ContentResolver,
            app: String,
        ): ZipSagaCopyFiles =
            ZipSagaCopyFiles(
                cacheDir.toPath().resolve(SagaCopyFormat.FOLDER_NAME),
                app,
                ZoneId::systemDefault,
                ContentResolverOpener(resolver),
                ContentResolverSink(resolver),
            )
    }
}

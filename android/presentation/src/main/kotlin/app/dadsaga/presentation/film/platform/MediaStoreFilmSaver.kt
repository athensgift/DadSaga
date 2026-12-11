package app.dadsaga.presentation.film.platform

import android.content.ContentResolver
import android.content.ContentValues
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import app.dadsaga.presentation.film.SagaFilmSaveResult
import app.dadsaga.presentation.film.SagaFilmSaving
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlin.coroutines.coroutineContext

/**
 * Saves a made film into the phone's shared Movies, where the gallery shows it (ADR-0123 §6): a row inserted pending,
 * the file copied into it, then published. A media file the app adds itself needs no permission from Android 10 on, and
 * the app's minSdk is 33. A copy that fails or is cancelled deletes its row, so the gallery never shows half a film.
 *
 * @param read how the film's file is read; the tests read it slowly, to cancel halfway.
 */
class MediaStoreFilmSaver(
    private val resolver: ContentResolver,
    private val read: (File) -> InputStream = File::inputStream,
) : SagaFilmSaving {
    private val collection: Uri = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

    override suspend fun save(
        film: File,
        displayName: String,
    ): SagaFilmSaveResult =
        withContext(Dispatchers.IO) {
            val row = insert(displayName) ?: return@withContext SagaFilmSaveResult.FAILED
            try {
                copy(film, row)
                publish(row)
                SagaFilmSaveResult.SAVED
            } catch (error: CancellationException) {
                withContext(NonCancellable) { delete(row) }
                throw error
            } catch (
                @Suppress("TooGenericExceptionCaught") error: Exception,
            ) {
                // A provider may fail with any runtime exception (a volume gone, a quota); none may reach the sheet.
                withContext(NonCancellable) { delete(row) }
                if (isDiskFull(error)) SagaFilmSaveResult.NOT_ENOUGH_SPACE else SagaFilmSaveResult.FAILED
            }
        }

    private fun insert(displayName: String): Uri? {
        val values =
            ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "$displayName.mp4")
                put(MediaStore.MediaColumns.MIME_TYPE, SagaFilmShare.MIME_TYPE)
                put(MediaStore.MediaColumns.RELATIVE_PATH, RELATIVE_PATH)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        return try {
            resolver.insert(collection, values)
        } catch (
            @Suppress("TooGenericExceptionCaught", "SwallowedException") error: Exception,
        ) {
            // The shared volume isn't there, or refuses the row: nothing was made, nothing to delete.
            null
        }
    }

    private suspend fun copy(
        film: File,
        row: Uri,
    ) {
        val output = resolver.openOutputStream(row, "w") ?: throw IOException("the gallery's file didn't open")
        output.use { sink ->
            read(film).use { source ->
                val buffer = ByteArray(BUFFER_BYTES)
                while (true) {
                    coroutineContext.ensureActive()
                    val read = source.read(buffer)
                    if (read < 0) break
                    sink.write(buffer, 0, read)
                }
            }
        }
    }

    private fun publish(row: Uri) {
        val values = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
        if (resolver.update(row, values, null, null) != 1) throw IOException("the gallery's file wasn't published")
    }

    private fun delete(row: Uri) {
        runCatching { resolver.delete(row, null, null) }
    }

    companion object {
        /** The app's own folder in Movies: the dad finds his films together, beside nothing of another app's. */
        val RELATIVE_PATH = "${Environment.DIRECTORY_MOVIES}/DadSaga/"
        private const val BUFFER_BYTES = 64 * 1024
        private const val MOST_CAUSES = 8
        private val fullDiskWords = listOf("ENOSPC", "No space left on device")

        /**
         * Whether [error] or a cause says the disk is full, from libcore's and bionic's fixed English text, as
         * `:data`'s copy reads it (ADR-0091 §4).
         */
        internal fun isDiskFull(error: Throwable): Boolean =
            generateSequence(error) { it.cause }
                .take(MOST_CAUSES)
                .any { cause -> cause.message.orEmpty().let { message -> fullDiskWords.any { it in message } } }
    }
}

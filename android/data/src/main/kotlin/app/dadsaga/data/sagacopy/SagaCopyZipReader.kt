package app.dadsaga.data.sagacopy

import app.dadsaga.application.SagaCopyError
import app.dadsaga.application.SagaCopyException
import app.dadsaga.data.JsonReadException
import app.dadsaga.domain.SagaCopy
import app.dadsaga.domain.SagaCopyRuleException
import app.dadsaga.domain.SagaCopyRules
import app.dadsaga.domain.uuidOrNull
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.SerializationException
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.PushbackInputStream
import java.nio.charset.CharacterCodingException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

/**
 * Reads Android's copy of the saga front to back, once, checking each entry as it comes (ADR-0090 §5). It writes no
 * file and never turns an entry's name into a path: each photo goes, as bytes, to the caller's `adopt`.
 *
 * Throws [SagaCopyException] with `NotACopy`, `MadeOnIPhone`, `NewerFormat`, `Damaged` or `Incomplete`. An I/O error
 * of [read]'s input itself, whatever `adopt` throws, and a cancellation pass through unchanged, for the class that owns
 * the file to map ([ZipSagaCopyFiles]). [read] never closes its input.
 */
internal object SagaCopyZipReader {
    /**
     * The copy in [input], its photo ids replaced by the ids [adopt] gave. [progress] goes from 0 to 1 as the photos
     * are adopted.
     */
    suspend fun read(
        input: InputStream,
        adopt: suspend (photo: ByteArray) -> String,
        progress: (Double) -> Unit,
    ): SagaCopy {
        // The end tracker sits right under the ZIP reader: under a buffer, it would see the end before the reader did.
        val source = TrackedInput(input)
        val head = PushbackInputStream(source, CopyStart.MOST_READ)
        when (CopyStart.of(head)) {
            CopyStart.ANDROID_COPY -> Unit
            CopyStart.IPHONE_COPY -> refuse(SagaCopyError.MadeOnIPhone)
            CopyStart.CUT_SHORT -> refuse(SagaCopyError.Incomplete)
            CopyStart.OTHER -> refuse(SagaCopyError.NotACopy)
        }
        // Closing it ends its Inflater; the caller's stream stays open, since the tracker never closes it.
        return ZipInputStream(head).use { zip -> Reading(zip, source).read(adopt, progress) }
    }

    private class Reading(
        private val zip: ZipInputStream,
        private val source: TrackedInput,
    ) {
        private val sha256 = mutableMapOf<String, String>()

        suspend fun read(
            adopt: suspend (photo: ByteArray) -> String,
            progress: (Double) -> Unit,
        ): SagaCopy {
            val mimetype = next(SagaCopyFormat.mediaTypeBytes.size)
            if (mimetype.first.name != SagaCopyFormat.MIMETYPE_PATH ||
                !mimetype.second.contentEquals(SagaCopyFormat.mediaTypeBytes)
            ) {
                refuse(SagaCopyError.Damaged)
            }
            val manifest = manifest()
            val copy = saga(manifest)
            val expected = copy.saga.photoIDs.toSet()
            val newIDs = mutableMapOf<String, String>()
            while (true) {
                currentCoroutineContext().ensureActive()
                val (entry, bytes) = next(maxOf(SagaCopyFormat.PHOTO_LIMIT, SagaCopyFormat.CHECKSUMS_LIMIT))
                if (entry.name == SagaCopyFormat.CHECKSUMS_PATH) {
                    if (bytes.size > SagaCopyFormat.CHECKSUMS_LIMIT) refuse(SagaCopyError.Damaged)
                    end(bytes, allPhotosRead = newIDs.size == expected.size)
                    break
                }
                val id = SagaCopyFormat.photoID(entry.name)
                // Only a photo the saga names, once, within its limit, and stored: never inflated.
                if (bytes.size > SagaCopyFormat.PHOTO_LIMIT) refuse(SagaCopyError.Damaged)
                if (id == null || id !in expected || id in newIDs) refuse(SagaCopyError.Damaged)
                if (entry.method != ZipEntry.STORED) refuse(SagaCopyError.Damaged)
                newIDs[id] = adopt(bytes)
                progress(newIDs.size.toDouble() / (expected.size + 1))
            }
            progress(1.0)
            return copy.copy(saga = copy.saga.replacingPhotoIDs(newIDs))
        }

        /** Another kind is not a copy; a newer version goes no further, before anything else is read. */
        private suspend fun manifest(): SagaCopyManifestV1 {
            val (entry, bytes) = next(SagaCopyFormat.MANIFEST_LIMIT)
            if (entry.name != SagaCopyFormat.MANIFEST_PATH) refuse(SagaCopyError.Damaged)
            val head = damagedUnlessRead { SagaCopyV1Json.manifestHead(bytes) }
            if (head.kind != SagaCopyFormat.KIND) refuse(SagaCopyError.NotACopy)
            if (head.formatVersion > SagaCopyFormat.CURRENT_VERSION) refuse(SagaCopyError.NewerFormat)
            if (head.formatVersion < 1) refuse(SagaCopyError.Damaged)
            return damagedUnlessRead { SagaCopyV1Json.manifest(bytes) }
        }

        /** The saga, checked whole before any photo is handed on. */
        private suspend fun saga(manifest: SagaCopyManifestV1): SagaCopy {
            val (entry, bytes) = next(SagaCopyFormat.SAGA_LIMIT)
            if (entry.name != SagaCopyFormat.SAGA_PATH) refuse(SagaCopyError.Damaged)
            // Each format read with its own names, whatever this build writes (ADR-0131 §5).
            val copy =
                damagedUnlessRead {
                    if (manifest.formatVersion == 1) {
                        SagaCopyV1Json.saga(bytes, manifest.madeAt)
                    } else {
                        SagaCopyV2Json.saga(bytes, manifest.madeAt)
                    }
                }
            try {
                SagaCopyRules.checked(copy.saga)
            } catch (_: SagaCopyRuleException) {
                refuse(SagaCopyError.Damaged)
            }
            val photoIDs = copy.saga.photoIDs
            if (photoIDs.size != manifest.photoCount || photoIDs.any { uuidOrNull(it) == null }) {
                refuse(SagaCopyError.Damaged)
            }
            return copy
        }

        /** Every photo read, the checksums matching everything before them, and nothing after them. */
        private fun end(
            checksums: ByteArray,
            allPhotosRead: Boolean,
        ) {
            sha256.remove(SagaCopyFormat.CHECKSUMS_PATH)
            if (!allPhotosRead || damagedUnlessRead { SagaCopyV1Json.checksums(checksums) } != sha256) {
                refuse(SagaCopyError.Damaged)
            }
            // A file cut inside its central directory still opens: everything it holds arrived and matched.
            if (nextEntry() != null) refuse(SagaCopyError.Damaged)
        }

        /**
         * The next entry and its bytes, at most [limit]. No entry where one must come is a copy cut short, or damaged.
         */
        private suspend fun next(limit: Int): Pair<ZipEntry, ByteArray> {
            currentCoroutineContext().ensureActive()
            val entry = nextEntry() ?: refuse(if (source.ended) SagaCopyError.Incomplete else SagaCopyError.Damaged)
            val read =
                zipStep {
                    try {
                        EntryBytes.read(zip, entry, limit)
                    } catch (_: EntryTooLargeException) {
                        refuse(SagaCopyError.Damaged)
                    }
                }
            if (sha256.put(entry.name, read.sha256) != null) refuse(SagaCopyError.Damaged)
            return entry to read.bytes
        }

        /**
         * The next entry, or none. `ZipInputStream` takes an `EOFException` at a header for the end, so an I/O error
         * of the input itself is thrown here even then.
         */
        private fun nextEntry(): ZipEntry? = zipStep { zip.nextEntry }.also { source.failure?.let { throw it } }

        /**
         * A failure of the ZIP layer: `Incomplete` once it asked for bytes past the end of the input, `Damaged`
         * otherwise. An I/O error of the input itself passes through unchanged.
         */
        private fun <T> zipStep(step: () -> T): T =
            try {
                step()
            } catch (error: IOException) {
                if (source.failure != null) throw error
                refuse(if (source.ended) SagaCopyError.Incomplete else SagaCopyError.Damaged)
            } catch (_: IllegalArgumentException) {
                // A name that isn't UTF-8, among others.
                refuse(if (source.ended) SagaCopyError.Incomplete else SagaCopyError.Damaged)
            }
    }

    private fun <T> damagedUnlessRead(read: () -> T): T =
        try {
            read()
        } catch (_: SerializationException) {
            refuse(SagaCopyError.Damaged)
        } catch (_: JsonReadException) {
            refuse(SagaCopyError.Damaged)
        } catch (_: SagaCopyNameException) {
            refuse(SagaCopyError.Damaged)
        } catch (_: CharacterCodingException) {
            refuse(SagaCopyError.Damaged)
        }

    private fun refuse(error: SagaCopyError): Nothing = throw SagaCopyException(error)

    /** The input, telling whether it has ended and keeping the I/O error it threw, if any. Never closes it. */
    private class TrackedInput(
        input: InputStream,
    ) : FilterInputStream(input) {
        var ended = false
            private set
        var failure: IOException? = null
            private set

        private companion object {
            const val SKIP_BUFFER = 8192L
        }

        override fun read(): Int = tracked { super.read() }

        override fun read(
            b: ByteArray,
            off: Int,
            len: Int,
        ): Int = tracked { super.read(b, off, len) }

        /** Through [read], so nothing the ZIP reader skips goes past the tracking. */
        override fun skip(n: Long): Long {
            val buffer = ByteArray(minOf(n, SKIP_BUFFER).toInt().coerceAtLeast(0))
            val read = if (buffer.isEmpty()) 0 else read(buffer, 0, buffer.size)
            return maxOf(read, 0).toLong()
        }

        override fun close() = Unit

        private fun tracked(read: () -> Int): Int {
            val count =
                try {
                    read()
                } catch (error: IOException) {
                    failure = error
                    throw error
                }
            if (count < 0) ended = true
            return count
        }
    }
}

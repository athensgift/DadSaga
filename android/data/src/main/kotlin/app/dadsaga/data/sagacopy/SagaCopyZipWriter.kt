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
import java.io.FilterOutputStream
import java.io.OutputStream
import java.nio.charset.CharacterCodingException
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Writes Android's copy of the saga (ADR-0090 §2): `mimetype` stored first, then `manifest.json` and `saga.json`
 * deflated, every photo stored, `checksums.json` last. [app] is the versionName and versionCode that write it.
 */
internal class SagaCopyZipWriter(
    private val app: String,
) {
    /**
     * Writes [copy], in the lowest format that can name the whole saga (ADR-0131 §5), to [output], which it never
     * closes, asking [photo] for each photo's bytes as the photo store holds them. [progress] goes from 0 to 1 as the
     * photos are written.
     *
     * Throws [SagaCopyException] with `Failed` for a copy its reader would refuse (ADR-0090 §4): a saga
     * [SagaCopyRules] refuses, a photo id that isn't a UUID, a birth day the format can't name, text that isn't Unicode
     * (a lone surrogate), an entry past its limit, or a JSON entry past its values' limit. An I/O error of [output],
     * whatever [photo] throws, and a cancellation pass through unchanged; what was written by then is no copy, and
     * nothing more is written after it.
     */
    suspend fun write(
        copy: SagaCopy,
        output: OutputStream,
        photo: suspend (id: String) -> ByteArray,
        progress: (Double) -> Unit,
    ) {
        checkWritable(copy)
        val (formatVersion, saga) =
            try {
                SagaCopyV1Json.saga(copy)?.let { 1 to it } ?: (2 to SagaCopyV2Json.saga(copy))
            } catch (_: SagaCopyNameException) {
                fail("a value the format can't name")
            } catch (_: CharacterCodingException) {
                fail("text that isn't Unicode")
            }
        try {
            SagaCopyV1Json.checkValueCount(saga.toString(Charsets.UTF_8))
        } catch (_: JsonReadException) {
            fail("saga.json is past its values' limit")
        }
        val manifest = SagaCopyV1Json.manifest(copy, app, formatVersion)
        val zip = CopyZipOutputStream(Unclosed(output))
        var written = false
        try {
            writeEntries(copy, zip, manifest, saga, photo, progress)
            written = true
        } finally {
            // Ends the Deflater on a failure too, writing nothing more: what was written by then is no copy.
            if (!written) zip.endWithoutFinishing()
        }
        progress(1.0)
    }

    private suspend fun writeEntries(
        copy: SagaCopy,
        zip: ZipOutputStream,
        manifest: ByteArray,
        saga: ByteArray,
        photo: suspend (id: String) -> ByteArray,
        progress: (Double) -> Unit,
    ) {
        val sha256 = mutableMapOf<String, String>()

        fun add(
            path: String,
            bytes: ByteArray,
            limit: Int,
            stored: Boolean,
        ) {
            if (bytes.size > limit) fail("$path is past its limit")
            sha256[path] = EntryBytes.sha256(bytes)
            zip.putNextEntry(entry(path, bytes, stored))
            zip.write(bytes)
            zip.closeEntry()
        }

        add(
            SagaCopyFormat.MIMETYPE_PATH,
            SagaCopyFormat.mediaTypeBytes,
            SagaCopyFormat.mediaTypeBytes.size,
            stored = true,
        )
        add(SagaCopyFormat.MANIFEST_PATH, manifest, SagaCopyFormat.MANIFEST_LIMIT, stored = false)
        add(SagaCopyFormat.SAGA_PATH, saga, SagaCopyFormat.SAGA_LIMIT, stored = false)
        val photoIDs = copy.saga.photoIDs
        photoIDs.forEachIndexed { index, id ->
            currentCoroutineContext().ensureActive()
            add(SagaCopyFormat.photoPath(id), photo(id), SagaCopyFormat.PHOTO_LIMIT, stored = true)
            progress((index + 1).toDouble() / (photoIDs.size + 1))
        }
        currentCoroutineContext().ensureActive()
        add(
            SagaCopyFormat.CHECKSUMS_PATH,
            SagaCopyV1Json.checksums(sha256),
            SagaCopyFormat.CHECKSUMS_LIMIT,
            stored = false,
        )
        // The central directory, so any unzip tool opens the file; the output stays open.
        zip.close()
    }

    private fun checkWritable(copy: SagaCopy) {
        try {
            SagaCopyRules.checked(copy.saga)
        } catch (error: SagaCopyRuleException) {
            fail("the saga breaks ${error.error}")
        }
        if (copy.saga.photoIDs.any { uuidOrNull(it) == null }) fail("a photo id isn't a UUID")
    }

    /** No time or place: every entry's DOS time is 2000-01-01 00:00 whatever the zone, and no extra field. */
    private fun entry(
        path: String,
        bytes: ByteArray,
        stored: Boolean,
    ): ZipEntry =
        ZipEntry(path).apply {
            // `setTimeLocal` is API 35; `setTime` converts through the default zone, so this local time lands as is.
            time = ENTRY_TIME.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            if (stored) {
                method = ZipEntry.STORED
                size = bytes.size.toLong()
                compressedSize = bytes.size.toLong()
                crc = CRC32().apply { update(bytes) }.value
            } else {
                method = ZipEntry.DEFLATED
            }
        }

    private fun fail(detail: String): Nothing = throw SagaCopyException(SagaCopyError.Failed, detail)

    /** A ZIP writer whose Deflater can be ended without writing the ZIP's end. */
    private class CopyZipOutputStream(
        output: OutputStream,
    ) : ZipOutputStream(output) {
        fun endWithoutFinishing() = def.end()
    }

    /** Closing the ZIP writes its end and flushes, but leaves the caller's stream open. */
    private class Unclosed(
        output: OutputStream,
    ) : FilterOutputStream(output) {
        override fun write(
            b: ByteArray,
            off: Int,
            len: Int,
        ) = out.write(b, off, len)

        override fun close() = flush()
    }

    private companion object {
        val ENTRY_TIME: LocalDateTime = LocalDateTime.of(2000, 1, 1, 0, 0)
    }
}

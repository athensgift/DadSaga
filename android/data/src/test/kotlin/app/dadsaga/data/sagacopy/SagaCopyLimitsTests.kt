package app.dadsaga.data.sagacopy

import app.dadsaga.application.SagaCopyError
import app.dadsaga.application.SagaCopyException
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayInputStream
import java.io.FilterInputStream

/**
 * The Swift core's `SagaCopyLimitsTests`: each entry of a copy is refused past its own limit (ADR-0090 §4). Android's
 * photo limit is the saga's, 16 MiB, so "a photo past the saga's limit opens" becomes "a photo at its limit opens".
 */
class SagaCopyLimitsTests {
    /** Spaces after the JSON: still JSON that reads, so only its size can refuse it. */
    private fun MutableList<TestEntry>.padded(
        name: String,
        count: Int,
    ) {
        val at = index(name)
        this[at] = this[at].copy(bytes = this[at].bytes + ByteArray(count) { ' '.code.toByte() })
    }

    @Test
    fun `given a manifest larger than its limit, when reading it, then it is refused`() {
        val entries = CopyFiles.entries()
        entries.padded(SagaCopyFormat.MANIFEST_PATH, SagaCopyFormat.MANIFEST_LIMIT)

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged)
    }

    @Test
    fun `given a saga larger than its limit, when reading it, then it is refused`() {
        val entries = CopyFiles.entries()
        entries.padded(SagaCopyFormat.SAGA_PATH, SagaCopyFormat.SAGA_LIMIT)

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged)
    }

    @Test
    fun `given a photo larger than its limit, when reading it, then it is refused by its header before it is read`() {
        val entries = CopyFiles.entries()
        val photo = entries.firstPhoto()
        entries[photo] = entries[photo].copy(bytes = entries[photo].bytes + ByteArray(SagaCopyFormat.PHOTO_LIMIT))
        val file = CopyFiles.zip(entries)
        var read = 0L
        val input =
            object : FilterInputStream(ByteArrayInputStream(file)) {
                override fun read(
                    b: ByteArray,
                    off: Int,
                    len: Int,
                ): Int = super.read(b, off, len).also { if (it > 0) read += it }
            }

        val thrown = assertThrows<SagaCopyException> { runBlocking { SagaCopyZipReader.read(input, { "X" }, {}) } }

        assertEquals(SagaCopyError.Damaged, thrown.error)
        assertTrue(read < SagaCopyFormat.PHOTO_LIMIT / 2, "$read bytes read")
    }

    @Test
    fun `given checksums larger than their limit, when reading them, then they are refused`() {
        val entries = CopyFiles.entries()
        entries.padded(SagaCopyFormat.CHECKSUMS_PATH, SagaCopyFormat.CHECKSUMS_LIMIT)

        assertRefused(CopyFiles.zip(entries, recomputingChecksums = false), SagaCopyError.Damaged, noPhoto = false)
    }

    /** With the refusals above, each entry is held to its own limit: a limit swapped for a smaller one fails here. */
    @Test
    fun `given a saga past the manifest's limit and a photo at its own limit, when reading it, then the copy opens`() {
        val entries = CopyFiles.entries()
        entries.padded(SagaCopyFormat.SAGA_PATH, SagaCopyFormat.MANIFEST_LIMIT)
        val photo = entries.firstPhoto()
        val big = entries[photo].bytes.copyOf(SagaCopyFormat.PHOTO_LIMIT)
        entries[photo] = entries[photo].copy(bytes = big)

        val read = readCopy(CopyFiles.zip(entries))

        assertEquals(
            SagaCopyFormat.PHOTO_LIMIT,
            read.adopted.values
                .first()
                .size,
        )
    }
}

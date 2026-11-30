package app.dadsaga.data.sagacopy

import app.dadsaga.application.SagaCopyError
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.FilterInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Kotlin only: the header is never trusted, and a deflated entry never inflates past its limit (ADR-0090 §4, §5). */
class EntryBytesTests {
    /** A deflated entry whose local header gives no size: ZipOutputStream writes a data descriptor after it. */
    private fun bomb(size: Int): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("saga.json"))
            val zeros = ByteArray(1024 * 1024)
            var left = size
            while (left > 0) {
                zip.write(zeros, 0, minOf(left, zeros.size))
                left -= zeros.size
            }
            zip.closeEntry()
        }
        return out.toByteArray()
    }

    @Test
    fun `given a deflated entry with no size in its header, when reading it, then one byte past its limit is read`() {
        val file = bomb(64 * 1024 * 1024)
        assertTrue(file.size < 1024 * 1024, "the bomb is small: ${file.size}")
        var inflated = 0L
        val zip =
            ZipInputStream(ByteArrayInputStream(file))
        val entry = zip.nextEntry
        assertEquals(-1L, entry.size)
        val counting =
            object : FilterInputStream(zip) {
                override fun read(
                    b: ByteArray,
                    off: Int,
                    len: Int,
                ): Int = super.read(b, off, len).also { if (it > 0) inflated += it }
            }

        assertThrows<EntryTooLargeException> { EntryBytes.read(counting, entry, 1000) }

        assertEquals(1001L, inflated)
    }

    @Test
    fun `given an entry at its limit, when reading it, then it is read whole with its SHA-256`() {
        val zip = ZipInputStream(ByteArrayInputStream(bomb(1000)))
        val entry = zip.nextEntry

        val read = EntryBytes.read(zip, entry, 1000)

        assertEquals(1000, read.bytes.size)
        assertEquals("541b3e9daa09b20bf85fa273e5cbd3e80185aa4ec298e765db87742b70138a53", read.sha256)
    }

    @Test
    fun `given a deflate bomb as saga json, when reading the copy, then it is damaged`() {
        val entries = CopyFiles.entries()
        val at = entries.index(SagaCopyFormat.SAGA_PATH)
        entries[at] =
            entries[at].copy(bytes = entries[at].bytes + ByteArray(SagaCopyFormat.SAGA_LIMIT) { ' '.code.toByte() })

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged)
    }

    @Test
    fun `given known bytes, when hashing them, then the hex is lowercase SHA-256`() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            EntryBytes.sha256("abc".toByteArray()),
        )
    }
}

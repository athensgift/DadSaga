package app.dadsaga.data.sagacopy

import app.dadsaga.application.SagaCopyError
import app.dadsaga.application.SagaCopyException
import app.dadsaga.domain.SagaCopy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.PushbackInputStream
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

/** Kotlin only: the ZIP itself, which the Swift core's Apple Archive has no counterpart for (ADR-0090 §1, §2, §5). */
class SagaCopyZipTests {
    private fun write(
        copy: SagaCopy,
        photo: suspend (String) -> ByteArray = { SagaCopyFixture.photo(it) },
    ): ByteArray =
        runBlocking {
            val out = ByteArrayOutputStream()
            SagaCopyZipWriter(SagaCopyFixture.APP).write(copy, out, photo, progress = {})
            out.toByteArray()
        }

    private fun assertWriteFails(copy: SagaCopy) {
        val thrown = assertThrows<SagaCopyException> { write(copy) }
        assertEquals(SagaCopyError.Failed, thrown.error)
    }

    @Test
    fun `given a copy, when writing it, then its first bytes are a stored mimetype entry naming the type`() {
        val file = CopyFiles.written()

        assertArrayEquals(byteArrayOf(0x50, 0x4B, 0x03, 0x04), file.copyOf(4))
        assertEquals(0, file[8].toInt() or file[9].toInt())
        assertEquals(0, file[28].toInt() or file[29].toInt(), "an extra field on mimetype")
        assertEquals("mimetype", String(file, 30, 8, Charsets.US_ASCII))
        assertEquals(SagaCopyFormat.MEDIA_TYPE, String(file, 38, SagaCopyFormat.MEDIA_TYPE.length, Charsets.US_ASCII))
    }

    @Test
    fun `given a copy, when writing it, then its entries come in order, photos stored, with no time or extra`() {
        val names = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(CopyFiles.written())).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                names += entry.name
                val stored = entry.name == "mimetype" || entry.name.startsWith("photos/")
                assertEquals(if (stored) ZipEntry.STORED else ZipEntry.DEFLATED, entry.method, entry.name)
                assertEquals(null, entry.extra, entry.name)
                assertEquals(java.time.LocalDateTime.of(2000, 1, 1, 0, 0), entry.timeLocal, entry.name)
            }
        }

        assertEquals(
            listOf("mimetype", "manifest.json", "saga.json") + SagaCopyFixture.photoIDs.map { "photos/$it.jpg" } +
                "checksums.json",
            names,
        )
    }

    @Test
    fun `given the phone in another time zone, when writing a copy, then its bytes are the same`() {
        val zone = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"))
            val far = CopyFiles.written()
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            assertArrayEquals(CopyFiles.written(), far)
        } finally {
            TimeZone.setDefault(zone)
        }
    }

    @Test
    fun `given a copy, when writing and reading it, then it comes back whole, its photos under the adopted ids`() {
        val read = readCopy(CopyFiles.written())

        val fixture = SagaCopyFixture.copy
        val adopted = read.adopted.keys.toList()
        assertEquals(
            fixture.copy(
                saga =
                    fixture.saga.replacingPhotoIDs(
                        fixture.saga.photoIDs
                            .zip(adopted)
                            .toMap(),
                    ),
            ),
            read.copy,
        )
    }

    @Test
    fun `given the manifest and checksums, when writing them, then they are compact JSON with sorted keys`() {
        val entries = CopyFiles.entries()

        assertEquals(
            """{"app":"1.0.0 (1)","formatVersion":1,"kind":"app.dadsaga.android-copy",""" +
                """"madeAt":"2026-01-16T18:53:20.500Z","photoCount":3}""",
            entries[1].bytes.toString(Charsets.UTF_8),
        )
        val sums = SagaCopyV1Json.checksums(entries.last().bytes)
        assertEquals(entries.dropLast(1).associate { it.name to CopyFiles.sha256(it.bytes) }, sums)
        assertTrue(
            entries
                .last()
                .bytes
                .toString(Charsets.UTF_8)
                .startsWith("""{"sha256":{"manifest.json":"""),
        )
    }

    @Test
    fun `given what the reader would refuse, when writing it, then it fails`() {
        val fixture = SagaCopyFixture.copy
        assertWriteFails(
            fixture.copy(saga = fixture.saga.copy(profile = fixture.saga.profile.copy(children = emptyList()))),
        )
        val events = fixture.saga.events
        assertWriteFails(
            fixture.copy(
                saga =
                    fixture.saga.copy(
                        events =
                            listOf(events[0].copy(photoIDs = listOf("photo"))) + events.drop(1),
                    ),
            ),
        )
        val thrown =
            assertThrows<SagaCopyException> { write(fixture) { ByteArray(SagaCopyFormat.PHOTO_LIMIT + 1) } }
        assertEquals(SagaCopyError.Failed, thrown.error)
    }

    @Test
    fun `given a birth day past year 9999, when writing, then it fails rather than write what it can't read`() {
        val fixture = SagaCopyFixture.copy
        val far =
            SagaCopyFixture.eleni.copy(
                birthDay =
                    app.dadsaga.domain.CalendarDay
                        .of(10_000, 1, 1),
            )
        val profile = fixture.saga.profile.copy(children = listOf(far, SagaCopyFixture.baby))

        assertWriteFails(fixture.copy(saga = fixture.saga.copy(profile = profile)))
    }

    @Test
    fun `given a saga of more values than the reader takes, when writing, then it fails`() {
        val fixture = SagaCopyFixture.copy
        val event = fixture.saga.events[1]
        val events = List(30_000) { event.copy(id = java.util.UUID.randomUUID()) }

        assertWriteFails(fixture.copy(saga = fixture.saga.copy(events = events)))
    }

    @Test
    fun `given a note with a lone surrogate, when writing, then it fails rather than write a question mark`() {
        val fixture = SagaCopyFixture.copy
        val events =
            fixture.saga.events.mapIndexed { index, event ->
                if (index ==
                    1
                ) {
                    event.copy(note = "a\uD83D")
                } else {
                    event
                }
            }

        assertWriteFails(fixture.copy(saga = fixture.saga.copy(events = events)))
    }

    @Test
    fun `given the photo source failing, when writing, then its error passes through unchanged`() {
        val failure = IOException("disk")

        val thrown = assertThrows<IOException> { write(SagaCopyFixture.copy) { throw failure } }

        assertSame(failure, thrown)
    }

    @Test
    fun `given a copy, when writing and reading it, then neither closes its stream, and progress ends at 1`() {
        var closed = false
        val out =
            object : ByteArrayOutputStream() {
                override fun close() {
                    closed = true
                }
            }
        val written = mutableListOf<Double>()
        runBlocking {
            SagaCopyZipWriter(
                SagaCopyFixture.APP,
            ).write(SagaCopyFixture.copy, out, { SagaCopyFixture.photo(it) }, written::add)
        }
        assertFalse(closed)
        assertEquals(listOf(0.25, 0.5, 0.75, 1.0), written)

        val input =
            object : FilterInputStream(ByteArrayInputStream(out.toByteArray())) {
                override fun close() {
                    closed = true
                }
            }
        val read = mutableListOf<Double>()
        runBlocking { SagaCopyZipReader.read(input, { "X$it" }, read::add) }
        assertFalse(closed)
        assertEquals(listOf(0.25, 0.5, 0.75, 1.0), read)
    }

    /** `ZipInputStream` takes an `EOFException` at a header for the end of the file; the input's own isn't. */
    @Test
    fun `given the input failing with an EOFException at an entry's header, when reading, then it passes through`() {
        val file = CopyFiles.written()
        // The second photo's header: the entry before it is stored, so nothing has read ahead of it.
        val header = CopyFiles.localHeader(file, "photos/${SagaCopyFixture.photoIDs[1]}.jpg")
        val failure = java.io.EOFException("unplugged")
        val input =
            object : InputStream() {
                private var position = 0

                override fun read(): Int = if (position < header) file[position++].toInt() and 0xFF else throw failure

                override fun read(
                    b: ByteArray,
                    off: Int,
                    len: Int,
                ): Int {
                    if (position >= header) throw failure
                    val count = minOf(len, header - position)
                    file.copyInto(b, off, position, position + count)
                    position += count
                    return count
                }
            }

        val thrown = assertThrows<java.io.EOFException> { runBlocking { SagaCopyZipReader.read(input, { "X" }, {}) } }

        assertSame(failure, thrown)
    }

    @Test
    fun `given the photo source failing, when writing, then nothing more is written after it`() {
        val out = ByteArrayOutputStream()
        var asked = 0

        assertThrows<IOException> {
            runBlocking {
                SagaCopyZipWriter(SagaCopyFixture.APP).write(
                    SagaCopyFixture.copy,
                    out,
                    { if (asked++ == 1) throw IOException("gone") else SagaCopyFixture.photo(it) },
                    {},
                )
            }
        }

        val file = out.toByteArray()
        val centralDirectory =
            (0 until file.size - 3).any {
                file[it] == 0x50.toByte() && file[it + 1] == 0x4B.toByte() &&
                    file[it + 2] == 1.toByte()
            }
        assertFalse(centralDirectory, "a central directory was written after the failure")
    }

    @Test
    fun `given the input failing, when reading, then its error passes through unchanged`() {
        val file = CopyFiles.written()
        val failure = IOException("unplugged")
        val input =
            object : InputStream() {
                private var position = 0

                override fun read(): Int =
                    if (position <
                        file.size / 2
                    ) {
                        file[position++].toInt() and 0xFF
                    } else {
                        throw failure
                    }
            }

        val thrown = assertThrows<IOException> { runBlocking { SagaCopyZipReader.read(input, { "X" }, {}) } }

        assertSame(failure, thrown)
    }

    @Test
    fun `given adopt failing, when reading, then its error passes through unchanged`() {
        val failure = IllegalStateException("full")

        val thrown =
            assertThrows<IllegalStateException> {
                runBlocking { SagaCopyZipReader.read(ByteArrayInputStream(CopyFiles.written()), { throw failure }, {}) }
            }

        assertSame(failure, thrown)
    }

    @Test
    fun `given the reading cancelled, when a photo was adopted, then it stops before the next`() {
        var adopted = 0
        assertThrows<CancellationException> {
            runBlocking {
                coroutineScope {
                    val reading =
                        async(start = CoroutineStart.UNDISPATCHED) {
                            SagaCopyZipReader.read(
                                ByteArrayInputStream(CopyFiles.written()),
                                adopt = {
                                    adopted++
                                    this@coroutineScope.cancel()
                                    "X"
                                },
                                progress = {},
                            )
                        }
                    reading.await()
                }
            }
        }
        assertEquals(1, adopted)
    }

    @Test
    fun `given a file cut inside its central directory, when reading it, then it opens, all it holds arrived`() {
        val file = CopyFiles.written()

        val read = readCopy(file.copyOf(CopyFiles.centralDirectory(file) + 10))

        assertEquals(3, read.adopted.size)
    }

    @Test
    fun `given part of the marker, when reading, then the copy is cut short, and given others not a copy`() {
        val file = CopyFiles.written()
        for (length in listOf(4, 20, 30, 34, 38, 60)) assertRefused(file.copyOf(length), SagaCopyError.Incomplete)
        assertRefused(byteArrayOf(0x50, 0x4B, 0x05, 0x06), SagaCopyError.NotACopy)
        val other = file.copyOf(60).also { it[45] = 'x'.code.toByte() }
        assertRefused(other, SagaCopyError.NotACopy)
    }

    @Test
    fun `given a file starting pbz, when reading its start, then an iPhone's copy, every byte given back`() {
        for (file in listOf("pbz".toByteArray(), "pbze".toByteArray() + ByteArray(100) { it.toByte() })) {
            val head = PushbackInputStream(ByteArrayInputStream(file), CopyStart.MOST_READ)

            assertEquals(CopyStart.IPHONE_COPY, CopyStart.of(head))
            assertArrayEquals(file, head.readAllBytes())
        }
    }

    @Test
    fun `given an Android copy or less than pbz, when reading its start, then neither is taken for an iPhone's`() {
        val copy = CopyFiles.written()
        val head = PushbackInputStream(ByteArrayInputStream(copy), CopyStart.MOST_READ)

        assertEquals(CopyStart.ANDROID_COPY, CopyStart.of(head))
        assertArrayEquals(copy, head.readAllBytes())
        assertEquals(
            CopyStart.OTHER,
            CopyStart.of(PushbackInputStream(ByteArrayInputStream("pb".toByteArray()), CopyStart.MOST_READ)),
        )
    }
}

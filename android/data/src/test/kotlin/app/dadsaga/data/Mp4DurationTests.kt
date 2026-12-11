package app.dadsaga.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream

/** [Mp4Duration] on box trees built here, byte by byte: the tracks' own durations are checked against them. */
class Mp4DurationTests {
    @Test
    fun `given a sound track with a 32-bit header, when reading, then it lasts its duration over its timescale`() {
        val file = box("ftyp", ByteArray(8)) + box("moov", track("soun", header(44_100, 6_174_000)))

        assertEquals(140.0, Mp4Duration.seconds(file))
    }

    @Test
    fun `given a sound track with a 64-bit header, when reading, then its wider duration is read`() {
        val long = 3L * Int.MAX_VALUE
        val file = box("moov", track("soun", header(48_000, long, wide = true)))

        assertEquals(long / 48_000.0, Mp4Duration.seconds(file))
    }

    @Test
    fun `given a picture track before the sound, when reading, then the sound's length is the answer`() {
        val tracks = track("vide", header(30, 90)) + track("soun", header(44_100, 22_050))
        val file = box("moov", box("mvhd", ByteArray(100)) + tracks)

        assertEquals(0.5, Mp4Duration.seconds(file))
    }

    @Test
    fun `given picture and sound tracks, when counting, then only the sound tracks are counted`() {
        val sound = track("soun", header(44_100, 22_050))

        assertEquals(2, Mp4Duration.soundTracks(box("moov", track("vide", header(30, 90)) + sound + sound)))
        assertEquals(1, Mp4Duration.soundTracks(box("moov", sound)))
        assertEquals(0, Mp4Duration.soundTracks(box("moov", track("vide", header(30, 90)))))
    }

    @Test
    fun `given a file with no sound track, or no tracks, when reading, then there is no length`() {
        assertNull(Mp4Duration.seconds(box("moov", track("vide", header(30, 90)))))
        assertNull(Mp4Duration.seconds(box("ftyp", ByteArray(8)) + box("mdat", ByteArray(64))))
        assertNull(Mp4Duration.seconds(ByteArray(0)))
    }

    @Test
    fun `given a box sized in 64 bits and one that runs to the end, when reading, then both are stepped through`() {
        val media = bytes { writeInt(1) } + "mdat".toByteArray() + bytes { writeLong(16L + 32) } + ByteArray(32)
        val moov = box("moov", track("soun", header(1_000, 2_500)))
        val toTheEnd = bytes { writeInt(0) } + "moov".toByteArray() + moov.drop(8)

        assertEquals(2.5, Mp4Duration.seconds(media + moov))
        assertEquals(2.5, Mp4Duration.seconds(media + toTheEnd))
    }

    @Test
    fun `given a box that runs past the file, when reading, then it is refused`() {
        val file = box("moov", track("soun", header(1_000, 2_500)))

        assertThrows<IllegalArgumentException> { Mp4Duration.seconds(file.copyOf(file.size - 4)) }
        assertThrows<IllegalArgumentException> { Mp4Duration.seconds(bytes { writeInt(4) } + "moov".toByteArray()) }
    }

    private fun track(
        handler: String,
        mediaHeader: ByteArray,
    ): ByteArray {
        val handlerBox = box("hdlr", ByteArray(8) + handler.toByteArray() + ByteArray(12))
        return box("trak", box("tkhd", ByteArray(84)) + box("mdia", mediaHeader + handlerBox))
    }

    private fun header(
        timescale: Int,
        duration: Long,
        wide: Boolean = false,
    ): ByteArray =
        box(
            "mdhd",
            bytes {
                writeInt(if (wide) 1 shl 24 else 0)
                if (wide) {
                    writeLong(0)
                    writeLong(0)
                    writeInt(timescale)
                    writeLong(duration)
                } else {
                    writeInt(0)
                    writeInt(0)
                    writeInt(timescale)
                    writeInt(duration.toInt())
                }
                writeInt(0)
            },
        )

    private fun box(
        type: String,
        payload: ByteArray,
    ): ByteArray = bytes { writeInt(payload.size + 8) } + type.toByteArray(Charsets.ISO_8859_1) + payload

    private fun bytes(write: DataOutputStream.() -> Unit): ByteArray =
        ByteArrayOutputStream().also { DataOutputStream(it).write() }.toByteArray()

    private fun ByteArray.drop(count: Int): ByteArray = copyOfRange(count, size)
}

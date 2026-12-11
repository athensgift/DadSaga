package app.dadsaga.data

import java.nio.ByteBuffer

/**
 * How long an MP4 file's sound lasts, read from its boxes on the JVM, where there is no `MediaExtractor`: the media
 * header (`moov/trak/mdia/mdhd`) of the first track whose handler is sound. Test-only (ADR-0121 §4).
 */
internal object Mp4Duration {
    /** `null` when the file has no sound track; throws for a box that runs past its parent. */
    fun seconds(file: ByteArray): Double? {
        val bytes = ByteBuffer.wrap(file)
        val tracks = bytes.boxes(0, file.size).named("moov").flatMap { bytes.boxes(it).named("trak") }
        return tracks.flatMap { bytes.boxes(it).named("mdia") }.firstNotNullOfOrNull { media ->
            val inside = bytes.boxes(media)
            val handler = inside.named("hdlr").firstOrNull()?.let { bytes.text(it.start + HANDLER_TYPE) }
            val header = inside.named("mdhd").firstOrNull()
            header?.takeIf { handler == "soun" }?.let { bytes.duration(it) }
        }
    }

    /** How many of the file's tracks are sound. */
    fun soundTracks(file: ByteArray): Int {
        val bytes = ByteBuffer.wrap(file)
        val tracks = bytes.boxes(0, file.size).named("moov").flatMap { bytes.boxes(it).named("trak") }
        return tracks.flatMap { bytes.boxes(it).named("mdia") }.count { media ->
            val handler = bytes.boxes(media).named("hdlr").firstOrNull()
            handler != null && bytes.text(handler.start + HANDLER_TYPE) == "soun"
        }
    }

    /** A box's payload, between [start] and [end]. */
    private class Box(
        val type: String,
        val start: Int,
        val end: Int,
    )

    private fun List<Box>.named(type: String) = filter { it.type == type }

    private fun ByteBuffer.boxes(parent: Box) = boxes(parent.start, parent.end)

    /** A size of 1 has the real size in the eight bytes after the type; a size of 0 runs to the parent's end. */
    private fun ByteBuffer.boxes(
        from: Int,
        to: Int,
    ): List<Box> {
        val found = mutableListOf<Box>()
        var at = from
        while (at + HEADER <= to) {
            val short = getInt(at).toUInt().toLong()
            val header = if (short == 1L) HEADER + Long.SIZE_BYTES else HEADER
            val size =
                when (short) {
                    1L -> getLong(at + HEADER)
                    0L -> (to - at).toLong()
                    else -> short
                }
            require(size >= header && size <= to - at) { "A box of $size bytes at $at, in one that ends at $to" }
            found += Box(text(at + Int.SIZE_BYTES), at + header, at + size.toInt())
            at += size.toInt()
        }
        return found
    }

    /** Version 0 has 32-bit times and duration, version 1 has 64-bit ones; the timescale is 32 bits in both. */
    private fun ByteBuffer.duration(header: Box): Double {
        val wide = get(header.start).toInt() == 1
        val times = Int.SIZE_BYTES + 2 * (if (wide) Long.SIZE_BYTES else Int.SIZE_BYTES)
        val timescale = getInt(header.start + times).toUInt().toLong()
        val at = header.start + times + Int.SIZE_BYTES
        val duration = if (wide) getLong(at) else getInt(at).toUInt().toLong()
        require(timescale > 0) { "A timescale of $timescale" }
        return duration.toDouble() / timescale
    }

    private fun ByteBuffer.text(at: Int) = String(ByteArray(Int.SIZE_BYTES) { get(at + it) }, Charsets.ISO_8859_1)

    /** A box's size and type. */
    private const val HEADER = 8

    /** In a handler box, after the version and flags and four bytes of zero. */
    private const val HANDLER_TYPE = 8
}

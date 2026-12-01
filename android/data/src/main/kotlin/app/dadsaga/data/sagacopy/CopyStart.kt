package app.dadsaga.data.sagacopy

import java.io.InputStream
import java.io.PushbackInputStream

/** What a file's first bytes say it is (ADR-0090 §5.1, ADR-0091 §3). */
internal enum class CopyStart {
    /** A ZIP whose first entry is a stored `mimetype` holding exactly [SagaCopyFormat.MEDIA_TYPE]. */
    ANDROID_COPY,

    /** iOS's copy: an LZFSE stream, which starts `pbz` (ADR-0057 §3). The two apps' copies don't cross (ADR-0084). */
    IPHONE_COPY,

    /** The file ends inside that first entry, everything before agreeing with it: a copy cut short. */
    CUT_SHORT,

    /** Anything else. */
    OTHER,
    ;

    companion object {
        private const val HEADER = 30
        private const val NAME_LENGTH_AT = 26
        private const val EXTRA_LENGTH_AT = 28
        private const val FLAGS_AT = 6
        private const val METHOD_AT = 8
        private const val COMPRESSED_SIZE_AT = 18
        private const val SIZE_AT = 22
        private const val ENCRYPTED = 0x1
        private const val DATA_DESCRIPTOR = 0x8
        private const val BYTE = 0xFF
        private const val BITS = 8
        private const val SHORT = 2
        private const val INT = 4
        private val signature = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
        private val lzfse = "pbz".toByteArray(Charsets.US_ASCII)
        private val name = SagaCopyFormat.MIMETYPE_PATH.toByteArray(Charsets.US_ASCII)
        private val type = SagaCopyFormat.mediaTypeBytes

        /** The most [of] reads, which is what the [PushbackInputStream] it reads must be able to take back. */
        const val MOST_READ = HEADER + 8 + 0xFFFF + 40

        /**
         * Reads the first local header by hand, then gives back every byte it read to [head], so the ZIP reader starts
         * from the file's first byte. An LZFSE stream is iOS's copy. Otherwise, what makes Android's: the signature,
         * method `STORED` with no data descriptor and no encryption, the name `mimetype`, its extra field skipped, and
         * content that is exactly the type, its sizes saying so.
         */
        fun of(head: PushbackInputStream): CopyStart {
            val read = mutableListOf<ByteArray>()
            try {
                return check(head, read)
            } finally {
                for (bytes in read.asReversed()) head.unread(bytes)
            }
        }

        @Suppress("ReturnCount")
        private fun check(
            head: InputStream,
            read: MutableList<ByteArray>,
        ): CopyStart {
            val header = head.readNBytes(HEADER).also(read::add)
            if (header.startsWith(lzfse)) return IPHONE_COPY
            val agreeing = header.startsWith(signature.copyOf(minOf(header.size, signature.size)))
            if (header.isEmpty() || !agreeing || !headerAgrees(header)) return OTHER
            if (header.size < HEADER) return CUT_SHORT
            val nameLength = header.short(NAME_LENGTH_AT)
            val extraLength = header.short(EXTRA_LENGTH_AT)
            if (nameLength != name.size) return OTHER
            val fileName = head.readNBytes(nameLength).also(read::add)
            if (!name.startsWith(fileName)) return OTHER
            if (fileName.size < nameLength) return CUT_SHORT
            val extra = head.readNBytes(extraLength).also(read::add)
            if (extra.size < extraLength) return CUT_SHORT
            val content = head.readNBytes(type.size).also(read::add)
            if (!type.startsWith(content)) return OTHER
            return if (content.size < type.size) CUT_SHORT else ANDROID_COPY
        }

        /** What the header holds as far as it goes: method, flags and sizes. */
        @Suppress("ReturnCount")
        private fun headerAgrees(header: ByteArray): Boolean {
            if (header.has(METHOD_AT, SHORT) && header.short(METHOD_AT) != 0) return false
            val flags = if (header.has(FLAGS_AT, SHORT)) header.short(FLAGS_AT) else 0
            if (flags and (ENCRYPTED or DATA_DESCRIPTOR) != 0) return false
            val sizes = listOf(COMPRESSED_SIZE_AT, SIZE_AT).filter { header.has(it, INT) }
            return sizes.all { header.int(it) == type.size.toLong() }
        }

        private fun ByteArray.has(
            at: Int,
            length: Int,
        ): Boolean = size >= at + length

        private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
            size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

        private fun ByteArray.short(at: Int): Int =
            (this[at].toInt() and BYTE) or ((this[at + 1].toInt() and BYTE) shl BITS)

        private fun ByteArray.int(at: Int): Long = short(at).toLong() or (short(at + SHORT).toLong() shl (SHORT * BITS))
    }
}

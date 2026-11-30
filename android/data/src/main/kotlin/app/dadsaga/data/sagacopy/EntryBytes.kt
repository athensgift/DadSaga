package app.dadsaga.data.sagacopy

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry

/** An entry past its limit: by the size its header declares, or by the bytes actually read (ADR-0090 §5). */
internal class EntryTooLargeException(
    path: String,
) : Exception("$path is past its limit")

/** One entry's bytes, read whole, and their SHA-256 in lowercase hex. */
internal class EntryBytes private constructor(
    val bytes: ByteArray,
    val sha256: String,
) {
    companion object {
        private const val BUFFER = 64 * 1024

        /**
         * Reads [entry] from [zip], which stands at its start. The header's size is never trusted: a declared size past
         * [limit] refuses the entry before it is read, and the bytes are counted as they come, one past [limit]
         * refusing it, so a deflated entry can never inflate further.
         */
        fun read(
            zip: InputStream,
            entry: ZipEntry,
            limit: Int,
        ): EntryBytes {
            if (entry.size > limit) throw EntryTooLargeException(entry.name)
            // Sized from the header when it gives one, so a large photo isn't held twice while the buffer grows.
            val out = ByteArrayOutputStream(if (entry.size >= 0) entry.size.toInt() + 1 else minOf(limit, BUFFER))
            val buffer = ByteArray(BUFFER)
            var total = 0L
            while (true) {
                val read = zip.read(buffer, 0, minOf(buffer.size.toLong(), limit + 1L - total).toInt())
                if (read < 0) break
                total += read
                if (total > limit) throw EntryTooLargeException(entry.name)
                out.write(buffer, 0, read)
            }
            return of(out.toByteArray())
        }

        fun of(bytes: ByteArray): EntryBytes = EntryBytes(bytes, sha256(bytes))

        private const val HEX = "0123456789abcdef"
        private const val NIBBLE = 4
        private const val LOW = 0xF

        /**
         * In lowercase hex. Not `java.util.HexFormat`, which is API 34, nor `format`, whose digits follow the locale.
         */
        fun sha256(bytes: ByteArray): String =
            buildString {
                for (byte in MessageDigest.getInstance("SHA-256").digest(bytes)) {
                    val value = byte.toInt()
                    append(HEX[(value shr NIBBLE) and LOW])
                    append(HEX[value and LOW])
                }
            }
    }
}

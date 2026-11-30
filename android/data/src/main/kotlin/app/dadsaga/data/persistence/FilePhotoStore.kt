package app.dadsaga.data.persistence

import app.dadsaga.application.PhotoStore
import app.dadsaga.application.StoredPhoto
import app.dadsaga.domain.uuidOrNull
import app.dadsaga.domain.uuidString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.BasicFileAttributes
import java.util.UUID

/**
 * `PhotoStore` that keeps photos as JPEG files in a folder of the app's private storage (ADR-0084 §4, ADR-0089).
 * Photos are made smaller on the way in: an entry needs a good picture, not the camera's full resolution (ADR-0016).
 * The folder is this store's alone (ADR-0087 §8): it lists only the `<UUID>.jpg` regular files it wrote.
 */
class FilePhotoStore internal constructor(
    /** Where the files live; made by the first save. */
    private val folder: Path,
    private val codec: PhotoCodec,
    /** The longest side of a stored photo, in pixels. */
    private val maxPixelSize: Int = StoredPhoto.LONGEST_SIDE,
) : PhotoStore {
    override suspend fun save(imageData: ByteArray): String =
        withContext(Dispatchers.IO) {
            // Decoded before any folder is made: something that isn't a photo leaves nothing behind.
            val jpeg = codec.jpeg(imageData, maxPixelSize) ?: throw PhotoFileException(PhotoFileError.NotAnImage)
            val id = UUID.randomUUID().uuidString
            Files.createDirectories(folder)
            writeWhole(jpeg, folder.resolve("$id$EXTENSION"))
            id
        }

    /** A stored photo no larger than asked is returned as it is, never as a JPEG of a JPEG (ADR-0042 §1). */
    override suspend fun thumbnail(
        id: String,
        maxPixelSize: Int,
    ): ByteArray? =
        withContext(Dispatchers.IO) {
            // No photo fits in less than a pixel, and Android's decoder throws on such a size.
            val file = fileOf(id)?.takeIf { maxPixelSize >= 1 && Files.isRegularFile(it, LinkOption.NOFOLLOW_LINKS) }
            try {
                file?.let {
                    val side = codec.longestSide(it)
                    if (side != null && side <= maxPixelSize) Files.readAllBytes(it) else codec.jpeg(it, maxPixelSize)
                }
            } catch (_: IOException) {
                null
            }
        }

    override suspend fun delete(id: String) {
        withContext(Dispatchers.IO) {
            try {
                fileOf(id)?.let { Files.deleteIfExists(it) }
            } catch (_: IOException) {
                // Left for the orphan sweep, as the port says.
            }
        }
    }

    /** Walks the folder without following links, deleting what it can; a file it leaves is named by nothing. */
    override suspend fun deleteAll() {
        withContext(Dispatchers.IO) {
            try {
                Files.walkFileTree(folder, Eraser)
            } catch (_: IOException) {
                // The next start over removes what is left (ADR-0030 §8).
            }
        }
    }

    override suspend fun storedPhotos(): List<StoredPhoto> =
        withContext(Dispatchers.IO) {
            val entries =
                try {
                    Files.newDirectoryStream(folder).use { it.toList() }
                } catch (_: NoSuchFileException) {
                    return@withContext emptyList()
                }
            // Anything else throws (a path that is no folder, a listing cut short), so a sweep never works from a
            // partial list (ADR-0048 §6).
            entries.mapNotNull(::storedPhoto)
        }

    /** `<UUID>.jpg`, a regular file, its id the name as written; its date read with its kind, or it's left out. */
    private fun storedPhoto(path: Path): StoredPhoto? {
        val name = path.fileName.toString()
        val id = name.removeSuffix(EXTENSION).takeIf { it != name && uuidOrNull(it) != null } ?: return null
        val attributes =
            try {
                Files.readAttributes(path, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
            } catch (_: IOException) {
                null
            }
        return attributes?.takeIf { it.isRegularFile }?.let { StoredPhoto(id, it.lastModifiedTime().toInstant()) }
    }

    /** An id is a UUID, as [save] makes it: anything else (a path, say) names no file, so nothing leaves the folder. */
    private fun fileOf(id: String): Path? = if (uuidOrNull(id) != null) folder.resolve("$id$EXTENSION") else null

    /**
     * Written to `<id>.jpg.part`, forced to disk, then renamed into place, so a photo is whole or absent. The `.part`
     * file is never listed, and goes when the move doesn't happen.
     */
    private fun writeWhole(
        jpeg: ByteArray,
        target: Path,
    ) {
        val part = folder.resolve("${target.fileName}$PART")
        var moved = false
        try {
            FileChannel.open(part, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use { channel ->
                val buffer = ByteBuffer.wrap(jpeg)
                while (buffer.hasRemaining()) channel.write(buffer)
                channel.force(true)
            }
            Files.move(part, target, StandardCopyOption.ATOMIC_MOVE)
            moved = true
        } finally {
            if (!moved) deleteQuietly(part)
        }
        forceQuietly(folder)
    }

    /**
     * The folder's entry for the rename, forced too: its entry's row is committed to disk, so its photo is (ADR-0089
     * §3). The photo is already whole in place, so a folder that can't be forced fails nothing.
     */
    private fun forceQuietly(directory: Path) {
        try {
            FileChannel.open(directory, StandardOpenOption.READ).use { it.force(true) }
        } catch (_: IOException) {
            // A file system that can't open a folder this way; the rename stands.
        }
    }

    private object Eraser : SimpleFileVisitor<Path>() {
        override fun visitFile(
            file: Path,
            attrs: BasicFileAttributes,
        ): FileVisitResult {
            deleteQuietly(file)
            return FileVisitResult.CONTINUE
        }

        // A missing folder ends here, as does an entry that can't be read: the walk goes on.
        override fun visitFileFailed(
            file: Path,
            exc: IOException,
        ): FileVisitResult = FileVisitResult.CONTINUE

        override fun postVisitDirectory(
            dir: Path,
            exc: IOException?,
        ): FileVisitResult {
            deleteQuietly(dir)
            return FileVisitResult.CONTINUE
        }
    }

    companion object {
        const val FOLDER_NAME = "MomentPhotos"
        private const val EXTENSION = ".jpg"
        private const val PART = ".part"

        /** The photos of entries, in `filesDir/MomentPhotos`: app-private, the `file` domain cloud backup excludes. */
        fun moments(filesDir: File): FilePhotoStore =
            FilePhotoStore(filesDir.toPath().resolve(FOLDER_NAME), AndroidPhotoCodec)

        private fun deleteQuietly(path: Path) {
            try {
                Files.deleteIfExists(path)
            } catch (_: IOException) {
                // Named by nothing; the next start over or the sweep's next run finds it.
            }
        }
    }
}

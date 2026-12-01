package app.dadsaga.data

import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

/**
 * Deletes [root] and everything in it that it can, never following a link out of it: a link is deleted, not what it
 * points to. A missing [root] deletes nothing. Never throws: what it leaves is named by nothing, and the next run finds
 * it. Blocking: called on the IO dispatcher.
 */
internal fun deleteTreeQuietly(root: Path) {
    try {
        Files.walkFileTree(root, Eraser)
    } catch (_: IOException) {
        // Left for the next run.
    }
}

/** Deletes [path] if it is there; a failure leaves it for the next run. */
internal fun deleteQuietly(path: Path) {
    try {
        Files.deleteIfExists(path)
    } catch (_: IOException) {
        // Named by nothing; the next start over or the sweep's next run finds it.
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

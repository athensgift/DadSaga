package app.dadsaga.data.sagacopy

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException
import java.nio.file.FileSystemException

/**
 * What a full disk looks like in Android's file errors (ADR-0091 §4): libcore's `ErrnoException` text, `java.nio`'s
 * `strerror` text, in the error or a cause. The real exceptions are checked on the emulator
 * (`SagaCopyFilesDeviceTests`).
 */
class DiskFullTests {
    @Test
    fun `given libcore's ENOSPC message, when checked, then the disk is full`() {
        assertTrue(isDiskFull(IOException("write failed: ENOSPC (No space left on device)")))
    }

    @Test
    fun `given java nio's message or a file system error's reason, when checked, then the disk is full`() {
        assertTrue(isDiskFull(IOException("No space left on device")))
        assertTrue(isDiskFull(FileSystemException("/data/copy", null, "No space left on device")))
    }

    @Test
    fun `given the full disk two causes deep, when checked, then the disk is full`() {
        val errno = Exception("write failed: ENOSPC (No space left on device)")

        assertTrue(isDiskFull(IOException("copy failed", IllegalStateException("closing", errno))))
    }

    @Test
    fun `given another failure, when checked, then the disk isn't full`() {
        assertFalse(isDiskFull(IOException("open failed: EACCES (Permission denied)")))
        assertFalse(isDiskFull(FileSystemException("/data/copy", null, "Permission denied")))
    }

    @Test
    fun `given no message anywhere, when checked, then the disk isn't full`() {
        assertFalse(isDiskFull(IOException()))
        assertFalse(isDiskFull(IOException(null, IOException())))
    }

    @Test
    fun `given causes that loop, when checked, then it ends, and the disk isn't full`() {
        val first = IOException("first")
        val second = IOException("second", first)
        first.initCause(second)

        assertFalse(isDiskFull(first))
    }
}

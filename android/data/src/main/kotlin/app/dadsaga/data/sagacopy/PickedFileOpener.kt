package app.dadsaga.data.sagacopy

import android.content.ContentResolver
import android.net.Uri
import app.dadsaga.application.PickedFile
import java.io.FileNotFoundException
import java.io.InputStream

/** Opens the file the dad picked, for reading once, front to back. Blocking: called on the IO dispatcher. */
internal fun interface PickedFileOpener {
    /** Throws an `IOException`, a `SecurityException` or another unchecked exception when it can't be opened. */
    fun open(file: PickedFile): InputStream
}

/**
 * The picked file read straight from its provider, never copied in first (ADR-0090 §5, ADR-0091 §3). Checked on the
 * emulator by `SagaCopyFilesDeviceTests`.
 */
internal class ContentResolverOpener(
    private val resolver: ContentResolver,
) : PickedFileOpener {
    override fun open(file: PickedFile): InputStream =
        resolver.openInputStream(Uri.parse(file.uri)) ?: throw FileNotFoundException("No stream for the picked file")
}

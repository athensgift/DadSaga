package app.dadsaga.data.files

import android.content.ContentResolver
import android.net.Uri
import app.dadsaga.application.PickedFile
import java.io.FileNotFoundException
import java.io.InputStream

/**
 * Opens the file the dad picked, for reading once, front to back: a copy to import, a photo to bring in (ADR-0103 §4).
 * Blocking: called on the IO dispatcher.
 */
internal fun interface PickedFileOpener {
    /** Throws an `IOException`, a `SecurityException` or another unchecked exception when it can't be opened. */
    fun open(file: PickedFile): InputStream
}

/**
 * The picked file read from its provider (ADR-0090 §5, ADR-0091 §3). Checked on the emulator by
 * `SagaCopyFilesDeviceTests` and `CachedIncomingPhotoFilesDeviceTests`.
 */
internal class ContentResolverOpener(
    private val resolver: ContentResolver,
) : PickedFileOpener {
    override fun open(file: PickedFile): InputStream =
        resolver.openInputStream(Uri.parse(file.uri)) ?: throw FileNotFoundException("No stream for the picked file")
}

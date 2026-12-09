package app.dadsaga.data.files

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import app.dadsaga.application.PickedFile
import java.io.FileNotFoundException
import java.io.OutputStream

/**
 * Writes the document the dad created in the system's file picker (ADR-0109 §8): a saved copy. Blocking: called on
 * the IO dispatcher.
 */
internal interface PickedFileSink {
    /** Opened to write from its start, truncating; throws an `IOException` or an unchecked exception when it can't. */
    fun open(file: PickedFile): OutputStream

    /** Deletes the document again after a failure or a cancel, best effort: never throws. */
    fun delete(file: PickedFile)
}

/**
 * The document written through its provider, the only Android code of saving a copy. Checked on the emulator by
 * `SagaCopyFilesDeviceTests`.
 */
internal class ContentResolverSink(
    private val resolver: ContentResolver,
) : PickedFileSink {
    override fun open(file: PickedFile): OutputStream =
        resolver.openOutputStream(Uri.parse(file.uri), "wt")
            ?: throw FileNotFoundException("No stream for the document")

    // A provider may refuse with any unchecked exception; the document is then the dad's to delete.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override fun delete(file: PickedFile) {
        try {
            DocumentsContract.deleteDocument(resolver, Uri.parse(file.uri))
        } catch (_: Exception) {
            // Best effort, as above.
        }
    }
}

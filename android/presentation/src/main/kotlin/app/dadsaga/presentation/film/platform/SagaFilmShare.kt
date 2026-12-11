package app.dadsaga.presentation.film.platform

import android.content.ClipData
import android.content.Intent
import android.net.Uri

/**
 * The system's share sheet for a made film (ADR-0123 §5): one `video/mp4` sent through the app's own `FileProvider`,
 * read once by the app the dad picks, which the grant lets read that one file and nothing else. Nothing is sent by the
 * app itself.
 */
object SagaFilmShare {
    const val MIME_TYPE = "video/mp4"

    /** The chooser for [film], the provider's Uri of the film's file, named [title] as the receiver shows it. */
    fun intent(
        film: Uri,
        title: String,
    ): Intent {
        val send =
            Intent(Intent.ACTION_SEND)
                .setType(MIME_TYPE)
                .putExtra(Intent.EXTRA_STREAM, film)
                .putExtra(Intent.EXTRA_TITLE, title)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // The chooser's own preview reads the film through the ClipData, so the grant reaches it too.
        send.clipData = ClipData.newRawUri(title, film)
        return Intent.createChooser(send, title)
    }
}

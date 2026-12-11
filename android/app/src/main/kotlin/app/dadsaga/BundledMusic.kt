package app.dadsaga

import android.content.res.AssetManager
import app.dadsaga.application.Soundtrack
import app.dadsaga.filmkit.MusicSource

/**
 * The bundled tracks as the film's writer reads them (ADR-0120 §4): each is an asset of the app, packaged from the
 * Swift core's `SagaMusic` folder in place and stored uncompressed, so it opens as a file descriptor with no copy.
 * In the app, not in `:data`: `:data` doesn't know the film's writer.
 */
internal class BundledMusic(
    private val assets: AssetManager,
) {
    /** [track]'s sound, opened each time the writer asks. A track that isn't bundled fails the film as unreadable. */
    fun source(track: Soundtrack): MusicSource = MusicSource { assets.openFd(track.audio) }
}

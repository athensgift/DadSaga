package app.dadsaga.data

import android.content.res.AssetManager
import app.dadsaga.application.Soundtrack
import app.dadsaga.application.SoundtrackRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream

/**
 * The film's bundled music: `soundtracks.json`, read from the folder the audio is in, the app's assets (ADR-0036 §8,
 * ADR-0120 §4). Read and validated on first use and kept, as [BundledContentRepository]: calls at the same time read
 * it once, and a read that throws isn't kept. A catalog that is missing, unreadable or refused throws its
 * [ContentDataError], as the Swift core's `BundledSoundtrackRepository` does. A track's [Soundtrack.audio] is its
 * file's name among the assets; whether that file is there is not checked here.
 */
class BundledSoundtrackRepository internal constructor(
    /** Opens a file of the music's folder by its name without `.json`, or `null` when there is none. */
    open: (resource: String) -> InputStream?,
) : SoundtrackRepository {
    constructor(assets: AssetManager) : this(
        { resource ->
            try {
                assets.open("$resource.json")
            } catch (_: IOException) {
                null
            }
        },
    )

    private val dataSource = JsonResourceDataSource(open)
    private val lock = Mutex()

    @Volatile
    private var soundtracks: List<Soundtrack>? = null

    override suspend fun fetchSoundtracks(): List<Soundtrack> =
        soundtracks ?: lock.withLock {
            soundtracks ?: withContext(Dispatchers.IO) { load() }.also { soundtracks = it }
        }

    private fun load(): List<Soundtrack> =
        dataSource
            .decode(RESOURCE) { it.toSoundtrackDto() }
            .map { it.toDomain() }
            .also { ContentValidator.validate(it) }

    private companion object {
        const val RESOURCE = "soundtracks"
    }
}

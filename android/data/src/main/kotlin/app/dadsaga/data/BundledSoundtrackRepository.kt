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
 * it once, and a read that throws isn't kept. As the Swift core's `BundledSoundtrackRepository`, it throws
 * [ContentDataError]: [ContentDataError.MissingResource] for a catalog that isn't there, and for a track whose file
 * isn't; [ContentDataError.Undecodable] for one that is malformed; the validator's errors for one it refuses. A
 * catalog whose read fails midway throws that [IOException] itself, as the content catalog's does. A track's
 * [Soundtrack.audio] is its file's name among the assets.
 */
class BundledSoundtrackRepository internal constructor(
    /** Opens a file of the music's folder by its name without `.json`, or `null` when there is none. */
    open: (resource: String) -> InputStream?,
    /** Whether the music's folder has a file of this full name, such as a track's audio. */
    private val has: (file: String) -> Boolean,
) : SoundtrackRepository {
    constructor(assets: AssetManager) : this(
        open = { resource ->
            try {
                assets.open("$resource.json")
            } catch (_: IOException) {
                null
            }
        },
        has = { file -> assets.list("")?.contains(file) == true },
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
            .map { dto -> dto.toDomain().also { if (!has(it.audio)) throw ContentDataError.MissingResource(it.audio) } }
            .also { ContentValidator.validate(it) }

    private companion object {
        const val RESOURCE = "soundtracks"
    }
}

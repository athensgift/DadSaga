package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import java.io.InputStream
import java.nio.file.Path
import kotlin.io.path.inputStream
import kotlin.io.path.isRegularFile

/**
 * The Swift core's music folder, read in place: the folder `:app` packages as its assets (ADR-0120 §4). Found from
 * the repository's root, which `contract/` is in.
 */
internal object SagaMusicFolder {
    val path: Path =
        checkNotNull(Contract.directory.toAbsolutePath().parent) { "contract/ has no folder above it" }
            .resolve("Packages/DadSagaKit/Sources/SagaMusic/Resources")

    /** A file of the folder by its full name, such as a track's audio. */
    fun file(name: String): Path = path.resolve(name)

    /** As `AssetManager` opens the catalog for [BundledSoundtrackRepository]: by its name without `.json`. */
    fun open(resource: String): InputStream? = file("$resource.json").takeIf { it.isRegularFile() }?.inputStream()

    fun repository() = BundledSoundtrackRepository(::open)
}

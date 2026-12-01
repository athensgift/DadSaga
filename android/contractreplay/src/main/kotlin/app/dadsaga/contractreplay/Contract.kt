package app.dadsaga.contractreplay

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.isRegularFile
import kotlin.io.path.name
import kotlin.io.path.readText

/** `contract/`, found through the system properties the `dadsaga.contract-replay` convention sets on the tests. */
object Contract {
    val directory: Path = Path.of(property("dadsaga.contract.directory"))

    /** `android/contract-pending.json`. */
    val pendingList: Path = Path.of(property("dadsaga.contract.pending"))

    fun file(path: String): Path = directory.resolve(path)

    fun text(path: String): String = file(path).readText(Charsets.UTF_8)

    /** Every file under `contract/`, by its path from there, sorted. Dot-files, such as Finder's, aren't its. */
    fun files(): List<String> =
        Files.walk(directory).use { paths ->
            paths
                .filter { it.isRegularFile() && !it.name.startsWith(".") }
                .map { directory.relativize(it).joinToString("/") }
                .toList()
                .sorted()
        }

    private fun property(name: String): String =
        System.getProperty(name) ?: error("$name is not set: the module must apply dadsaga.contract-replay.")
}

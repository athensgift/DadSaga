package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import app.dadsaga.domain.ContentCatalog
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.name

/**
 * The frozen fixture catalog in `contract/catalog/`, loaded the way the app loads the bundled content: through
 * [BundledContentLoader], so the same readers, mappers and validator read it.
 */
internal object ContractCatalog {
    /** The files the loader reads, without `.json`. */
    val resources = listOf("worlds", "quests", "bosses", "firsts", "heroes", "gear", "titles", "skills", "appearance")

    /**
     * [overlay] is a case's folder under `contract/content/`, e.g. `invalid/emptyTip`, whose resource files replace
     * the catalog's.
     */
    fun load(overlay: String? = null): ContentCatalog =
        BundledContentLoader.load(
            JsonResourceDataSource { resource ->
                val replacement = overlay?.let { Contract.file("content/$it/$resource.json") }?.takeIf { it.exists() }
                val source = replacement ?: Contract.file("catalog/$resource.json")
                source.takeIf { it.exists() }?.let { Files.newInputStream(it) }
            },
        )

    /** The cases of `contract/content/<kind>/` (`invalid` or `valid`), by folder name, sorted, without dot-files. */
    fun cases(kind: String): List<String> = names(Contract.file("content/$kind")) { it.isDirectory() }

    /** The resource files a case holds, without `expected.json`. */
    fun files(overlay: String): List<String> = names(Contract.file("content/$overlay")) { it.name != "expected.json" }

    /** Whether a case's file is, byte for byte, the catalog's. */
    fun isUnchanged(
        file: String,
        overlay: String,
    ): Boolean {
        val catalogFile = Contract.file("catalog/$file")
        val bytes = Files.readAllBytes(Contract.file("content/$overlay/$file"))
        return catalogFile.exists() && bytes.contentEquals(Files.readAllBytes(catalogFile))
    }

    /** What a case's `expected.json` says: the error's code and its labels, every one a string. */
    fun expectedError(invalidCase: String): Map<String, String> =
        Json
            .parseToJsonElement(Contract.text("content/invalid/$invalidCase/expected.json"))
            .jsonObject
            .mapValues { (key, value) ->
                value.jsonPrimitive.also { check(it.isString) { "$key is not a string" } }.content
            }

    private fun names(
        folder: java.nio.file.Path,
        keep: (java.nio.file.Path) -> Boolean,
    ): List<String> =
        Files.list(folder).use { paths ->
            paths
                .filter { !it.name.startsWith(".") && keep(it) }
                .map { it.name }
                .toList()
                .sorted()
        }
}

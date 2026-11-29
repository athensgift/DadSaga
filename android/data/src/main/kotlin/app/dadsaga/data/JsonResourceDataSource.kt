package app.dadsaga.data

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream

/**
 * Reads the bundled content's JSON. The only place in the app that looks for the content's files.
 *
 * The files are Java resources of this module, at the root of the class path (`worlds.json`), packaged from the
 * Swift core's folder. They are read through the class loader, so no `Context` is needed.
 */
class JsonResourceDataSource internal constructor(
    /** Opens a content file by its name without `.json`, or `null` when there is none. */
    private val open: (resource: String) -> InputStream?,
) {
    /** Uses the content shipped inside this module. */
    constructor() : this({ JsonResourceDataSource::class.java.classLoader?.getResourceAsStream("$it.json") })

    /** A content file: a list of objects, each read by [read]. UTF-8, whatever the device's default is. */
    internal fun <T> decode(
        resource: String,
        read: (JsonFields) -> T,
    ): List<T> {
        val text =
            open(resource)?.use { it.readBytes().toString(Charsets.UTF_8) }
                ?: throw ContentDataError.MissingResource(resource)
        return read(text, read) ?: throw ContentDataError.Undecodable(resource)
    }

    /** `null` when the text isn't JSON, or isn't the JSON [read] asks for. */
    private fun <T> read(
        text: String,
        read: (JsonFields) -> T,
    ): List<T>? =
        try {
            val element = Json.parseToJsonElement(text)
            rejectDuplicateKeys(text)
            JsonFields.list(element.strict()).map(read)
        } catch (_: SerializationException) {
            null
        } catch (_: JsonReadException) {
            null
        }
}

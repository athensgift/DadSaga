package app.dadsaga.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.math.BigDecimal

/** A value the content's format doesn't allow where it was found. The data source turns it into `Undecodable`. */
internal class JsonReadException(
    message: String,
) : Exception(message)

/**
 * One JSON object of the content, read as strictly as the Swift core's `JSONDecoder` reads it
 * (`contract/README.md`, `undecodable`). kotlinx.serialization's own decoders take `"31"` for a number and `"true"`
 * for a boolean, so every value goes through [string], [int] or [bool] here instead:
 * - a string is a quoted value, never a number or a boolean;
 * - a whole number is an unquoted number without a fraction: `31`, and `31.0` or `3.1e1` as Swift takes them, never
 *   `"31"`, `31.5` or `true`. It must fit Kotlin's `Int`: Swift's is wider, and no content comes near either;
 * - a boolean is `true` or `false`, never `1` or `"true"`.
 *
 * A key no reader asks for is ignored. An optional key may be missing or `null`; a required one may be neither.
 *
 * Below the values, the two parsers differ, and `contract/README.md` lists how: each difference found so far makes
 * one app's tests fail on the file, never both apps read it differently. A key twice in one object is refused
 * ([rejectDuplicateKeys]).
 */
internal class JsonFields(
    private val json: JsonObject,
) {
    fun string(key: String): String = required(key).string(key)

    fun optionalString(key: String): String? = optional(key)?.string(key)

    fun int(key: String): Int = required(key).int(key)

    fun optionalInt(key: String): Int? = optional(key)?.int(key)

    fun bool(key: String): Boolean = required(key).bool(key)

    fun optionalBool(key: String): Boolean? = optional(key)?.bool(key)

    fun strings(key: String): List<String> = required(key).array(key).map { it.string(key) }

    fun optionalStrings(key: String): List<String>? = optional(key)?.array(key)?.map { it.string(key) }

    fun <T> item(
        key: String,
        read: (JsonFields) -> T,
    ): T = read(required(key).fields(key))

    fun <T> optionalItem(
        key: String,
        read: (JsonFields) -> T,
    ): T? = optional(key)?.let { read(it.fields(key)) }

    fun <T> items(
        key: String,
        read: (JsonFields) -> T,
    ): List<T> = required(key).array(key).map { read(it.fields(key)) }

    private fun optional(key: String): JsonElement? = json[key]?.takeUnless { it is JsonNull }

    private fun required(key: String): JsonElement = optional(key) ?: throw JsonReadException("$key is missing")

    companion object {
        /** A content file: a list of objects. */
        fun list(element: JsonElement): List<JsonFields> = element.array("the file").map { it.fields("the file") }

        /** A file that is one object, such as a copy's `saga.json`. */
        fun of(element: JsonElement): JsonFields = element.fields("the file")
    }
}

/**
 * [text] parsed, every value in it JSON ([strict]) and no key twice in one object ([rejectDuplicateKeys]). Throws
 * kotlinx.serialization's `SerializationException` for text that isn't JSON, and [JsonReadException] for the rest.
 */
internal fun parseStrictJson(text: String): JsonElement {
    val element = Json.parseToJsonElement(text)
    rejectDuplicateKeys(text)
    return element.strict()
}

private val jsonNumber = Regex("""-?(0|[1-9]\d*)(\.\d+)?([eE][+-]?\d+)?""")

/**
 * This value when everything in it is JSON. kotlinx.serialization's parser takes any unquoted word for a value
 * (`abc`, `TRUE`, `01`), and a reader only refuses the ones it reads; the Swift core refuses the whole file.
 */
internal fun JsonElement.strict(): JsonElement {
    when (this) {
        is JsonObject -> values.forEach { it.strict() }
        is JsonArray -> forEach { it.strict() }
        is JsonNull -> Unit
        is JsonPrimitive -> if (!isJsonValue()) throw JsonReadException("$content is not JSON")
    }
    return this
}

private fun JsonPrimitive.isJsonValue(): Boolean =
    isString || content == "true" || content == "false" || jsonNumber.matches(content)

private fun JsonElement.fields(key: String): JsonFields =
    JsonFields(this as? JsonObject ?: throw JsonReadException("$key is not an object"))

private fun JsonElement.array(key: String): JsonArray =
    this as? JsonArray ?: throw JsonReadException("$key is not a list")

/** The value when it is written without quotes: a number, `true` or `false`. */
private fun JsonElement.unquoted(): String? =
    (this as? JsonPrimitive)
        ?.takeUnless {
            it.isString || it is JsonNull
        }?.content

private fun JsonElement.string(key: String): String =
    (this as? JsonPrimitive)?.takeIf { it.isString }?.content ?: throw JsonReadException("$key is not a string")

private fun JsonElement.int(key: String): Int =
    try {
        BigDecimal(unquoted() ?: throw JsonReadException("$key is not a number")).intValueExact()
    } catch (_: NumberFormatException) {
        throw JsonReadException("$key is not a number")
    } catch (_: ArithmeticException) {
        throw JsonReadException("$key is not a whole number")
    }

private fun JsonElement.bool(key: String): Boolean =
    when (unquoted()) {
        "true" -> true
        "false" -> false
        else -> throw JsonReadException("$key is not true or false")
    }

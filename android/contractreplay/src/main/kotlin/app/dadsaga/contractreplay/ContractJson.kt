package app.dadsaga.contractreplay

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

// How a replay reads a recorded file and answers its cases, whatever the rule (`contract/README.md`).

/** The recorded file at [path] under `contract/`, parsed. */
fun Contract.json(path: String): JsonObject = Json.parseToJsonElement(text(path)).jsonObject

/** The cases of one section of a recorded file. */
fun JsonObject.cases(section: String): List<JsonObject> = getValue(section).jsonArray.map { it.jsonObject }

fun JsonObject.string(key: String): String? = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

fun JsonObject.requireString(key: String): String = requireNotNull(string(key)) { "No string $key in $this" }

fun JsonObject.int(key: String): Int? = (get(key) as? JsonPrimitive)?.takeUnless { it.isString }?.int

fun JsonObject.requireInt(key: String): Int = requireNotNull(int(key)) { "No number $key in $this" }

fun JsonObject.bool(key: String): Boolean = getValue(key).jsonPrimitive.boolean

/**
 * Where two parsed values first differ, as a path from the root, or `null` when they are equal. Key order and
 * whitespace mean nothing; array order, value types and missing keys do (`contract/README.md`).
 */
fun firstDifference(
    recorded: JsonElement,
    replayed: JsonElement,
    path: String = "$",
): String? =
    when {
        recorded == replayed -> {
            null
        }

        recorded is JsonObject && replayed is JsonObject -> {
            (recorded.keys + replayed.keys).sorted().firstNotNullOfOrNull { key ->
                val (old, new) = recorded[key] to replayed[key]
                when {
                    old == null -> "$path.$key: not in the recorded file, replayed as $new"
                    new == null -> "$path.$key: recorded as $old, missing from the replay"
                    else -> firstDifference(old, new, "$path.$key")
                }
            }
        }

        recorded is JsonArray && replayed is JsonArray && recorded.size == replayed.size -> {
            recorded.indices.firstNotNullOfOrNull { firstDifference(recorded[it], replayed[it], "$path[$it]") }
        }

        recorded is JsonArray && replayed is JsonArray -> {
            "$path: ${recorded.size} recorded, ${replayed.size} replayed"
        }

        else -> {
            "$path: recorded as $recorded, replayed as $replayed"
        }
    }

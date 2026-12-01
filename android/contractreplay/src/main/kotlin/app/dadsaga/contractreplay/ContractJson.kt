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
 * The case as the replay answers it: its [inputs] as recorded, then each of [answers]; a `null` answer is a missing
 * key, as the format writes one.
 */
fun JsonObject.answered(
    inputs: List<String>,
    vararg answers: Pair<String, JsonElement?>,
): JsonObject =
    JsonObject(
        inputs.mapNotNull { key -> get(key)?.let { key to it } }.toMap() +
            answers.mapNotNull { (key, value) -> value?.takeUnless { it == JsonNull }?.let { key to it } },
    )

fun json(value: String?): JsonElement? = value?.let(::JsonPrimitive)

fun json(value: Int?): JsonElement? = value?.let(::JsonPrimitive)

fun json(value: Boolean): JsonElement = JsonPrimitive(value)

fun json(values: List<String>): JsonElement = JsonArray(values.map(::JsonPrimitive))

/** A replay of one recorded file: each section's cases answered by [answer], the file compared as a whole. */
fun replayed(
    recorded: JsonObject,
    answer: (section: String, case: JsonObject) -> JsonObject,
): JsonObject =
    JsonObject(
        recorded.mapValues { (section, cases) ->
            JsonArray(cases.jsonArray.map { answer(section, it.jsonObject) })
        },
    )

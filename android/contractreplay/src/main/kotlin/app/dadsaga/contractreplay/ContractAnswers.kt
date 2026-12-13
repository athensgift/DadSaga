package app.dadsaga.contractreplay

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

// How a replay writes its answers to compare with a recorded file (`contract/README.md`).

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

/** An object's entries without the absent ones: a key Swift leaves out when it has no value. */
fun Map<String, JsonElement?>.filterNotNullValues(): Map<String, JsonElement> =
    mapNotNull { (key, value) -> value?.let { key to it } }.toMap()

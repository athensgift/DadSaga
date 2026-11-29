package app.dadsaga.data

import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.ChildAge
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
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * How the rule goldens write a value JSON has no type for (`contract/README.md`, "How each side compares"), and how a
 * replay reads a case and answers it.
 */
internal object ContractValues {
    /** A day written `yyyy-MM-dd`; a year below 0 has a minus. A day the calendar doesn't have fails. */
    fun day(text: String): CalendarDay {
        val negative = text.startsWith("-")
        val parts = text.removePrefix("-").split("-").map(String::toInt)
        require(parts.size == 3) { "Not a day: $text" }
        val year = if (negative) -parts[0] else parts[0]
        return requireNotNull(CalendarDay.of(year, parts[1], parts[2])) { "Not a day on the calendar: $text" }
    }

    fun text(day: CalendarDay): String {
        val digits = String.format(Locale.ROOT, "%04d-%02d-%02d", Math.abs(day.year), day.month, day.day)
        return if (day.year < 0) "-$digits" else digits
    }

    /** An instant written ISO 8601 in UTC with whole seconds. */
    fun instant(text: String): Instant = Instant.parse(text)

    fun text(instant: Instant): String {
        require(instant.nano == 0) { "A contract instant has whole seconds: $instant" }
        return instant.toString()
    }

    /** A time zone by its IANA identifier. Never `TimeZone.getTimeZone`, which reads an unknown one as GMT. */
    fun zone(identifier: String): ZoneId = ZoneId.of(identifier)

    /** An age written as `ageMonths`; a missing key is before the birth. */
    fun age(case: JsonObject): ChildAge = case.int("ageMonths")?.let(ChildAge::Months) ?: ChildAge.BeforeBirth
}

/** The recorded file at [path] under `contract/`, parsed. */
internal fun Contract.json(path: String): JsonObject = Json.parseToJsonElement(text(path)).jsonObject

/** The cases of one section of a recorded file. */
internal fun JsonObject.cases(section: String): List<JsonObject> = getValue(section).jsonArray.map { it.jsonObject }

internal fun JsonObject.string(key: String): String? = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

internal fun JsonObject.requireString(key: String): String = requireNotNull(string(key)) { "No string $key in $this" }

internal fun JsonObject.int(key: String): Int? = (get(key) as? JsonPrimitive)?.takeUnless { it.isString }?.int

internal fun JsonObject.requireInt(key: String): Int = requireNotNull(int(key)) { "No number $key in $this" }

internal fun JsonObject.bool(key: String): Boolean = getValue(key).jsonPrimitive.boolean

/**
 * The case as the replay answers it: its [inputs] as recorded, then each of [answers]; a `null` answer is a missing
 * key, as the format writes one.
 */
internal fun JsonObject.answered(
    inputs: List<String>,
    vararg answers: Pair<String, JsonElement?>,
): JsonObject =
    JsonObject(
        inputs.mapNotNull { key -> get(key)?.let { key to it } }.toMap() +
            answers.mapNotNull { (key, value) -> value?.takeUnless { it == JsonNull }?.let { key to it } },
    )

internal fun json(value: String?): JsonElement? = value?.let(::JsonPrimitive)

internal fun json(value: Int?): JsonElement? = value?.let(::JsonPrimitive)

internal fun json(value: Boolean): JsonElement = JsonPrimitive(value)

internal fun json(values: List<String>): JsonElement = JsonArray(values.map(::JsonPrimitive))

/** A replay of one recorded file: each section's cases answered by [answer], the file compared as a whole. */
internal fun replayed(
    recorded: JsonObject,
    answer: (section: String, case: JsonObject) -> JsonObject,
): JsonObject =
    JsonObject(
        recorded.mapValues { (section, cases) ->
            JsonArray(cases.jsonArray.map { answer(section, it.jsonObject) })
        },
    )

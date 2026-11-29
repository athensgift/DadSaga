package app.dadsaga.data

import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildAge
import app.dadsaga.domain.ChildEdit
import app.dadsaga.domain.ChildField
import app.dadsaga.domain.DadStanding
import app.dadsaga.domain.DadTitle
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.domain.FamilyFacts
import app.dadsaga.domain.Gender
import app.dadsaga.domain.JournalEntry
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkinTone
import app.dadsaga.domain.UserCalendar
import app.dadsaga.domain.Weekday
import app.dadsaga.domain.uuidString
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
import java.util.UUID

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

    /** An id as Swift writes it, uppercase. One written otherwise fails, so a golden can't hide the case trap. */
    fun uuid(text: String): UUID =
        UUID.fromString(text).also { require(it.uuidString == text) { "Not uppercase: $text" } }

    /** A case's calendar: its `zone` and `firstWeekday`, 1 = Sunday. */
    fun calendar(case: JsonObject): UserCalendar =
        UserCalendar(zone(case.requireString("zone")), Weekday.dayOfWeek(case.requireInt("firstWeekday")))

    /** A family written as its three facts. */
    fun family(case: JsonObject): FamilyFacts {
        val family = case.getValue("family").jsonObject
        return FamilyFacts(family.bool("hasPartner"), family.bool("hasOlderSibling"), family.bool("hasYoungerSibling"))
    }

    /** An event: its id, author, kind, content id, child, instant, note (a missing key is none) and photo ids. */
    fun event(case: JsonObject): ProgressEvent =
        ProgressEvent(
            id = uuid(case.requireString("id")),
            authorID = uuid(case.requireString("authorID")),
            kind = kind(case.requireString("kind"), case.requireString("contentID")),
            childID = uuid(case.requireString("childID")),
            date = instant(case.requireString("date")),
            note = case.string("note"),
            photoIDs = case.getValue("photoIDs").jsonArray.map { it.jsonPrimitive.content },
        )

    /** A kind written as `quest`, `boss` or `first`, and the content id as recorded. */
    fun kind(
        kind: String,
        contentID: String,
    ): ProgressEvent.Kind =
        when (kind) {
            "quest" -> ProgressEvent.Kind.Quest(contentID)
            "boss" -> ProgressEvent.Kind.Boss(contentID)
            "first" -> ProgressEvent.Kind.First(contentID)
            else -> error("Not a kind of event: $kind")
        }

    /** A kind's name, as [kind] reads it. */
    fun name(kind: ProgressEvent.Kind): String =
        when (kind) {
            is ProgressEvent.Kind.Quest -> "quest"
            is ProgressEvent.Kind.Boss -> "boss"
            is ProgressEvent.Kind.First -> "first"
        }

    /**
     * 64 bits as 16 lowercase hex digits, zero-padded. Never `Long.toString(16)`, which writes a minus before a set
     * sign bit.
     */
    fun hexText(bits: ULong): String = bits.toString(radix = 16).padStart(16, '0')

    /**
     * A fraction as the 16 hex digits of its IEEE 754 bits, compared exactly; never a decimal, which Java and Swift
     * write differently.
     */
    fun fractionText(value: Double): String = hexText(value.toRawBits().toULong())

    /** A player as a replay asks for one: by id alone, with no children, so a removed child's entries still count. */
    fun player(id: String): PlayerProfile = PlayerProfile(id = uuid(id), children = emptyList(), heroClassID = "h")

    /** A kept standing, `{titleID?, seenTitleID?}`. */
    fun kept(json: JsonObject): KeptStanding = KeptStanding(json.string("titleID"), json.string("seenTitleID"))

    fun json(kept: KeptStanding): JsonObject =
        JsonObject(emptyMap()).answered(
            emptyList(),
            "titleID" to json(kept.titleID),
            "seenTitleID" to json(kept.seenTitleID),
        )

    fun json(journal: JournalEntry): JsonObject =
        JsonObject(emptyMap()).answered(
            emptyList(),
            "eventID" to json(journal.eventID.uuidString),
            "date" to json(text(journal.date)),
            "note" to json(journal.note),
            "photoIDs" to json(journal.photoIDs),
        )

    /** A standing: its gear by slot, its news's gear in title order. */
    fun json(standing: DadStanding): JsonObject =
        JsonObject(emptyMap()).answered(
            emptyList(),
            "titleID" to json(standing.title?.id),
            "gearIDs" to json(standing.gear.map { it.id }),
            "news" to
                standing.news?.let { news ->
                    JsonObject(
                        mapOf("titleID" to JsonPrimitive(news.title.id), "gearIDs" to json(news.gear.map { it.id })),
                    )
                },
            "seenAfterUndoID" to json(standing.seenAfterUndo?.id),
            "titleToKeepID" to json(standing.titleToKeep?.id),
        )

    /**
     * An outfit, an object by skill: `{"choice": "automatic" | "hidden" | "item", "id"?}`. A missing skill is no
     * choice.
     */
    fun outfit(json: JsonObject): Outfit =
        Outfit(
            json.entries.associate { (skill, value) ->
                val choice = value.jsonObject
                checkNotNull(Skill.of(skill)) { "Not a skill: $skill" } to
                    when (val name = choice.requireString("choice")) {
                        "automatic" -> OutfitChoice.Automatic
                        "hidden" -> OutfitChoice.Hidden
                        "item" -> OutfitChoice.Item(choice.requireString("id"))
                        else -> error("Not a choice: $name")
                    }
            },
        )

    /** Titles given inline, `{id, order, minCards, minXP}`, each named `x`: the record holds no text. */
    fun titles(json: JsonArray): List<DadTitle> =
        json.map { it.jsonObject }.map {
            DadTitle(
                id = it.requireString("id"),
                order = it.requireInt("order"),
                minCards = it.requireInt("minCards"),
                minXP = it.requireInt("minXP"),
                name = LocalizedText("x", "x"),
            )
        }

    fun events(case: JsonObject): List<ProgressEvent> = case.cases("events").map(::event)

    /** An event as [event] reads it; a missing note is a missing key. */
    fun json(event: ProgressEvent): JsonObject =
        JsonObject(emptyMap()).answered(
            emptyList(),
            "id" to json(event.id.uuidString),
            "authorID" to json(event.authorID.uuidString),
            "kind" to json(name(event.kind)),
            "contentID" to json(event.kind.id),
            "childID" to json(event.childID.uuidString),
            "date" to json(text(event.date)),
            "note" to json(event.note),
            "photoIDs" to json(event.photoIDs),
        )

    /** A child: `{id, name, birthDay?, gender, skinTone}`, the gender and skin tone by raw value. */
    fun child(json: JsonObject): Child =
        Child(
            id = uuid(json.requireString("id")),
            name = json.requireString("name"),
            birthDay = json.string("birthDay")?.let(::day),
            gender = Gender.entries.single { it.rawValue == json.requireString("gender") },
            skinTone = SkinTone.entries.single { it.rawValue == json.requireString("skinTone") },
        )

    fun json(child: Child): JsonObject =
        JsonObject(emptyMap()).answered(
            emptyList(),
            "id" to json(child.id.uuidString),
            "name" to json(child.name),
            "birthDay" to json(child.birthDay?.let(::text)),
            "gender" to json(child.gender.rawValue),
            "skinTone" to json(child.skinTone.rawValue),
        )

    fun json(children: List<Child>): JsonArray = JsonArray(children.map(::json))

    /** A child's field by name, as Swift's `ChildField` has no raw value. */
    private val fieldNames =
        mapOf(
            ChildField.NAME to "name",
            ChildField.BIRTH_DAY to "birthDay",
            ChildField.GENDER to "gender",
            ChildField.SKIN_TONE to "skinTone",
        )

    /**
     * A family edit: `added` and `changed` in their order, `removedIDs` and each change's `fields` as sets, and a
     * missing `hasPartner` for the partner answer unchanged.
     */
    fun edit(json: JsonObject): FamilyEdit =
        FamilyEdit(
            added = json.cases("added").map(::child),
            removedIDs =
                json
                    .getValue("removedIDs")
                    .jsonArray
                    .map { uuid(it.jsonPrimitive.content) }
                    .toSet(),
            changed =
                json.cases("changed").map { change ->
                    val names = change.getValue("fields").jsonArray.map { it.jsonPrimitive.content }
                    val fields = names.map { name -> fieldNames.entries.single { it.value == name }.key }.toSet()
                    ChildEdit(child(change.getValue("child").jsonObject), fields)
                },
            hasPartner = (json["hasPartner"] as? JsonPrimitive)?.boolean,
        )

    /** A set written ascending: the ids by their uppercase string, the fields by name. */
    fun json(edit: FamilyEdit): JsonObject =
        JsonObject(emptyMap()).answered(
            emptyList(),
            "added" to json(edit.added),
            "removedIDs" to json(edit.removedIDs.map { it.uuidString }.sorted()),
            "changed" to
                JsonArray(
                    edit.changed.map { change ->
                        JsonObject(
                            mapOf(
                                "child" to json(change.child),
                                "fields" to json(change.fields.map { fieldNames.getValue(it) }.sorted()),
                            ),
                        )
                    },
                ),
            "hasPartner" to edit.hasPartner?.let { json(it) },
        )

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

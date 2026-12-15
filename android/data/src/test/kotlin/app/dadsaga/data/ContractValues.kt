package app.dadsaga.data

import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.bool
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.int
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.requireInt
import app.dadsaga.contractreplay.requireString
import app.dadsaga.contractreplay.string
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildAge
import app.dadsaga.domain.ChildEdit
import app.dadsaga.domain.ChildField
import app.dadsaga.domain.ChildLook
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
import app.dadsaga.domain.SagaOccasion
import app.dadsaga.domain.SagaPeriod
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkinTone
import app.dadsaga.domain.UserCalendar
import app.dadsaga.domain.Weekday
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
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

    /**
     * A child: `{id, name, birthDay?, gender, skinTone, hair?, hairColor?, accessory?, glasses?}`, the gender, skin
     * tone and look by raw value; a part of the look not chosen has no key.
     */
    fun child(json: JsonObject): Child =
        Child(
            id = uuid(json.requireString("id")),
            name = json.requireString("name"),
            birthDay = json.string("birthDay")?.let(::day),
            gender = Gender.entries.single { it.rawValue == json.requireString("gender") },
            skinTone = SkinTone.entries.single { it.rawValue == json.requireString("skinTone") },
            look =
                ChildLook(
                    hair = json.string("hair")?.let { raw -> ChildLook.Hair.entries.single { it.rawValue == raw } },
                    hairColor =
                        json.string("hairColor")?.let { raw ->
                            ChildLook.HairColor.entries.single { it.rawValue == raw }
                        },
                    accessory =
                        json.string("accessory")?.let { raw ->
                            ChildLook.Accessory.entries.single { it.rawValue == raw }
                        },
                    glasses =
                        json.string("glasses")?.let { raw -> ChildLook.Glasses.entries.single { it.rawValue == raw } },
                ),
        )

    fun json(child: Child): JsonObject =
        JsonObject(emptyMap()).answered(
            emptyList(),
            "id" to json(child.id.uuidString),
            "name" to json(child.name),
            "birthDay" to json(child.birthDay?.let(::text)),
            "gender" to json(child.gender.rawValue),
            "skinTone" to json(child.skinTone.rawValue),
            "hair" to json(child.look.hair?.rawValue),
            "hairColor" to json(child.look.hairColor?.rawValue),
            "accessory" to json(child.look.accessory?.rawValue),
            "glasses" to json(child.look.glasses?.rawValue),
        )

    fun strings(
        case: JsonObject,
        key: String,
    ): List<String> = case.getValue(key).jsonArray.map { it.jsonPrimitive.content }

    /** A case's own worlds, `{id, order, min?, max?, formerIDs}`: no `min` is before birth, no `max` open-ended. */
    fun worlds(case: JsonObject): List<World> {
        val text = LocalizedText("x", "x")
        return case.cases("worlds").map { world ->
            val span = world.int("min")?.let { WorldSpan.Months(it, world.int("max")) } ?: WorldSpan.BeforeBirth
            World(world.requireString("id"), world.requireInt("order"), text, text, span, strings(world, "formerIDs"))
        }
    }

    /** A film's period, `{kind, number?, worldID?}`. */
    fun period(json: JsonObject): SagaPeriod =
        when (val kind = json.requireString("kind")) {
            "year" -> SagaPeriod.Year(json.requireInt("number"))
            "world" -> SagaPeriod.World(json.requireString("worldID"))
            "everything" -> SagaPeriod.Everything
            else -> error("Not a period: $kind")
        }

    fun json(period: SagaPeriod): JsonObject {
        val (kind, value) =
            when (period) {
                is SagaPeriod.Year -> "year" to ("number" to json(period.number))
                is SagaPeriod.World -> "world" to ("worldID" to json(period.id))
                SagaPeriod.Everything -> "everything" to null
            }
        return JsonObject(emptyMap()).answered(emptyList(), "kind" to json(kind), *listOfNotNull(value).toTypedArray())
    }

    fun json(occasion: SagaOccasion): JsonObject {
        val kind =
            when (val kind = occasion.kind) {
                is SagaOccasion.Kind.Birthday -> listOf("kind" to json("birthday"), "years" to json(kind.years))
                is SagaOccasion.Kind.NewWorld -> listOf("kind" to json("newWorld"), "worldID" to json(kind.left.id))
            }
        return JsonObject(emptyMap()).answered(
            emptyList(),
            "id" to json(occasion.id),
            "answerIDs" to json(occasion.answerIDs.sorted()),
            "childID" to json(occasion.childID.uuidString),
            "date" to json(text(occasion.date)),
            "period" to json(occasion.period),
            *kind.toTypedArray(),
        )
    }

    fun json(children: List<Child>): JsonArray = JsonArray(children.map(::json))

    /** A child's field by name, as Swift's `ChildField` has no raw value. */
    private val fieldNames =
        mapOf(
            ChildField.NAME to "name",
            ChildField.BIRTH_DAY to "birthDay",
            ChildField.GENDER to "gender",
            ChildField.SKIN_TONE to "skinTone",
            ChildField.HAIR to "hair",
            ChildField.HAIR_COLOR to "hairColor",
            ChildField.ACCESSORY to "accessory",
            ChildField.GLASSES to "glasses",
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

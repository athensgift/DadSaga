package app.dadsaga.data.sagacopy

import app.dadsaga.data.JsonFields
import app.dadsaga.data.JsonReadException
import app.dadsaga.data.parseStrictJson
import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildLook
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.SagaCopy
import app.dadsaga.domain.Skill
import app.dadsaga.domain.StoredSaga
import app.dadsaga.domain.uuidOrNull
import app.dadsaga.domain.uuidString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.UUID

/** What every format's manifest has, read first so a newer format is refused before anything else is. */
internal data class SagaCopyManifestHead(
    val kind: String,
    val formatVersion: Int,
)

/** The manifest of formats 1 and 2, which differ only in `saga.json`. */
internal data class SagaCopyManifestV1(
    val formatVersion: Int,
    val madeAt: Instant,
    /** The versionName and versionCode that wrote it, such as `1.0.0 (7)`. */
    val app: String,
    /** How many `photos/` entries follow `saga.json`. */
    val photoCount: Int,
)

/** The dad's look as `saga.json` names it, in the names of the copy's format. */
internal data class SagaCopyLookNames(
    val hair: String,
    val hairColor: String,
    val beard: String,
    val glasses: String,
)

/**
 * Format 1's JSON (ADR-0090 §2, §3), written compact with sorted keys and no absent value, and read strictly: text that
 * isn't UTF-8, a key twice, a quoted number or a value format 1 has no name for throws [JsonReadException],
 * kotlinx.serialization's `SerializationException`, [SagaCopyNameException] or a `CharacterCodingException`, which the
 * reader turns into `Damaged`. An unknown key is ignored.
 *
 * Format 1 is FROZEN as 1.0 wrote it, and still written for a saga it can name whole (ADR-0131 §5). [SagaCopyV2Json]
 * takes from here what format 2 didn't change: the manifest, the checksums and all of `saga.json` but the looks.
 * So a change made here for format 2 must leave format 1's bytes as they are (`SagaCopyV1FixtureTests`).
 */
internal object SagaCopyV1Json {
    fun manifest(
        copy: SagaCopy,
        app: String,
        formatVersion: Int,
    ): ByteArray =
        encode(
            "app" to JsonPrimitive(app),
            "formatVersion" to JsonPrimitive(formatVersion),
            "kind" to JsonPrimitive(SagaCopyFormat.KIND),
            "madeAt" to JsonPrimitive(copy.madeAt.toString()),
            "photoCount" to JsonPrimitive(copy.saga.photoIDs.size),
        )

    /** `null` when the saga holds something format 1 has no name for: a look 1.0 didn't have (ADR-0131 §5). */
    @Suppress("ReturnCount")
    fun saga(copy: SagaCopy): ByteArray? {
        val profile = copy.saga.profile
        val look = profile.dadAppearance
        if ((profile.children + profile.removedChildren).any { it.look != ChildLook() }) return null
        return saga(
            copy,
            SagaCopyLookNames(
                hair = SagaCopyNamesV1.name(look.hair) ?: return null,
                hairColor = SagaCopyNamesV1.name(look.hairColor) ?: return null,
                beard = SagaCopyNamesV1.name(look.beard) ?: return null,
                glasses = SagaCopyNamesV1.name(look.glasses) ?: return null,
            ),
            childLook = { emptyList() },
        )
    }

    /** `saga.json` of either format: the dad's [look] by its names, and the keys [childLook] adds to each child. */
    fun saga(
        copy: SagaCopy,
        look: SagaCopyLookNames,
        childLook: (Child) -> List<Pair<String, JsonElement?>>,
    ): ByteArray {
        val profile = copy.saga.profile
        val hero =
            jsonObject(
                "beard" to JsonPrimitive(look.beard),
                "classID" to JsonPrimitive(profile.heroClassID),
                "glasses" to JsonPrimitive(look.glasses),
                "hair" to JsonPrimitive(look.hair),
                "hairColor" to JsonPrimitive(look.hairColor),
                "hasPartner" to JsonPrimitive(profile.hasPartner),
                "id" to JsonPrimitive(profile.id.uuidString),
                "skinTone" to JsonPrimitive(SagaCopyNamesV1.name(profile.dadSkinTone)),
            )
        val children =
            profile.children.map { child(it, removed = false, childLook(it)) } +
                profile.removedChildren.map { child(it, removed = true, childLook(it)) }
        val wardrobe =
            Skill.entries.mapNotNull { skill ->
                when (val choice = copy.saga.outfit.choice(skill)) {
                    OutfitChoice.Automatic -> {
                        null
                    }

                    OutfitChoice.Hidden -> {
                        jsonObject(
                            "choice" to JsonPrimitive("hidden"),
                            "skill" to JsonPrimitive(SagaCopyNamesV1.name(skill)),
                        )
                    }

                    is OutfitChoice.Item -> {
                        jsonObject(
                            "choice" to JsonPrimitive("item"),
                            "itemID" to JsonPrimitive(choice.id),
                            "skill" to JsonPrimitive(SagaCopyNamesV1.name(skill)),
                        )
                    }
                }
            }
        val kept = copy.saga.kept
        return encode(
            "answeredOccasionIDs" to JsonArray(copy.answeredOccasionIDs.sorted().map(::JsonPrimitive)),
            "children" to JsonArray(children),
            "entries" to JsonArray(copy.saga.events.map(::entry)),
            "hero" to hero,
            "standing" to
                jsonObject(
                    "seenTitleID" to kept.seenTitleID?.let(::JsonPrimitive),
                    "titleID" to kept.titleID?.let(::JsonPrimitive),
                ),
            "wardrobe" to JsonArray(wardrobe),
        )
    }

    fun checksums(sha256: Map<String, String>): ByteArray =
        encode("sha256" to jsonObject(*sha256.map { (path, hash) -> path to JsonPrimitive(hash) }.toTypedArray()))

    fun manifestHead(bytes: ByteArray): SagaCopyManifestHead {
        val fields = read(bytes)
        return SagaCopyManifestHead(kind = fields.string("kind"), formatVersion = fields.int("formatVersion"))
    }

    fun manifest(bytes: ByteArray): SagaCopyManifestV1 {
        val fields = read(bytes)
        return SagaCopyManifestV1(
            formatVersion = fields.int("formatVersion"),
            madeAt = instant(fields.string("madeAt")),
            app = fields.string("app"),
            photoCount = fields.int("photoCount"),
        )
    }

    fun saga(
        bytes: ByteArray,
        madeAt: Instant,
    ): SagaCopy =
        saga(
            bytes,
            madeAt,
            look = {
                DadAppearance(
                    hair = SagaCopyNamesV1.hair(it.hair),
                    hairColor = SagaCopyNamesV1.hairColor(it.hairColor),
                    beard = SagaCopyNamesV1.beard(it.beard),
                    glasses = SagaCopyNamesV1.glasses(it.glasses),
                )
            },
            childLook = { ChildLook() },
        )

    /** `saga.json` of either format: what its names for the dad's look mean, and the look it keeps for a child. */
    fun saga(
        bytes: ByteArray,
        madeAt: Instant,
        look: (SagaCopyLookNames) -> DadAppearance,
        childLook: (JsonFields) -> ChildLook,
    ): SagaCopy {
        val fields = read(bytes)
        val profile = fields.item("hero") { hero -> hero }
        val skinTone = SagaCopyNamesV1.skinTone(profile.string("skinTone"))
        val children = fields.items("children") { it }
        val family = children.filterNot { it.bool("removed") }.map { child(it).copy(look = childLook(it)) }
        val removed = children.filter { it.bool("removed") }.map { child(it).copy(look = childLook(it)) }
        val saga =
            StoredSaga(
                profile =
                    PlayerProfile(
                        id = uuid(profile.string("id")),
                        children = family,
                        heroClassID = profile.string("classID"),
                        dadSkinTone = skinTone,
                        dadAppearance =
                            look(
                                SagaCopyLookNames(
                                    hair = profile.string("hair"),
                                    hairColor = profile.string("hairColor"),
                                    beard = profile.string("beard"),
                                    glasses = profile.string("glasses"),
                                ),
                            ),
                        hasPartner = profile.bool("hasPartner"),
                        removedChildren = removed,
                    ),
                events = fields.items("entries", ::entry),
                outfit = outfit(fields.items("wardrobe") { it }),
                kept =
                    fields.item("standing") {
                        KeptStanding(
                            titleID = it.optionalString("titleID"),
                            seenTitleID = it.optionalString("seenTitleID"),
                        )
                    },
            )
        return SagaCopy(
            saga = saga,
            answeredOccasionIDs = fields.strings("answeredOccasionIDs").toSet(),
            madeAt = madeAt,
        )
    }

    /** The checksums by path: an object of strings under `sha256`. */
    fun checksums(bytes: ByteArray): Map<String, String> {
        val sums =
            (parse(bytes) as? JsonObject)?.get("sha256") as? JsonObject
                ?: throw JsonReadException("sha256 is not an object")
        return sums.mapValues { (path, hash) ->
            (hash as? JsonPrimitive)?.takeIf { it.isString }?.content
                ?: throw JsonReadException("$path is not a string")
        }
    }

    private fun child(
        child: Child,
        removed: Boolean,
        look: List<Pair<String, JsonElement?>>,
    ): JsonObject =
        jsonObject(
            "birthDay" to child.birthDay?.let { JsonPrimitive(SagaCopyNamesV1.name(it)) },
            "gender" to JsonPrimitive(SagaCopyNamesV1.name(child.gender)),
            "id" to JsonPrimitive(child.id.uuidString),
            "name" to JsonPrimitive(child.name),
            "removed" to JsonPrimitive(removed),
            "skinTone" to JsonPrimitive(SagaCopyNamesV1.name(child.skinTone)),
            *look.toTypedArray(),
        )

    private fun child(fields: JsonFields): Child =
        Child(
            id = uuid(fields.string("id")),
            name = fields.string("name"),
            birthDay = fields.optionalString("birthDay")?.let(SagaCopyNamesV1::day),
            gender = SagaCopyNamesV1.gender(fields.string("gender")),
            skinTone = SagaCopyNamesV1.skinTone(fields.string("skinTone")),
        )

    private fun entry(event: ProgressEvent): JsonObject =
        jsonObject(
            "author" to JsonPrimitive(event.authorID.uuidString),
            "childID" to JsonPrimitive(event.childID.uuidString),
            "contentID" to JsonPrimitive(event.kind.id),
            "date" to JsonPrimitive(event.date.toString()),
            "id" to JsonPrimitive(event.id.uuidString),
            "kind" to JsonPrimitive(SagaCopyNamesV1.name(event.kind)),
            "note" to event.note?.let(::JsonPrimitive),
            "photos" to JsonArray(event.photoIDs.map(::JsonPrimitive)),
        )

    private fun entry(fields: JsonFields): ProgressEvent =
        ProgressEvent(
            id = uuid(fields.string("id")),
            authorID = uuid(fields.string("author")),
            kind = SagaCopyNamesV1.kind(fields.string("kind"), contentID = fields.string("contentID")),
            childID = uuid(fields.string("childID")),
            date = instant(fields.string("date")),
            note = fields.optionalString("note"),
            photoIDs = fields.strings("photos"),
        )

    /** Each skill at most once; `hidden` without an item, `item` with one. Automatic is not written. */
    private fun outfit(wardrobe: List<JsonFields>): Outfit {
        val choices = mutableMapOf<Skill, OutfitChoice>()
        for (fields in wardrobe) {
            val skill = SagaCopyNamesV1.skill(fields.string("skill"))
            val itemID = fields.optionalString("itemID")
            val choice =
                when (fields.string("choice")) {
                    "hidden" -> OutfitChoice.Hidden.takeIf { itemID == null }
                    "item" -> itemID?.let(OutfitChoice::Item)
                    else -> null
                } ?: throw JsonReadException("${SagaCopyNamesV1.name(skill)} has no choice format 1 reads")
            if (choices.put(skill, choice) != null) throw JsonReadException("${SagaCopyNamesV1.name(skill)} twice")
        }
        return Outfit(choices)
    }

    private fun uuid(text: String): UUID = uuidOrNull(text) ?: throw JsonReadException("$text is not an id")

    /** Only `Instant.toString()`'s own text, which reads back the same: exact to the nanosecond, in UTC. */
    private fun instant(text: String): Instant {
        val instant =
            try {
                Instant.parse(text)
            } catch (_: DateTimeParseException) {
                null
            }
        return instant?.takeIf { it.toString() == text }
            ?: throw JsonReadException("$text is not a date format 1 writes")
    }

    private fun read(bytes: ByteArray): JsonFields = JsonFields.of(parse(bytes))

    /**
     * UTF-8 only: a byte that isn't throws, never a replacement character. Past [SagaCopyFormat.JSON_VALUE_LIMIT]
     * values it throws before any tree is built.
     */
    private fun parse(bytes: ByteArray): JsonElement {
        val text =
            Charsets.UTF_8
                .newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        checkValueCount(text)
        return parseStrictJson(text).also(::checkUnicode)
    }

    /** Throws [JsonReadException] when [text] holds more than [SagaCopyFormat.JSON_VALUE_LIMIT] values. */
    fun checkValueCount(text: String) {
        if (valueCount(text) > SagaCopyFormat.JSON_VALUE_LIMIT) throw JsonReadException("more than its values' limit")
    }

    /**
     * How many values [text] holds, an upper bound on its tree: counted outside strings, every container, and every
     * value after a `,` or `:`, so a key counts as one too.
     */
    fun valueCount(text: String): Int {
        var count = 1
        var inString = false
        var index = 0
        while (index < text.length) {
            val char = text[index]
            if (inString) {
                if (char == '\\') {
                    index++
                } else if (char == '"') {
                    inString = false
                }
            } else {
                when (char) {
                    '"' -> inString = true
                    ',', ':', '[', '{' -> count++
                }
            }
            index++
        }
        return count
    }

    /**
     * Throws [JsonReadException] for a key or string holding a lone surrogate, which an escape such as `\ud83d` gives
     * and the writer refuses: a copy that restores must export again (ADR-0090 §4).
     */
    private fun checkUnicode(element: JsonElement) {
        when (element) {
            is JsonObject -> {
                element.forEach { (key, value) ->
                    checkUnicode(key)
                    checkUnicode(value)
                }
            }

            is JsonArray -> {
                element.forEach(::checkUnicode)
            }

            is JsonPrimitive -> {
                if (element.isString) checkUnicode(element.content)
            }
        }
    }

    private fun checkUnicode(text: String) {
        var index = 0
        while (index < text.length) {
            val char = text[index]
            val paired = index + 1 < text.length && char.isHighSurrogate() && text[index + 1].isLowSurrogate()
            if (char.isSurrogate() && !paired) throw JsonReadException("a lone surrogate")
            index += if (paired) 2 else 1
        }
    }

    /** UTF-8, a lone surrogate throwing rather than becoming `?`. */
    private fun encode(vararg fields: Pair<String, JsonElement?>): ByteArray {
        val text = Json.encodeToString(JsonElement.serializer(), jsonObject(*fields))
        val bytes =
            Charsets.UTF_8
                .newEncoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .encode(CharBuffer.wrap(text))
        return ByteArray(bytes.remaining()).also(bytes::get)
    }

    /** Keys sorted, absent values left out. */
    private fun jsonObject(vararg fields: Pair<String, JsonElement?>): JsonObject =
        JsonObject(
            fields
                .mapNotNull { (key, value) -> value?.let { key to it } }
                .sortedBy { it.first }
                .toMap(),
        )
}

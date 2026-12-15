package app.dadsaga.data.sagacopy

import app.dadsaga.application.SagaCopyError
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.Gender
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.SagaCopy
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkinTone
import app.dadsaga.domain.StoredSaga
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.io.File
import java.time.Instant
import java.util.UUID

/**
 * The Swift core's `SagaCopyDamagedFilesTests`, where they test the file: files that aren't whole copies, and the
 * format's own rules, refused before any photo is handed on (ADR-0090 §5). "A file that isn't there" is in
 * `SagaCopyRefusedFilesTests`, the two `adopt` tests in `FilePhotoStoreTests`; "from before ids and authors" is here
 * as every required key; "unique columns" is SwiftData's, iOS only.
 */
class SagaCopyDamagedFilesTests {
    /** Every length, so the cuts inside the deflated manifest and saga, where the inflater reads ahead, are in. */
    @Test
    fun `given a copy cut short anywhere before its end, when reading it, then it isn't whole`() {
        val file = CopyFiles.written()

        // Photos adopted before the cut are the use case's to delete (`SagaCopyRefusedFilesTests`).
        for (length in 1 until CopyFiles.centralDirectory(file)) {
            assertRefused(file.copyOf(length), SagaCopyError.Incomplete, noPhoto = false)
        }
    }

    @Test
    fun `given a copy with a byte changed, when reading it, then it is refused`() {
        val file = CopyFiles.written()
        file[CopyFiles.centralDirectory(file) * 2 / 3] =
            (file[CopyFiles.centralDirectory(file) * 2 / 3].toInt() xor 0xFF).toByte()

        assertRefused(file, SagaCopyError.Incomplete, SagaCopyError.Damaged, noPhoto = false)
    }

    @Test
    fun `given a photo, an empty file or another ZIP, when reading it, then it isn't a copy`() {
        assertRefused(SagaCopyFixture.photo(SagaCopyFixture.photoIDs[0]), SagaCopyError.NotACopy)
        assertRefused(ByteArray(0), SagaCopyError.NotACopy)
        assertRefused(CopyFiles.zip(listOf(TestEntry("notes.txt", "hello".toByteArray()))), SagaCopyError.NotACopy)
        val entries = CopyFiles.entries()
        entries[0] = entries[0].copy(bytes = "application/epub+zip".toByteArray())
        assertRefused(CopyFiles.zip(entries), SagaCopyError.NotACopy)
    }

    @Test
    fun `given a manifest of another kind, when reading it, then it isn't a copy`() {
        val entries = CopyFiles.entries()
        entries.replace(
            SagaCopyFormat.MANIFEST_PATH,
        ) { it.replace("app.dadsaga.android-copy", "app.dadsaga.saga-copy") }

        assertRefused(CopyFiles.zip(entries), SagaCopyError.NotACopy)
    }

    @Test
    fun `given a copy from a newer format, when reading it, then it asks for an update and hands on no photo`() {
        val entries = CopyFiles.entries()
        val manifest = """{"formatVersion":3,"kind":"app.dadsaga.android-copy","somethingNew":true}"""
        entries[1] = entries[1].copy(bytes = manifest.toByteArray())

        assertRefused(CopyFiles.zip(entries), SagaCopyError.NewerFormat)
    }

    @ParameterizedTest
    @ValueSource(strings = ["0", "\"1\"", "1.5"])
    fun `given a format version below 1 or not a whole number, when reading it, then it is damaged`(version: String) {
        val entries = CopyFiles.entries()
        entries.replace(
            SagaCopyFormat.MANIFEST_PATH,
        ) { it.replace("\"formatVersion\":1", "\"formatVersion\":$version") }

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged)
    }

    @Test
    fun `given a copy whose checksums don't match, when reading it, then it is damaged`() {
        val entries = CopyFiles.entries()
        val photo = entries.firstPhoto()
        entries[photo] = entries[photo].copy(bytes = SagaCopyFixture.photo(SagaCopyFixture.photoIDs[2]))

        assertRefused(CopyFiles.zip(entries, recomputingChecksums = false), SagaCopyError.Damaged, noPhoto = false)
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "photos/../../escape.jpg", "photos/8D5B2B57-5E0B-4D4A-9F7B-3C3C3C3C3C3C.jpg", "manifest.json", "notes.txt",
            "/photos/11111111-1111-1111-1111-111111111111.jpg", "photos\\11111111-1111-1111-1111-111111111111.jpg",
            "PHOTOS/11111111-1111-1111-1111-111111111111.jpg", "photos/",
            "photos/11111111-1111-1111-1111-111111111111.jpg/",
            "photos/11111111-1111-1111-1111-111111111111.jpg\u0000",
        ],
    )
    fun `given an entry the copy doesn't name, a path out or a second manifest, when reading it, then it is damaged`(
        name: String,
    ) {
        val entries = CopyFiles.entries()
        entries.add(3, TestEntry(name, "x".toByteArray(), stored = true))

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged)
    }

    @Test
    fun `given a photo twice, when reading it, then it is damaged`() {
        val entries = CopyFiles.entries()
        entries.add(entries.firstPhoto(), entries[entries.firstPhoto()])

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged, noPhoto = false)
    }

    @Test
    fun `given a photo deflated, when reading it, then it is damaged`() {
        val entries = CopyFiles.entries()
        entries[entries.firstPhoto()] = entries[entries.firstPhoto()].copy(stored = false)

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged)
    }

    @Test
    fun `given a copy missing one of its photos, when reading it, then it is damaged`() {
        val entries = CopyFiles.entries()
        entries.removeAt(entries.firstPhoto())

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged, noPhoto = false)
    }

    @Test
    fun `given a manifest whose photo count is wrong, when reading it, then it is damaged before any photo`() {
        val entries = CopyFiles.entries()
        entries.replace(SagaCopyFormat.MANIFEST_PATH) { it.replace("\"photoCount\":3", "\"photoCount\":2") }

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged)
    }

    @Test
    fun `given an entry after the checksums, when reading it, then it is damaged`() {
        val entries = CopyFiles.entries()
        entries += TestEntry("notes.txt", "x".toByteArray())

        assertRefused(CopyFiles.zip(entries, recomputingChecksums = false), SagaCopyError.Damaged, noPhoto = false)
    }

    @Test
    fun `given the entries out of order, when reading it, then it is damaged`() {
        val entries = CopyFiles.entries()
        entries.add(1, entries.removeAt(2))

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged)
    }

    @Test
    fun `given a saga with an unknown hair style, when reading it, then it is damaged, never guessed`() {
        val entries = CopyFiles.entries()
        entries.replace(SagaCopyFormat.SAGA_PATH) { it.replace("\"hair\":\"long\"", "\"hair\":\"mohawk\"") }

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged)
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "\"hasPartner\":false|\"hasPartner\":\"false\"",
            "\"removed\":false|\"removed\":0",
            "\"birthDay\":\"2025-02-28\"|\"birthDay\":\"2025-02-30\"",
            "\"birthDay\":\"2025-02-28\"|\"birthDay\":\"+2025-02-28\"",
            "\"date\":\"2026-01-13T11:20:00Z\"|\"date\":\"2026-01-13T11:20:00.000Z\"",
            "\"date\":\"2026-01-13T11:20:00Z\"|\"date\":\"2026-01-13T13:20:00+02:00\"",
            "\"id\":\"AAAAAAAA-AAAA-AAAA-AAAA-AAAAAAAAAAAA\"|\"id\":\"1-1-1-1-1\"",
            "\"choice\":\"hidden\"|\"choice\":\"automatic\"",
            "\"choice\":\"hidden\",|\"choice\":\"hidden\",\"choice\":\"hidden\",",
            "\"skill\":\"play\"|\"skill\":\"care\"",
        ],
    )
    fun `given a saga with a value format 1 doesn't write, when reading it, then it is damaged`(change: String) {
        val (from, to) = change.split("|")
        val entries = CopyFiles.entries()
        entries.replace(SagaCopyFormat.SAGA_PATH) { it.replaceFirst(from, to) }

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged)
    }

    @ParameterizedTest
    @ValueSource(strings = ["hero|id", "entries|author", "children|removed", "entries|date", "hero|hasPartner"])
    fun `given a saga missing a required key, when reading it, then it is damaged`(path: String) {
        val (part, key) = path.split("|")
        val entries = CopyFiles.entries()
        entries.replace(SagaCopyFormat.SAGA_PATH) { text ->
            val saga = Json.parseToJsonElement(text).jsonObject.toMutableMap()
            saga[part] =
                when (val value = saga.getValue(part)) {
                    is JsonObject -> JsonObject(value - key)
                    else -> JsonArray(value.jsonArray.map { JsonObject(it.jsonObject - key) })
                }
            JsonObject(saga).toString()
        }

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged)
    }

    @Test
    fun `given a saga that isn't UTF-8, when reading it, then it is damaged`() {
        val entries = CopyFiles.entries()
        val at = entries.index(SagaCopyFormat.SAGA_PATH)
        val text = entries[at].bytes.toString(Charsets.UTF_8).replace("Μπέμπης", "Mpempis")
        val bytes = text.toByteArray(Charsets.UTF_8)
        // A lead byte with no continuation: no UTF-8 decoder reads it, and a lenient one makes it U+FFFD.
        bytes[
            text.toByteArray(Charsets.UTF_8).size - text.substringAfter("Mpempis").toByteArray(Charsets.UTF_8).size -
                7,
        ] =
            0xC3.toByte()
        entries[at] = entries[at].copy(bytes = bytes)

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged)
    }

    /** A saga that reads but for an ignored key of zeros: exactly at the limit it opens, one value past it doesn't. */
    @Test
    fun `given a saga one value past its limit, when reading it, then it is damaged, and at its limit it opens`() {
        fun withZeros(count: Int): ByteArray {
            val entries = CopyFiles.entries()
            entries.replace(SagaCopyFormat.SAGA_PATH) {
                "{\"zeros\":[" + List(count) { "0" }.joinToString(",") + "]," +
                    it.drop(1)
            }
            return CopyFiles.zip(entries)
        }
        val saga = CopyFiles.entries()[2].bytes.toString(Charsets.UTF_8)
        // Its colon, the array, the commas between the zeros and the one after them: count + 2 values more.
        val atLimit = SagaCopyFormat.JSON_VALUE_LIMIT - SagaCopyV1Json.valueCount(saga) - 2

        readCopy(withZeros(atLimit))
        assertRefused(withZeros(atLimit + 1), SagaCopyError.Damaged)
    }

    @Test
    fun `given a note full of commas, colons and brackets, when reading it, then none of them counts as a value`() {
        val note = "\\\",:[{".repeat(SagaCopyFormat.JSON_VALUE_LIMIT / 4)
        val fixture = SagaCopyFixture.copy
        val events =
            fixture.saga.events.mapIndexed { index, event ->
                if (index ==
                    1
                ) {
                    event.copy(note = note)
                } else {
                    event
                }
            }

        // An escaped quote doesn't end the string: counted as one, the note would leave its commas outside.
        assertEquals(1, SagaCopyV1Json.valueCount("\"a\\\",:[{\""))
        val read = readCopy(CopyFiles.written(fixture.copy(saga = fixture.saga.copy(events = events))))

        assertEquals(
            note,
            read.copy.saga.events[1]
                .note,
        )
    }

    @Test
    fun `given a saga nested a thousand deep, when reading it, then it is damaged`() {
        val entries = CopyFiles.entries()
        entries.replace(SagaCopyFormat.SAGA_PATH) {
            "{\"deep\":" + "[".repeat(1000) + "]".repeat(1000) + "," +
                it.drop(1)
        }

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged)
    }

    @Test
    fun `given a note with an escaped lone surrogate, when reading it, then it is damaged, as the writer refuses it`() {
        val entries = CopyFiles.entries()
        entries.replace(SagaCopyFormat.SAGA_PATH) { it.replace("\"note\":\"Χαμογέλασε\"", "\"note\":\"a\\ud83d\"") }

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged)
    }

    @Test
    fun `given a mimetype with a data descriptor, encrypted or deflated, when reading it, then it is not a copy`() {
        val file = CopyFiles.written()
        for (flag in listOf(0x08, 0x01)) {
            assertRefused(file.copyOf().also { it[6] = (it[6].toInt() or flag).toByte() }, SagaCopyError.NotACopy)
        }
        val entries = CopyFiles.entries()
        entries[0] = entries[0].copy(stored = false)
        assertRefused(CopyFiles.zip(entries), SagaCopyError.NotACopy)
        // The method alone, everything else as written.
        assertRefused(file.copyOf().also { it[8] = 8 }, SagaCopyError.NotACopy)
    }

    @Test
    fun `given a copy whose children are all removed, when reading it, then it is damaged`() {
        val entries = CopyFiles.entries()
        entries.replace(SagaCopyFormat.SAGA_PATH) { it.replace("\"removed\":false", "\"removed\":true") }

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged)
    }

    @Test
    fun `given a photo id that isn't a UUID, when reading it, then it is damaged before any photo is handed on`() {
        val entries = CopyFiles.entries()
        // The last photo's, so the first photos' entries can't be what refuses it.
        entries.replace(SagaCopyFormat.SAGA_PATH) { it.replace(SagaCopyFixture.photoIDs[2], "photo-three") }

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged)
    }

    // The format, pinned

    /**
     * Every column of the committed Room schema, in format 2 or named as not travelling: a new column fails here
     * until a format version decides where it goes (ADR-0090 §8).
     */
    @Test
    fun `given the committed schema, when listing its columns, then format 2 covers every one`() {
        val covered =
            mapOf(
                "profile" to
                    setOf(
                        "id",
                        "hero_class_id",
                        "skin_tone",
                        "hair",
                        "hair_color",
                        "beard",
                        "glasses",
                        "has_partner",
                        "held_title_id",
                        "seen_title_id",
                    ),
                "child" to
                    setOf(
                        "id",
                        "name",
                        "birth_day",
                        "gender",
                        "skin_tone",
                        "position",
                        "is_removed",
                        "hair",
                        "hair_color",
                        "accessory",
                        "glasses",
                    ),
                "event" to
                    setOf("id", "author_id", "kind", "content_id", "child_id", "date_second", "date_nano", "note"),
                "event_photo" to setOf("event_id", "position", "photo_id"),
                "outfit" to setOf("skill", "choice"),
            )
        val schema =
            Json
                .parseToJsonElement(File("schemas/app.dadsaga.data.persistence.DadSagaDatabase/2.json").readText())
                .jsonObject
                .getValue("database")
                .jsonObject
                .getValue("entities")
                .jsonArray
                .associate { entity ->
                    entity.jsonObject
                        .getValue("tableName")
                        .jsonPrimitive.content to
                        entity.jsonObject
                            .getValue("fields")
                            .jsonArray
                            .map {
                                it.jsonObject
                                    .getValue("columnName")
                                    .jsonPrimitive.content
                            }.toSet()
                }

        assertEquals(covered, schema)
    }

    @Test
    fun `given format 1's names, when reading each one back, then it is the value it names`() {
        val names = SagaCopyNamesV1
        assertEquals(SkinTone.entries, SkinTone.entries.map { names.skinTone(names.name(it)) })
        assertEquals(Gender.entries, Gender.entries.map { names.gender(names.name(it)) })
        // The looks format 1 names, which are 1.0's; the others are format 2's.
        DadAppearance.Hair.entries.forEach { look -> names.name(look)?.let { assertEquals(look, names.hair(it)) } }
        DadAppearance.HairColor.entries.forEach { look ->
            names.name(look)?.let { assertEquals(look, names.hairColor(it)) }
        }
        DadAppearance.Beard.entries.forEach { look -> names.name(look)?.let { assertEquals(look, names.beard(it)) } }
        DadAppearance.Glasses.entries.forEach { look ->
            names.name(look)?.let { assertEquals(look, names.glasses(it)) }
        }
        assertEquals(Skill.entries, Skill.entries.map { names.skill(names.name(it)) })
        val kinds = listOf(ProgressEvent.Kind.Quest("x"), ProgressEvent.Kind.Boss("x"), ProgressEvent.Kind.First("x"))
        assertEquals(kinds, kinds.map { names.kind(names.name(it), "x") })
    }

    @Test
    fun `given format 1, when naming the Domain's values, then each name is the one format 1 was made with`() {
        val names = SagaCopyNamesV1
        assertEquals(listOf("light", "mediumLight", "medium", "mediumDark", "dark"), SkinTone.entries.map(names::name))
        assertEquals(listOf("boy", "girl"), Gender.entries.map(names::name))
        assertEquals(listOf("short", "curly", "long", "shaved"), DadAppearance.Hair.entries.mapNotNull(names::name))
        assertEquals(
            listOf("black", "brown", "blond", "red", "grey"),
            DadAppearance.HairColor.entries.mapNotNull(names::name),
        )
        assertEquals(listOf("none", "short", "full"), DadAppearance.Beard.entries.mapNotNull(names::name))
        assertEquals(listOf("none", "round"), DadAppearance.Glasses.entries.mapNotNull(names::name))
        assertEquals(listOf("care", "play", "patience", "resilience"), Skill.entries.map(names::name))
        val kinds = listOf(ProgressEvent.Kind.Quest("x"), ProgressEvent.Kind.Boss("x"), ProgressEvent.Kind.First("x"))
        assertEquals(listOf("quest", "boss", "first"), kinds.map(names::name))
    }

    /** Format 1's `saga.json` written out by hand: every key, the wardrobe's two choices, an unknown key ignored. */
    @Test
    fun `given format 1's saga by hand, when reading it, then every key lands where meant`() {
        val madeAt = Instant.ofEpochSecond(1)

        val copy = SagaCopyV1Json.saga(handWrittenSaga.toByteArray(), madeAt)

        assertEquals(
            SagaCopy(
                saga =
                    StoredSaga(
                        profile =
                            PlayerProfile(
                                id = SagaCopyFixture.id("D0000000-0000-0000-0000-00000000000D"),
                                children = listOf(eleni, baby),
                                heroClassID = "h-cool",
                                dadSkinTone = SkinTone.MEDIUM,
                                dadAppearance =
                                    DadAppearance(
                                        DadAppearance.Hair.LONG,
                                        DadAppearance.HairColor.RED,
                                        DadAppearance.Beard.SHORT,
                                        DadAppearance.Glasses.ROUND_UNDER_HEROS,
                                    ),
                                hasPartner = false,
                                removedChildren = listOf(iris),
                            ),
                        events =
                            listOf(
                                ProgressEvent(
                                    id = SagaCopyFixture.id("E0000000-0000-0000-0000-000000000001"),
                                    authorID = SagaCopyFixture.id("F0000000-0000-0000-0000-00000000000F"),
                                    kind = ProgressEvent.Kind.First("f-steps"),
                                    childID = eleni.id,
                                    date = Instant.parse("2025-01-13T10:13:20.500Z"),
                                    note = "Μπράβο",
                                    photoIDs = listOf("11111111-1111-1111-1111-111111111111"),
                                ),
                            ),
                        outfit =
                            Outfit(
                                mapOf(
                                    Skill.PLAY to OutfitChoice.Hidden,
                                    Skill.CARE to OutfitChoice.Item("g-mug"),
                                ),
                            ),
                        kept = KeptStanding(titleID = "t-3", seenTitleID = "t-2"),
                    ),
                answeredOccasionIDs = setOf("x/birthday/1"),
                madeAt = madeAt,
            ),
            copy,
        )
    }
}

/** Format 1's `saga.json` written out by hand. */
private val handWrittenSaga =
    """
    {"answeredOccasionIDs":["x/birthday/1"],
     "children":[
       {"birthDay":"2024-02-29","gender":"girl","id":"AAAAAAAA-AAAA-AAAA-AAAA-AAAAAAAAAAAA","name":"Ελένη",
        "removed":false,"skinTone":"dark"},
       {"gender":"girl","id":"cccccccc-cccc-cccc-cccc-cccccccccccc","name":"Ίρις","removed":true,"skinTone":"medium"},
       {"birthDay":null,"gender":"boy","id":"BBBBBBBB-BBBB-BBBB-BBBB-BBBBBBBBBBBB","name":"Μπέμπης","removed":false,
        "skinTone":"light"}],
     "entries":[
       {"author":"F0000000-0000-0000-0000-00000000000F","childID":"AAAAAAAA-AAAA-AAAA-AAAA-AAAAAAAAAAAA",
        "contentID":"f-steps","date":"2025-01-13T10:13:20.500Z",
        "id":"E0000000-0000-0000-0000-000000000001","kind":"first","note":"Μπράβο",
        "photos":["11111111-1111-1111-1111-111111111111"]}],
     "hero":{"beard":"short","classID":"h-cool","glasses":"round","hair":"long","hairColor":"red",
             "hasPartner":false,"id":"D0000000-0000-0000-0000-00000000000D","skinTone":"medium"},
     "somethingLater":{"x":1},
     "standing":{"seenTitleID":"t-2","titleID":"t-3"},
     "wardrobe":[{"choice":"hidden","skill":"play"},{"choice":"item","itemID":"g-mug","skill":"care"}]}
    """.trimIndent()

/** The children of [handWrittenSaga]. */
private val eleni =
    Child(
        SagaCopyFixture.id("AAAAAAAA-AAAA-AAAA-AAAA-AAAAAAAAAAAA"),
        "Ελένη",
        CalendarDay.of(2024, 2, 29),
        Gender.GIRL,
        SkinTone.DARK,
    )
private val baby =
    Child(
        SagaCopyFixture.id("BBBBBBBB-BBBB-BBBB-BBBB-BBBBBBBBBBBB"),
        "Μπέμπης",
        null,
        Gender.BOY,
        SkinTone.LIGHT,
    )
private val iris =
    Child(UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc"), "Ίρις", null, Gender.GIRL, SkinTone.MEDIUM)

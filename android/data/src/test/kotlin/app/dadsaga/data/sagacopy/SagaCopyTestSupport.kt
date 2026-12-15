package app.dadsaga.data.sagacopy

import app.dadsaga.application.SagaCopyError
import app.dadsaga.application.SagaCopyException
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
import app.dadsaga.domain.uuidOrNull
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * What the format-1 copy in `src/test/resources/sagacopy/v1` holds (ADR-0090 §8), its three photos beside it as
 * `<id>.jpg`. Android's own: no file here is iOS's copy, and nothing moves between the two (ADR-0084 §4).
 */
internal object SagaCopyFixture {
    fun id(text: String): UUID = checkNotNull(uuidOrNull(text))

    val photoIDs =
        listOf(
            "11111111-1111-1111-1111-111111111111",
            "22222222-2222-2222-2222-222222222222",
            "33333333-3333-3333-3333-333333333333",
        )

    val eleni =
        Child(
            id = id("AAAAAAAA-AAAA-AAAA-AAAA-AAAAAAAAAAAA"),
            name = "Ελένη 🌟",
            birthDay = CalendarDay.of(2025, 2, 28),
            gender = Gender.GIRL,
            skinTone = SkinTone.MEDIUM_DARK,
        )
    val baby =
        Child(
            id = id("BBBBBBBB-BBBB-BBBB-BBBB-BBBBBBBBBBBB"),
            name = "Μπέμπης",
            birthDay = null,
            gender = Gender.BOY,
            skinTone = SkinTone.LIGHT,
        )

    /** Removed from the family (ADR-0065 §4), with an entry by the partner. */
    val iris =
        Child(
            id = id("CCCCCCCC-CCCC-CCCC-CCCC-CCCCCCCCCCCC"),
            name = "Ίρις",
            birthDay = CalendarDay.of(2023, 6, 1),
            gender = Gender.GIRL,
            skinTone = SkinTone.MEDIUM,
        )
    val heroID = id("D0000000-0000-4000-8000-00000000000D")
    val partnerID = id("F0000000-0000-4000-8000-00000000000F")

    val copy =
        SagaCopy(
            saga =
                StoredSaga(
                    profile =
                        PlayerProfile(
                            id = heroID,
                            children = listOf(eleni, baby),
                            heroClassID = "h-cool",
                            dadSkinTone = SkinTone.DARK,
                            dadAppearance =
                                DadAppearance(
                                    hair = DadAppearance.Hair.LONG,
                                    hairColor = DadAppearance.HairColor.RED,
                                    beard = DadAppearance.Beard.SHORT,
                                    glasses = DadAppearance.Glasses.ROUND_UNDER_HEROS,
                                ),
                            hasPartner = false,
                            removedChildren = listOf(iris),
                        ),
                    events =
                        listOf(
                            ProgressEvent(
                                id = id("E0000000-0000-0000-0000-000000000001"),
                                authorID = heroID,
                                kind = ProgressEvent.Kind.Boss("b-w1-first-fever"),
                                childID = eleni.id,
                                date = Instant.parse("2026-01-12T07:33:20.250Z"),
                                note = "Τα καταφέραμε 💪\nμαζί",
                                photoIDs = photoIDs.take(2),
                            ),
                            ProgressEvent(
                                id = id("E0000000-0000-0000-0000-000000000002"),
                                authorID = heroID,
                                kind = ProgressEvent.Kind.Quest("q-w2-car-seat"),
                                childID = eleni.id,
                                date = Instant.parse("2026-01-13T11:20:00Z"),
                            ),
                            ProgressEvent(
                                id = id("E0000000-0000-0000-0000-000000000003"),
                                authorID = heroID,
                                kind = ProgressEvent.Kind.First("f-from-the-future"),
                                childID = baby.id,
                                date = Instant.parse("2026-01-14T15:06:40.123456789Z"),
                                note = "",
                                photoIDs = listOf(photoIDs[2]),
                            ),
                            ProgressEvent(
                                id = id("E0000000-0000-0000-0000-000000000004"),
                                authorID = partnerID,
                                kind = ProgressEvent.Kind.First("f-smile"),
                                childID = iris.id,
                                date = Instant.parse("2026-01-15T05:00:00.000001Z"),
                                note = "Χαμογέλασε",
                            ),
                        ),
                    outfit =
                        Outfit(
                            mapOf(
                                Skill.CARE to OutfitChoice.Item("g-burp-cloth"),
                                Skill.PLAY to OutfitChoice.Hidden,
                            ),
                        ),
                    kept = KeptStanding(titleID = "t-new-to-the-journey", seenTitleID = "t-new-to-the-journey"),
                ),
            answeredOccasionIDs = setOf("eleni/birthday/1", "eleni/world/w2", "iris/birthday/1"),
            madeAt = Instant.parse("2026-01-16T18:53:20.500Z"),
        )

    const val APP = "1.0.0 (1)"
    const val FOLDER = "sagacopy/v1"

    fun photo(id: String): ByteArray = resource("$FOLDER/$id.jpg")

    private fun resource(path: String): ByteArray =
        checkNotNull(SagaCopyFixture::class.java.classLoader?.getResourceAsStream(path)) { "$path is missing" }
            .use { it.readBytes() }
}

/** One entry of a ZIP a test builds, its method its own. */
internal data class TestEntry(
    val name: String,
    val bytes: ByteArray,
    val stored: Boolean = false,
)

/** Builds copies, whole or with exactly one fault, and reads them back. */
internal object CopyFiles {
    /** The fixture's copy as this build writes it, its photos the fixture's. */
    fun written(
        copy: SagaCopy = SagaCopyFixture.copy,
        app: String = SagaCopyFixture.APP,
    ): ByteArray =
        runBlocking {
            val out = ByteArrayOutputStream()
            SagaCopyZipWriter(app).write(copy, out, photo = { SagaCopyFixture.photo(it) }, progress = {})
            out.toByteArray()
        }

    /** Every entry of [file], in order. */
    fun entries(file: ByteArray = written()): MutableList<TestEntry> {
        val entries = mutableListOf<TestEntry>()
        ZipInputStream(ByteArrayInputStream(file)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries += TestEntry(entry.name, zip.readBytes(), stored = entry.method == ZipEntry.STORED)
            }
        }
        return entries
    }

    /**
     * A ZIP of [entries], in order. With [recomputingChecksums], `checksums.json` is written again over every entry
     * before it, so a file's one fault is the one the test made.
     */
    fun zip(
        entries: List<TestEntry>,
        recomputingChecksums: Boolean = true,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        // ZipOutputStream refuses a name twice: the second goes in under a stand-in of the same length, renamed after.
        val standIns = mutableMapOf<String, String>()
        ZipOutputStream(out).use { zip ->
            val sums = mutableMapOf<String, String>()
            val names = mutableSetOf<String>()
            for (entry in entries) {
                val name =
                    if (names.add(entry.name)) {
                        entry.name
                    } else {
                        (entry.name.dropLast(1) + "\u0001").also { standIns[it] = entry.name }
                    }
                val bytes =
                    if (recomputingChecksums && entry.name == SagaCopyFormat.CHECKSUMS_PATH) {
                        SagaCopyV1Json.checksums(sums)
                    } else {
                        entry.bytes
                    }
                sums[entry.name] = sha256(bytes)
                zip.putNextEntry(
                    ZipEntry(name).apply {
                        if (entry.stored) {
                            method = ZipEntry.STORED
                            size = bytes.size.toLong()
                            compressedSize = bytes.size.toLong()
                            crc = CRC32().apply { update(bytes) }.value
                        }
                    },
                )
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        val file = out.toByteArray()
        for ((standIn, name) in standIns) {
            val from = standIn.toByteArray(Charsets.UTF_8)
            val to = name.toByteArray(Charsets.UTF_8)
            for (at in 0..file.size - from.size) {
                if (from.indices.all { file[at + it] == from[it] }) to.copyInto(file, at)
            }
        }
        return file
    }

    fun sha256(bytes: ByteArray): String =
        MessageDigest
            .getInstance(
                "SHA-256",
            ).digest(bytes)
            .joinToString("") { String.format(java.util.Locale.ROOT, "%02x", it) }

    /** Where the local header of the entry named [name] starts. */
    fun localHeader(
        file: ByteArray,
        name: String,
    ): Int {
        val bytes = name.toByteArray(Charsets.UTF_8)
        return (0 until file.size - 30 - bytes.size).first { at ->
            file[at] == 0x50.toByte() && file[at + 1] == 0x4B.toByte() && file[at + 2] == 3.toByte() &&
                file[at + 3] == 4.toByte() && bytes.indices.all { file[at + 30 + it] == bytes[it] }
        }
    }

    /** Where the photos end: the first central-directory header. */
    fun centralDirectory(file: ByteArray): Int =
        (0 until file.size - 3).first {
            file[it] == 0x50.toByte() && file[it + 1] == 0x4B.toByte() && file[it + 2] == 1.toByte() &&
                file[it + 3] == 2.toByte()
        }
}

/** What reading [file] gave: the copy and every photo adopted, under the ids the adopter gave. */
internal data class ReadCopy(
    val copy: SagaCopy,
    val adopted: Map<String, ByteArray>,
)

internal fun readCopy(file: ByteArray): ReadCopy =
    runBlocking {
        val adopted = linkedMapOf<String, ByteArray>()
        val copy =
            SagaCopyZipReader.read(
                ByteArrayInputStream(file),
                adopt = { bytes -> "ADOPTED-${adopted.size}".also { adopted[it] = bytes } },
                progress = {},
            )
        ReadCopy(copy, adopted)
    }

/** Reading [file] is refused as one of [errors], and no photo is adopted when [noPhoto]. */
internal fun assertRefused(
    file: ByteArray,
    vararg errors: SagaCopyError,
    noPhoto: Boolean = true,
) {
    var adopted = 0
    val thrown =
        assertThrows<SagaCopyException> {
            runBlocking {
                SagaCopyZipReader.read(ByteArrayInputStream(file), adopt = { adopted++.toString() }, progress = {})
            }
        }
    assertTrue(thrown.error in errors, "${thrown.error} is not one of ${errors.toList()}")
    if (noPhoto) assertEquals(0, adopted, "photos adopted before the refusal")
}

internal fun List<TestEntry>.index(name: String): Int =
    indexOfFirst {
        it.name == name
    }.also { check(it >= 0) { name } }

internal fun List<TestEntry>.firstPhoto(): Int = indexOfFirst { it.name.startsWith("photos/") }

internal fun MutableList<TestEntry>.replace(
    name: String,
    change: (String) -> String,
) {
    val at = index(name)
    val text = this[at].bytes.toString(Charsets.UTF_8)
    val changed = change(text)
    check(changed != text) { "$name didn't change" }
    this[at] = this[at].copy(bytes = changed.toByteArray(Charsets.UTF_8))
}

package app.dadsaga.data.sagacopy

import app.dadsaga.application.SagaCopyError
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildLook
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.Gender
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.SagaCopy
import app.dadsaga.domain.StoredSaga
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.time.Instant

/** iOS's `SagaCopyV2Tests`: format 2, and which format a copy is written in, the lowest that names the whole saga. */
class SagaCopyV2Tests {
    /** A saga with no photos: a dad and two children, the second removed. */
    private fun saga(
        dad: DadAppearance = DadAppearance(),
        child: ChildLook = ChildLook(),
        removed: ChildLook = ChildLook(),
    ) = SagaCopy(
        saga =
            StoredSaga(
                profile =
                    PlayerProfile(
                        id = SagaCopyFixture.heroID,
                        children =
                            listOf(
                                Child(
                                    name = "Λένα",
                                    birthDay = CalendarDay.of(2025, 6, 2),
                                    gender = Gender.GIRL,
                                    look = child,
                                ),
                            ),
                        heroClassID = "h-cool",
                        dadAppearance = dad,
                        removedChildren = listOf(Child(name = "Ίρις", birthDay = null, look = removed)),
                    ),
                events = emptyList(),
                outfit = Outfit(),
                kept = KeptStanding(),
            ),
        answeredOccasionIDs = emptySet(),
        madeAt = Instant.parse("2026-12-03T17:33:20Z"),
    )

    /** The format [copy] is written in, after checking that it reads back whole. */
    private fun formatWritten(copy: SagaCopy): Int {
        val file = CopyFiles.written(copy)
        assertEquals(copy, readCopy(file).copy)
        val entries = CopyFiles.entries(file)
        return SagaCopyV1Json.manifestHead(entries[entries.index(SagaCopyFormat.MANIFEST_PATH)].bytes).formatVersion
    }

    @Test
    fun `given only looks 1-0 had, when a copy is made, then it is format 1, which 1-0 opens`() {
        val theirs = dadLooks().filterNot { it.second }

        for ((look, _) in theirs) assertEquals(1, formatWritten(saga(look)), "$look")
        assertEquals(4 + 5 + 3 + 2, theirs.size)
    }

    @Test
    fun `given one new look of the dad's, when a copy is made, then it is format 2 and reads back`() {
        val new = dadLooks().filter { it.second }

        for ((look, _) in new) assertEquals(2, formatWritten(saga(look)), "$look")
        assertEquals(7 + 3 + 4 + 3, new.size)
    }

    /** Each option of each part alone, with whether 1.0 lacked it. */
    private fun dadLooks(): List<Pair<DadAppearance, Boolean>> {
        val hair =
            setOf(
                DadAppearance.Hair.SHORT,
                DadAppearance.Hair.CURLY,
                DadAppearance.Hair.LONG,
                DadAppearance.Hair.SHAVED,
            )
        val colors =
            setOf(
                DadAppearance.HairColor.BLACK,
                DadAppearance.HairColor.BROWN,
                DadAppearance.HairColor.BLOND,
                DadAppearance.HairColor.RED,
                DadAppearance.HairColor.GREY,
            )
        val beards = setOf(DadAppearance.Beard.NONE, DadAppearance.Beard.SHORT, DadAppearance.Beard.FULL)
        val glasses = setOf(DadAppearance.Glasses.HEROS, DadAppearance.Glasses.ROUND_UNDER_HEROS)
        return DadAppearance.Hair.entries.map { DadAppearance(hair = it) to (it !in hair) } +
            DadAppearance.HairColor.entries.map { DadAppearance(hairColor = it) to (it !in colors) } +
            DadAppearance.Beard.entries.map { DadAppearance(beard = it) to (it !in beards) } +
            DadAppearance.Glasses.entries.map { DadAppearance(glasses = it) to (it !in glasses) }
    }

    @Test
    fun `given one part of a child's look, the removed child's too, when a copy is made, then it is format 2`() {
        val looks =
            ChildLook.Hair.entries.map { ChildLook(hair = it) } +
                ChildLook.HairColor.entries.map { ChildLook(hairColor = it) } +
                ChildLook.Accessory.entries.map { ChildLook(accessory = it) } +
                ChildLook.Glasses.entries.map { ChildLook(glasses = it) }

        for (look in looks) assertEquals(2, formatWritten(saga(child = look)), "$look")
        assertEquals(2, formatWritten(saga(removed = ChildLook(accessory = ChildLook.Accessory.OFF))))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "\"accessory\":\"none\"",
            "\"hair\":\"pigtails\"",
            "\"hairColor\":\"darkBlond\"",
            "\"glasses\":\"square\"",
            "\"hair\":\"turban\"",
            "\"hairColor\":\"saltAndPepper\"",
            "\"beard\":\"goatee\"",
            "\"glasses\":\"off\"",
        ],
    )
    fun `given a look format 2 has no name for, when reading it, then it is damaged, never guessed`(part: String) {
        val entries = CopyFiles.entries(SagaCopyV2Fixture.written())
        val key = part.substringBefore(":")
        entries.replace(SagaCopyFormat.SAGA_PATH) { it.replace(part, "$key:\"a-newer-look\"") }

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged)
    }

    /** Kotlin only: format 1 has no names but its own, whatever this build knows (ADR-0090 §3). */
    @Test
    fun `given a format 1 manifest over format 2's saga, when reading it, then it is damaged`() {
        val entries = CopyFiles.entries(SagaCopyV2Fixture.written())
        entries.replace(SagaCopyFormat.MANIFEST_PATH) { it.replace("\"formatVersion\":2", "\"formatVersion\":1") }

        assertRefused(CopyFiles.zip(entries), SagaCopyError.Damaged)
    }

    @Test
    fun `given format 2's names, then each is the one it ships with, and reads back as the value it names`() {
        val names = SagaCopyNamesV2
        assertNames(
            "short curly long shaved thinning afro braids bun ponytail sidePart turban",
            DadAppearance.Hair.entries,
            names::name,
            names::hair,
        )
        assertNames(
            "black brown darkBlond blond red grey saltAndPepper white",
            DadAppearance.HairColor.entries,
            names::name,
            names::hairColor,
        )
        assertNames(
            "none short full moustache goatee stubble long",
            DadAppearance.Beard.entries,
            names::name,
            names::beard,
        )
        assertNames("none round off roundFrames square", DadAppearance.Glasses.entries, names::name, names::glasses)
        assertNames(
            "little short curly afro long ponytail pigtails braids",
            ChildLook.Hair.entries,
            names::name,
            names::childHair,
        )
        assertNames("black brown darkBlond blond red", ChildLook.HairColor.entries, names::name, names::childHairColor)
        assertNames("none bow clip headband", ChildLook.Accessory.entries, names::name, names::childAccessory)
        assertNames("round square", ChildLook.Glasses.entries, names::name, names::childGlasses)
    }

    private fun <T> assertNames(
        expected: String,
        values: List<T>,
        name: (T) -> String,
        value: (String) -> T,
    ) {
        assertEquals(expected.split(" "), values.map(name))
        assertEquals(values, values.map { value(name(it)) })
    }

    // The fixture

    /**
     * Writes `sagacopy/v2/copy.zip` with the app's writer:
     * `DADSAGA_RECORD_SAGA_COPY_V2=1 ./gradlew :data:testDebugUnitTest --tests '*SagaCopyV2Tests'`. Until Android 1.1
     * ships, delete the file first to record it again; never after.
     */
    @Test
    @EnabledIfEnvironmentVariable(named = "DADSAGA_RECORD_SAGA_COPY_V2", matches = "1")
    fun `recording the format-2 copy`() {
        val file = SagaCopyV2Fixture.file
        assertFalse(file.exists(), "$file is recorded already")
        file.parentFile.mkdirs()
        file.writeBytes(SagaCopyV2Fixture.written())
    }

    @Test
    fun `given the format-2 copy, when reading it, then it is the saga it was made from, every look in it`() {
        val read = readCopy(SagaCopyV2Fixture.file.readBytes())

        val (id, photo) = read.adopted.entries.single()
        val fixture = SagaCopyV2Fixture.copy
        assertEquals(
            fixture.copy(saga = fixture.saga.replacingPhotoIDs(mapOf(SagaCopyV2Fixture.photoID to id))),
            read.copy,
        )
        assertArrayEquals(SagaCopyFixture.photo(SagaCopyV2Fixture.photoID), photo)
    }

    @Test
    fun `given the fixture's saga, when this version writes a copy, then it is the format-2 file byte for byte`() {
        assertArrayEquals(SagaCopyV2Fixture.file.readBytes(), SagaCopyV2Fixture.written())
    }
}

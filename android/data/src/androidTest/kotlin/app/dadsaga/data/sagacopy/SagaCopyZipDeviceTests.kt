package app.dadsaga.data.sagacopy

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.dadsaga.application.SagaCopyError
import app.dadsaga.application.SagaCopyException
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildLook
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.SagaCopy
import app.dadsaga.domain.StoredSaga
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * The copy's writer and reader on Android's own `java.util.zip`, which isn't the JDK's (ADR-0090 §9): a copy written
 * and read back, the fixture read, a `..` name, a cut file and a deflate bomb. Run by hand on the emulator before a
 * pull request that changes the writer, the reader or the format: `./gradlew :data:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class SagaCopyZipDeviceTests {
    private val photoID = "11111111-1111-1111-1111-111111111111"
    private val child = Child(name = "Λένα 🌟", birthDay = CalendarDay.of(2026, 3, 14))
    private val heroID = UUID.randomUUID()
    private val copy =
        SagaCopy(
            saga =
                StoredSaga(
                    profile = PlayerProfile(id = heroID, children = listOf(child), heroClassID = "h-chef"),
                    events =
                        listOf(
                            ProgressEvent(
                                authorID = heroID,
                                kind = ProgressEvent.Kind.First("f-first-smile"),
                                childID = child.id,
                                date = Instant.parse("2026-05-02T08:15:00.123456789Z"),
                                note = "μαζί",
                                photoIDs = listOf(photoID),
                            ),
                        ),
                    outfit = Outfit(),
                    kept = KeptStanding(),
                ),
            answeredOccasionIDs = emptySet(),
            madeAt = Instant.parse("2026-11-30T10:15:30Z"),
        )
    private val photo = ByteArray(300_000) { (it * 31).toByte() }

    private fun written(copy: SagaCopy = this.copy): ByteArray =
        runBlocking {
            val out = ByteArrayOutputStream()
            SagaCopyZipWriter("test").write(copy, out, photo = { photo }, progress = {})
            out.toByteArray()
        }

    private fun read(file: ByteArray): Pair<SagaCopy, List<ByteArray>> =
        runBlocking {
            val adopted = mutableListOf<ByteArray>()
            val read =
                SagaCopyZipReader.read(
                    ByteArrayInputStream(file),
                    { adopted.add(it).let { "X${adopted.size}" } },
                    {},
                )
            read to adopted
        }

    private fun assertRefused(
        file: ByteArray,
        vararg errors: SagaCopyError,
    ) {
        try {
            read(file)
            fail("read")
        } catch (refused: SagaCopyException) {
            assertTrue("${refused.error}", refused.error in errors)
        }
    }

    @Test
    fun aCopyWrittenOnTheDeviceReadsBackWhole() {
        val file = written()

        assertEquals(0, file[28].toInt() or file[29].toInt())
        assertEquals("mimetype", String(file, 30, 8, Charsets.US_ASCII))
        val (read, adopted) = read(file)
        assertEquals(copy.copy(saga = copy.saga.replacingPhotoIDs(mapOf(photoID to "X1"))), read)
        assertArrayEquals(photo, adopted.single())
    }

    @Test
    fun theFixtureReadsOnTheDevice() {
        val fixture = resource("sagacopy/v1/copy.zip")

        val (read, adopted) = read(fixture)

        assertEquals(3, read.saga.photoIDs.size)
        assertArrayEquals(resource("sagacopy/v1/11111111-1111-1111-1111-111111111111.jpg"), adopted.first())
    }

    /** Both formats as the phone's ZIP code writes them: the lowest that names the whole saga (ADR-0131 §5). */
    @Test
    fun aNewLookMakesItFormat2AndTheFormat2FixtureReads() {
        val look = ChildLook(hair = ChildLook.Hair.AFRO, accessory = ChildLook.Accessory.OFF)
        val profile = copy.saga.profile.copy(children = listOf(child.copy(look = look)))
        val styled = copy.copy(saga = copy.saga.copy(profile = profile))

        val file = written(styled)

        assertEquals(1, formatVersion(written()))
        assertEquals(2, formatVersion(file))
        assertEquals(styled.copy(saga = styled.saga.replacingPhotoIDs(mapOf(photoID to "X1"))), read(file).first)
        val (fixture, adopted) = read(resource("sagacopy/v2/copy.zip"))
        assertEquals(
            ChildLook.Hair.PIGTAILS,
            fixture.saga.profile.children
                .first()
                .look.hair,
        )
        assertArrayEquals(resource("sagacopy/v1/11111111-1111-1111-1111-111111111111.jpg"), adopted.single())
    }

    private fun formatVersion(file: ByteArray): Int =
        ZipInputStream(ByteArrayInputStream(file)).use { zip ->
            generateSequence { zip.nextEntry }.first { it.name == SagaCopyFormat.MANIFEST_PATH }
            SagaCopyV1Json.manifestHead(zip.readBytes()).formatVersion
        }

    @Test
    fun aNameThatClimbsOutIsDamaged() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            val type = SagaCopyFormat.mediaTypeBytes
            zip.putNextEntry(
                ZipEntry("mimetype").apply {
                    method = ZipEntry.STORED
                    size = type.size.toLong()
                    compressedSize = type.size.toLong()
                    crc =
                        java.util.zip
                            .CRC32()
                            .apply { update(type) }
                            .value
                },
            )
            zip.write(type)
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("../manifest.json"))
            zip.write("{}".toByteArray())
            zip.closeEntry()
        }

        assertRefused(out.toByteArray(), SagaCopyError.Damaged)
    }

    @Test
    fun aCutFileIsIncomplete() {
        val file = written()

        assertRefused(file.copyOf(file.size / 2), SagaCopyError.Incomplete)
    }

    @Test
    fun aDeflateBombIsDamagedWithoutInflatingIt() {
        val out = ByteArrayOutputStream()
        val type = SagaCopyFormat.mediaTypeBytes
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(
                ZipEntry("mimetype").apply {
                    method = ZipEntry.STORED
                    size = type.size.toLong()
                    compressedSize = type.size.toLong()
                    crc =
                        java.util.zip
                            .CRC32()
                            .apply { update(type) }
                            .value
                },
            )
            zip.write(type)
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("manifest.json"))
            val spaces = ByteArray(1024 * 1024) { ' '.code.toByte() }
            repeat(1024) { zip.write(spaces) }
            zip.closeEntry()
        }

        assertRefused(out.toByteArray(), SagaCopyError.Damaged)
    }

    private fun resource(path: String): ByteArray =
        checkNotNull(javaClass.classLoader?.getResourceAsStream(path)) { "$path is missing" }.use { it.readBytes() }
}

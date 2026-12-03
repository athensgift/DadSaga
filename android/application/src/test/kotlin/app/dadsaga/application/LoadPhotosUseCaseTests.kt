package app.dadsaga.application

import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID

/**
 * The Swift core's `GetPhotoTakenDateUseCaseTests`: a photo's taken time is its wall clock on that day in the phone's
 * zone (ADR-0101 §4), and Android's own: the time read only when asked, the zone read on each call, a repeated hour,
 * a leap second, and the camera's shots passed through (ADR-0103 §5).
 */
class LoadPhotosUseCaseTests {
    private val athens = ZoneId.of("Europe/Athens")

    /** Gives every pick [time], and records what it was asked. */
    private class FakeIncomingPhotoFiles(
        var time: PhotoTakenTime? = null,
    ) : IncomingPhotoFiles {
        val timesAsked = mutableListOf<Boolean>()
        val discarded = mutableListOf<CameraShot>()
        val shot = CameraShot(UUID.randomUUID(), "content://shot")

        override suspend fun picked(
            photo: PickedFile,
            readsTakenTime: Boolean,
        ): IncomingPhoto? {
            timesAsked += readsTakenTime
            return if (photo.uri == "unreadable") null else IncomingPhoto(photo.uri.toByteArray(), time)
        }

        override suspend fun newCameraShot(): CameraShot? = shot

        override suspend fun cameraShot(shot: CameraShot): ByteArray? = if (shot == this.shot) SHOT else null

        override suspend fun discard(shot: CameraShot) {
            discarded += shot
        }

        override suspend fun discardLeftovers() = Unit
    }

    private fun time(
        year: Int,
        month: Int,
        day: Int,
        hour: Int = 18,
        minute: Int = 5,
        second: Int = 12,
    ) = PhotoTakenTime(year, month, day, hour, minute, second)

    private fun date(
        time: PhotoTakenTime,
        zone: ZoneId = athens,
    ): Instant? = DefaultLoadPhotosUseCase.takenDate(time, zone)

    private fun shown(
        instant: Instant,
        zone: ZoneId,
    ): PhotoTakenTime =
        instant
            .atZone(
                zone,
            ).let { PhotoTakenTime(it.year, it.monthValue, it.dayOfMonth, it.hour, it.minute, it.second) }

    @Test
    fun `given a photo's time, when read in Athens and in Auckland, then each keeps the photo's own wall clock`() {
        for (zone in listOf(athens, ZoneId.of("Pacific/Auckland"))) {
            val read = date(time(2026, 3, 14, 23, 50), zone)

            assertNotNull(read)
            assertEquals(time(2026, 3, 14, 23, 50), shown(read!!, zone))
        }
    }

    @Test
    fun `given a day that doesn't exist, when read, then there is no date`() {
        assertNull(date(time(2026, 2, 30)))
        assertNull(date(time(2026, 13, 1)))
        assertNull(date(time(2026, 3, 14, 24, 0)))
        assertNull(date(time(0, 1, 1)))
        assertNull(date(time(2026, 3, 14, 18, 60)))
        assertNull(date(time(2026, 3, 14, 18, 5, 61)))
    }

    @Test
    fun `given a photo that says no time, when picked, then there is no date`() =
        runTest {
            val sut = DefaultLoadPhotosUseCase(FakeIncomingPhotoFiles(time = null)) { athens }

            val loaded = sut.picked(PickedFile("photo"), readsTakenDate = true)

            assertArrayEquals("photo".toByteArray(), loaded?.data)
            assertNull(loaded?.takenDate)
        }

    @Test
    fun `given a time a clock change skipped, when read, then it is kept on its own day, or gives none`() {
        // Clocks went forward at 03:00 on 29 March 2026 in Athens: 03:30 is that day's 04:30.
        val read = date(time(2026, 3, 29, 3, 30))
        assertEquals(ZonedDateTime.of(2026, 3, 29, 4, 30, 12, 0, athens).toInstant(), read)
        // Samoa skipped 30 December 2011 whole: a photo can't have been taken on it there.
        assertNull(date(time(2011, 12, 30, 12, 0), ZoneId.of("Pacific/Apia")))
    }

    @Test
    fun `given a time a clock change repeated, when read, then it takes the earlier offset`() {
        // Clocks went back at 04:00 on 25 October 2026 in Athens: 03:30 came twice, first at +03:00.
        assertEquals(ZonedDateTime.parse("2026-10-25T03:30:12+03:00").toInstant(), date(time(2026, 10, 25, 3, 30)))
    }

    @Test
    fun `given a leap second, when read, then it rolls into the next minute, and at midnight gives none`() {
        assertEquals(time(2026, 3, 14, 18, 6, 0), shown(date(time(2026, 3, 14, 18, 5, 60))!!, athens))
        assertNull(date(time(2026, 12, 31, 23, 59, 60)))
        assertNull(date(time(2026, 3, 31, 23, 59, 60)))
    }

    @Test
    fun `given a pick whose date isn't wanted, when picked, then no time is asked for and none is given`() =
        runTest {
            val files = FakeIncomingPhotoFiles(time = time(2026, 3, 14))
            val sut = DefaultLoadPhotosUseCase(files) { athens }

            val loaded = sut.picked(PickedFile("photo"), readsTakenDate = false)

            assertNull(loaded?.takenDate)
            assertEquals(listOf(false), files.timesAsked)
        }

    @Test
    fun `given a pick that can't be read, when picked, then there is no photo`() =
        runTest {
            val sut = DefaultLoadPhotosUseCase(FakeIncomingPhotoFiles(time = time(2026, 3, 14))) { athens }

            assertNull(sut.picked(PickedFile("unreadable"), readsTakenDate = true))
        }

    @Test
    fun `given the phone moves zones, when the next photo is picked, then it is dated in the new zone`() =
        runTest {
            var zone = athens
            val sut = DefaultLoadPhotosUseCase(FakeIncomingPhotoFiles(time = time(2026, 3, 14, 23, 50))) { zone }

            val inAthens = sut.picked(PickedFile("a"), readsTakenDate = true)?.takenDate
            zone = ZoneId.of("Pacific/Auckland")
            val inAuckland = sut.picked(PickedFile("b"), readsTakenDate = true)?.takenDate

            assertEquals(time(2026, 3, 14, 23, 50, 12), shown(inAthens!!, athens))
            assertEquals(time(2026, 3, 14, 23, 50, 12), shown(inAuckland!!, zone))
        }

    @Test
    fun `given a camera shot, when taken, kept or discarded, then it passes through to the files`() =
        runTest {
            val files = FakeIncomingPhotoFiles()
            val sut = DefaultLoadPhotosUseCase(files) { athens }

            val shot = sut.newCameraShot()!!
            assertArrayEquals(SHOT, sut.cameraShot(shot))
            sut.discard(shot)

            assertEquals(listOf(shot), files.discarded)
        }

    private companion object {
        val SHOT = "shot".toByteArray()
    }
}

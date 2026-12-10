package app.dadsaga.data.sagacopy

import app.dadsaga.application.SagaCopyError
import app.dadsaga.application.SagaCopyException
import app.dadsaga.data.persistence.FakePhotoCodec
import app.dadsaga.data.persistence.threeTitles
import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildEdit
import app.dadsaga.domain.ChildField
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.SagaCopy
import app.dadsaga.domain.Skill
import app.dadsaga.domain.StoredSaga
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText

/**
 * The Swift core's `SagaCopyFilesTests`: a copy of the saga through real stores, real photo files and real copy files
 * (ADR-0057, ADR-0091), the photos through a codec with no graphics. Not ported:
 * `widgetReadsTheImportedSaga`, as Android has no widget yet. Kotlin only: one copy at a time, a cancel while
 * writing, and a link in the copies' folder.
 */
class SagaCopyFilesTests {
    @TempDir
    lateinit var root: Path

    private val bench by lazy { CopyBench(root) }
    private val madeAt get() = bench.madeAt
    private val lena get() = bench.lena
    private val unborn get() = bench.unborn
    private val removed get() = bench.removed

    /** A copy of one child and [events], made at [madeAt]. */
    private fun copyOf(events: List<ProgressEvent>) =
        SagaCopy(
            saga =
                StoredSaga(
                    profile = PlayerProfile(id = SagaCopyPeople.dadID, children = listOf(lena), heroClassID = "h-chef"),
                    events = events,
                    outfit = Outfit(),
                    kept = KeptStanding(),
                ),
            answeredOccasionIDs = emptySet(),
            madeAt = madeAt,
        )

    // Round trip

    @Test
    fun `given a full saga, when it is exported and imported on another phone, then every screen reads it exactly`() =
        runTest {
            val old = bench.phone("old")
            bench.fill(old)
            val original = checkNotNull(old.store.wholeSaga.readAll())
            val made = bench.make(old).execute(madeAt) {}
            assertTrue(made.file.name.startsWith("DadSaga "))
            assertEquals(SagaCopyFormat.FILE_EXTENSION, made.file.extension)
            assertTrue(made.byteCount > 0)
            assertEquals(made.file.length(), made.byteCount)

            val new = bench.phone("new")
            val opened = bench.restore(new).open(made.file.picked()) {}
            assertEquals(listOf("Λένα 🌟", "Μπέμπης"), opened.childNames)
            assertEquals(madeAt, opened.madeAt)
            bench.restore(new).restore(opened, madeAt)

            val restored = checkNotNull(new.store.wholeSaga.readAll())
            val renamed = original.photoIDs.zip(restored.photoIDs).toMap()
            assertEquals(original.replacingPhotoIDs(renamed), restored)
            assertEquals(SagaCopyPeople.dadID, restored.profile.id)
            assertEquals(listOf(removed), restored.profile.removedChildren)
            assertEquals(
                setOf(SagaCopyPeople.dadID, SagaCopyPeople.partnerID),
                restored.events.map { it.authorID }.toSet(),
            )
            assertTrue(restored.photoIDs.none { it in original.photoIDs })
            for ((oldID, newID) in renamed) {
                assertArrayEquals(old.photos.storedData(oldID), new.photos.storedData(newID))
            }
            assertEquals(original.profile, new.store.profiles.fetchProfile())
            assertEquals(restored.events, new.store.progress.fetchEvents())
            assertEquals(original.outfit, new.store.outfit.fetchOutfit())
            assertEquals(original.kept, new.store.standing.fetchKept())
            assertEquals(setOf("lena/birthday/1", "lena/world/w2"), new.offers.answered)
        }

    @Test
    fun `given a stored photo whose file is damaged, when exporting, then the copy opens elsewhere, without it`() =
        runTest {
            val old = bench.phone("old")
            bench.fill(old)
            val original = checkNotNull(old.store.wholeSaga.readAll())
            val broken = original.photoIDs.first()
            val file = old.photoFolder.resolve("$broken.jpg")
            assertTrue(Files.exists(file))
            file.writeText("not a photo")

            val made = bench.make(old).execute(madeAt) {}
            val new = bench.phone("new")
            bench.restoreCopy(made.file.picked(), new)

            val restored = checkNotNull(new.store.wholeSaga.readAll())
            assertEquals(original.photoIDs.size - 1, restored.photoIDs.size)
            assertEquals(original.events.map { it.id }, restored.events.map { it.id })
        }

    @Test
    fun `given a phone with its own saga, when a copy is imported, then the old saga and its photos are gone`() =
        runTest {
            val old = bench.phone("old")
            bench.fill(old)
            val file = bench.copy(old)
            val new = bench.phone("new")
            val other = Child(name = "Άρης", birthDay = null)
            new.store.profiles.create(
                PlayerProfile(id = UUID.randomUUID(), children = listOf(other), heroClassID = "h-coach"),
            )
            new.offers.markAnswered("aris/birthday/3")
            val photo = new.photos.save(FakePhotoCodec.image("sea"))
            new.store.progress.add(
                ProgressEvent(
                    authorID = UUID.randomUUID(),
                    kind = ProgressEvent.Kind.First("f-sea"),
                    childID = other.id,
                    date = madeAt,
                    photoIDs = listOf(photo),
                ),
            )

            bench.restoreCopy(file, new)

            assertEquals(
                listOf("Λένα 🌟", "Μπέμπης"),
                new.store.profiles
                    .fetchProfile()
                    ?.children
                    ?.map { it.name },
            )
            assertTrue(
                new.store.progress
                    .fetchEvents()
                    .none { it.childID == other.id },
            )
            assertFalse(photo in new.photos.storedPhotos().map { it.id })
            assertEquals(setOf("lena/birthday/1", "lena/world/w2"), new.offers.answered)
        }

    @Test
    fun `given an imported saga, when the dad keeps playing, then every repository writes on it and reads it back`() =
        runTest {
            val old = bench.phone("old")
            bench.fill(old)
            val file = bench.copy(old)
            val new = bench.phone("new")
            new.store.profiles.create(
                PlayerProfile(
                    id = UUID.randomUUID(),
                    children = listOf(Child(name = "Άρης", birthDay = null)),
                    heroClassID = "h-coach",
                ),
            )
            new.store.progress.fetchEvents()
            new.store.outfit.fetchOutfit()

            bench.restoreCopy(file, new)
            val profile = checkNotNull(new.store.profiles.fetchProfile())
            val renamed = profile.children[0].copy(name = "Λενάκι")
            new.store.profiles.save(FamilyEdit(changed = listOf(ChildEdit(renamed, setOf(ChildField.NAME)))))
            val quest =
                ProgressEvent(
                    authorID = SagaCopyPeople.dadID,
                    kind = ProgressEvent.Kind.Quest("q-w1-skin-to-skin"),
                    childID = lena.id,
                    date = madeAt,
                )
            new.store.progress.add(quest)
            new.store.outfit.setChoice(OutfitChoice.Automatic, Skill.PLAY)
            new.store.standing.keep("t1", threeTitles)
            new.store.standing.markSeen("t1")

            assertEquals(
                listOf("Λενάκι", "Μπέμπης"),
                new.store.profiles
                    .fetchProfile()
                    ?.children
                    ?.map { it.name },
            )
            assertTrue(quest in new.store.progress.fetchEvents())
            assertEquals(
                7,
                new.store.progress
                    .fetchEvents()
                    .size,
            )
            assertEquals(Outfit(mapOf(Skill.CARE to OutfitChoice.Item("g-mug"))), new.store.outfit.fetchOutfit())
            assertEquals(
                "t1",
                new.store.standing
                    .fetchKept()
                    .seenTitleID,
            )
        }

    /**
     * Swift's read-only store is a trigger here on the outfit's inserts, the replace's last statements, so what is
     * checked is that the transaction rolls back every row it wrote before them (ADR-0088 §8).
     */
    @Test
    fun `given a store that can't be written, when replacing the saga fails, then every row and photo is as it was`() =
        runTest {
            val (file, target) = bench.copyAndTarget()
            val photo = target.photos.save(FakePhotoCodec.image("kept"))
            val profile = checkNotNull(target.store.profiles.fetchProfile())
            target.store.progress.add(
                ProgressEvent(
                    authorID = profile.id,
                    kind = ProgressEvent.Kind.Quest("q1"),
                    childID = profile.children[0].id,
                    date = madeAt,
                    photoIDs = listOf(photo),
                ),
            )
            val before = target.store.wholeSaga.readAll()
            val opened = bench.restore(target).open(file) {}
            assertTrue(opened.adoptedPhotoIDs.isNotEmpty())
            target.test.refuseWrites("outfit", "INSERT")

            val thrown = assertThrows<SagaCopyException> { bench.restore(target).restore(opened, madeAt) }

            assertEquals(SagaCopyError.Failed, thrown.error)
            assertEquals(before, target.store.wholeSaga.readAll())
            assertEquals(listOf("$photo.jpg"), target.photoFiles())
        }

    @Test
    fun `given a photo that can't be read, when exporting, then it fails and leaves no file behind`() =
        runTest {
            val phone = bench.phone("phone")
            val copy =
                copyOf(
                    listOf(
                        bench.dads(
                            ProgressEvent.Kind.First("f-steps"),
                            lena.id,
                            madeAt,
                            photoIDs = listOf(UUID.randomUUID().toString().uppercase()),
                        ),
                    ),
                )

            class Unreadable : Exception()

            assertThrows<Unreadable> { phone.files.write(copy, photo = { throw Unreadable() }, progress = {}) }

            assertEquals(emptyList<Path>(), phone.copyFiles())
        }

    @Test
    fun `given a saga too large for the import to read, when exporting, then it fails and leaves no file behind`() =
        runTest {
            val phone = bench.phone("phone")
            val note = "α".repeat(SagaCopyFormat.SAGA_LIMIT / 2 + 1)
            val copy = copyOf(listOf(bench.dads(ProgressEvent.Kind.First("f-steps"), lena.id, madeAt, note = note)))

            val thrown =
                assertThrows<SagaCopyException> { phone.files.write(copy, photo = { ByteArray(0) }, progress = {}) }

            assertEquals(SagaCopyError.Failed, thrown.error)
            assertEquals(emptyList<Path>(), phone.copyFiles())
        }

    @Test
    fun `given a copy made at 23 30 UTC, when naming it in Athens, then it is named for the day there`() =
        runTest {
            val lateEvening = Instant.parse("2026-11-22T23:30:00Z")
            val athens = ZoneId.of("Europe/Athens")

            assertEquals("DadSaga 2026-11-23.dadsaga-android", SagaCopyFormat.fileName(lateEvening, athens))
            assertEquals("DadSaga 2026-11-22.dadsaga-android", SagaCopyFormat.fileName(lateEvening, ZoneOffset.UTC))
            val inAthens = bench.phone("athens", zone = athens)
            val made = inAthens.files.write(copyOf(emptyList()).copy(madeAt = lateEvening), { ByteArray(0) }, {})
            assertEquals("DadSaga 2026-11-23.dadsaga-android", made.file.name)
        }

    @Test
    fun `given copies made, when temporary files are discarded, then the folder is gone`() =
        runTest {
            val old = bench.phone("old")
            bench.fill(old)
            val made = bench.make(old).execute(madeAt) {}
            assertTrue(made.file.exists())

            bench.make(old).discardCopies()

            assertFalse(made.file.exists())
            assertFalse(Files.exists(old.copies))
        }

    /** Kotlin only: the copies' folder holds one copy at a time (ADR-0091 §2). */
    @Test
    fun `given a copy made, when another is made, then only the second is left`() =
        runTest {
            val old = bench.phone("old")
            bench.fill(old)
            val first = bench.make(old).execute(madeAt) {}

            val second = bench.make(old).execute(madeAt) {}

            assertFalse(first.file.exists())
            assertTrue(second.file.exists())
            assertEquals(listOf(second.file.parentFile.toPath(), second.file.toPath()), old.copyFiles().sorted())
        }

    /** Kotlin only: a cancel while a photo is fetched deletes the copy's folder too (ADR-0091 §2). */
    @Test
    fun `given a copy being written, when it is cancelled while a photo is fetched, then no folder is left`() =
        runTest {
            val phone = bench.phone("phone")
            val photoID = UUID.randomUUID().toString().uppercase()
            val copy =
                copyOf(
                    listOf(
                        bench.dads(ProgressEvent.Kind.First("f-steps"), lena.id, madeAt, photoIDs = listOf(photoID)),
                    ),
                )
            val fetching = CompletableDeferred<Unit>()
            val writing =
                async {
                    phone.files.write(
                        copy,
                        photo = {
                            fetching.complete(Unit)
                            awaitCancellation()
                        },
                        progress = {},
                    )
                }
            fetching.await()
            assertEquals(1, phone.copyFiles().count { Files.isDirectory(it) })

            writing.cancel()

            assertThrows<CancellationException> { writing.await() }
            assertEquals(emptyList<Path>(), phone.copyFiles())
        }

    /**
     * Kotlin only: a cancel that lands as the write ends, its whole copy written, deletes that copy too (ADR-0091 §7).
     * The writer checks for no cancel after its last progress, so cancelling there lands it every time.
     */
    @Test
    fun `given a copy whose write is ending, when it is cancelled at its last step, then no folder is left`() =
        runTest {
            val phone = bench.phone("phone")
            val copy = copyOf(emptyList())
            val caller = Job()
            val writing =
                async(caller) {
                    phone.files.write(copy, photo = { error("no photo") }, progress = {
                        if (it ==
                            1.0
                        ) {
                            caller.cancel()
                        }
                    })
                }

            assertThrows<CancellationException> { writing.await() }
            assertEquals(emptyList<Path>(), phone.copyFiles())
        }

    /** Kotlin only: what a link in the copies' folder points to is never deleted (ADR-0091 §2). */
    @Test
    fun `given a link in the copies' folder, when temporary files are discarded, then what it points to stays`() =
        runTest {
            val phone = bench.phone("phone")
            val outside = Files.createDirectories(root.resolve("outside"))
            val kept = outside.resolve("kept.txt").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            Files.createDirectories(phone.copies)
            Files.createSymbolicLink(phone.copies.resolve("link"), outside)

            phone.files.discardTemporaryFiles()

            assertFalse(Files.exists(phone.copies, LinkOption.NOFOLLOW_LINKS))
            assertTrue(Files.exists(kept))
        }
}

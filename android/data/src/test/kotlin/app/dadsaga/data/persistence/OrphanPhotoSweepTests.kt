package app.dadsaga.data.persistence

import app.dadsaga.application.day
import app.dadsaga.application.testDad
import app.dadsaga.domain.Child
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.uuidString
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.Instant
import java.util.UUID

/**
 * The Swift core's `OrphanPhotoSweepTests` against the store (ADR-0048 §6). The sweep over the photo files comes with
 * `FilePhotoStore` (2.2b).
 */
class OrphanPhotoSweepTests {
    @TempDir
    lateinit var directory: File

    private val file: File get() = storeFile(directory)

    private val now = Instant.ofEpochSecond(1_750_000_000)

    @Test
    fun `given a row of a kind the app doesn't know, when reading the referenced photos, then its photos are in`() =
        runTest {
            val lena = Child(name = "Λένα", birthDay = day(2023, 11, 14))
            val iris = Child(name = "Ίρις", birthDay = null)
            val store = LocalStore.at(file)
            store.profiles.create(PlayerProfile(id = testDad, children = listOf(lena, iris), heroClassID = "h-chef"))

            fun quest(
                childID: UUID,
                photo: String,
            ) = ProgressEvent(
                authorID = testDad,
                kind = ProgressEvent.Kind.Quest("q1"),
                childID = childID,
                date = now,
                photoIDs = listOf(photo),
            )
            store.progress.add(quest(lena.id, "a"))
            store.progress.add(quest(iris.id, "c"))
            store.progress.add(quest(UUID.randomUUID(), "d"))
            store.profiles.save(FamilyEdit(removedIDs = setOf(iris.id)))
            val dream = UUID.randomUUID().uuidString
            raw(file) {
                it.run(
                    "INSERT INTO event VALUES ('$dream', '${testDad.uuidString}', 'dream', 'd1', " +
                        "'${lena.id.uuidString}', ${now.epochSecond}, 0, NULL)",
                )
                it.run("INSERT INTO event_photo VALUES ('$dream', 0, 'b')")
            }

            val reopened = LocalStore.at(file)

            assertEquals(3, reopened.progress.fetchEvents().size)
            assertEquals(setOf("a", "b", "c", "d"), reopened.progress.referencedPhotoIDs())
        }
}

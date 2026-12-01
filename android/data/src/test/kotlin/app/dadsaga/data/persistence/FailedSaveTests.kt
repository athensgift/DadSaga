package app.dadsaga.data.persistence

import app.dadsaga.application.day
import app.dadsaga.application.testDad
import app.dadsaga.domain.Child
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.domain.HeroEdit
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Skill
import app.dadsaga.domain.StoredSaga
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.Instant
import java.util.UUID

/**
 * The Swift core's `FailedSaveTests`: a write that fails leaves nothing behind (ADR-0048 §1, ADR-0088 §3). Swift's
 * read-only store is a trigger here that refuses one statement. In a write of several statements it refuses a later
 * one, so what is tested is that the transaction rolls back what it had written; a write of one statement (bringing
 * back, the hero, the outfit, deleting an entry) shows the throw and the stored rows unchanged.
 */
class FailedSaveTests {
    @TempDir
    lateinit var directory: File

    private val child = Child(name = "Λένα", birthDay = day(2023, 11, 14))

    /** A store with a family, [events] and a hidden slot. */
    private suspend fun storedSaga(events: List<ProgressEvent> = emptyList()): TestStore {
        val test = TestStore(storeFile(directory))
        test.store.profiles.create(PlayerProfile(id = testDad, children = listOf(child), heroClassID = "h-chef"))
        for (event in events) test.store.progress.add(event)
        test.store.outfit.setChoice(OutfitChoice.Hidden, Skill.PLAY)
        return test
    }

    private fun entry(
        kind: ProgressEvent.Kind = ProgressEvent.Kind.Quest("q1"),
        note: String? = null,
        photoID: String = "photo-a",
    ) = ProgressEvent(
        authorID = testDad,
        kind = kind,
        childID = child.id,
        date = Instant.ofEpochSecond(1_750_000_000),
        note = note,
        photoIDs = listOf(photoID),
    )

    @Test
    fun `given a removed child with an entry, when bringing back or deleting for good fails, then nothing changes`() =
        runTest {
            val removed = Child(name = "Ίρις", birthDay = null)
            val theirs = entry().copy(childID = removed.id, photoIDs = listOf("photo-b"))
            val test = TestStore(storeFile(directory))
            val store = test.store
            store.profiles.create(
                PlayerProfile(id = testDad, children = listOf(child, removed), heroClassID = "h-chef"),
            )
            store.progress.add(theirs)
            store.profiles.save(FamilyEdit(removedIDs = setOf(removed.id)))
            test.refuseWrites("child", "UPDATE")
            test.refuseWrites("child", "DELETE")

            assertThrows<Exception> { store.profiles.bringBack(removed.id) }
            assertThrows<Exception> { store.profiles.deleteForGood(removed.id) }

            val profile = checkNotNull(store.profiles.fetchProfile())
            assertEquals(listOf(child), profile.children)
            assertEquals(listOf(removed), profile.removedChildren)
            assertEquals(listOf(theirs), store.progress.fetchEvents())
        }

    /** Kotlin only: a profile row left without its children would stop onboarding for good (`ProfileExists`). */
    @Test
    fun `given an empty store, when onboarding fails writing the children, then no profile is stored`() =
        runTest {
            val test = TestStore(storeFile(directory))
            test.refuseWrites("child", "INSERT")

            assertThrows<Exception> {
                test.store.profiles.create(
                    PlayerProfile(id = testDad, children = listOf(child), heroClassID = "h-chef"),
                )
            }

            assertNull(test.store.profiles.fetchProfile())
            assertEquals(0L, raw(test.file) { it.long("SELECT COUNT(*) FROM profile") })
        }

    @Test
    fun `given a store that can't be written, when adding an event fails, then the events read back are unchanged`() =
        runTest {
            val stored = entry()
            val test = storedSaga(listOf(stored))
            test.refuseWrites("event_photo", "INSERT")

            assertThrows<Exception> {
                test.store.progress.add(
                    entry(ProgressEvent.Kind.Boss("b1"), photoID = "photo-b"),
                )
            }

            assertEquals(listOf(stored), test.store.progress.fetchEvents())
        }

    @Test
    fun `given a first whose save failed, when the dad tries again, then it is tried, not called already recorded`() =
        runTest {
            val test = storedSaga()
            test.refuseWrites("event_photo", "INSERT")
            val first = entry(ProgressEvent.Kind.First("f-steps"))

            assertThrows<Exception> { test.store.progress.addUnlessRecorded(first) }
            assertThrows<Exception> { test.store.progress.addUnlessRecorded(first) }

            assertTrue(
                test.store.progress
                    .fetchEvents()
                    .isEmpty(),
            )
        }

    @Test
    fun `given a stored entry, when an update fails, then the entry keeps its note and photos`() =
        runTest {
            val stored = entry(note = "Πρώτα")
            val test = storedSaga(listOf(stored))
            test.refuseWrites("event_photo", "DELETE")

            assertThrows<Exception> { test.store.progress.update(stored.copy(note = "Άλλο", photoIDs = emptyList())) }

            assertEquals(listOf(stored), test.store.progress.fetchEvents())
        }

    @Test
    fun `given a stored entry, when deleting it fails, then the entry is still there`() =
        runTest {
            val stored = entry()
            val test = storedSaga(listOf(stored))
            // The cascade deletes the photo rows after the entry's row: refusing them fails the entry's delete.
            test.refuseWrites("event_photo", "DELETE")

            assertThrows<Exception> { test.store.progress.delete(stored.id) }

            assertEquals(listOf(stored), test.store.progress.fetchEvents())
        }

    @Test
    fun `given a stored family, when a family or hero edit fails, then the stored family and hero are read back`() =
        runTest {
            val test = storedSaga()
            test.refuseWrites("child", "INSERT")
            test.refuseWrites("profile", "UPDATE")
            val other = Child(name = "Νίκος", birthDay = day(2024, 3, 9))

            assertThrows<Exception> {
                test.store.profiles.save(FamilyEdit(added = listOf(other), removedIDs = setOf(child.id)))
            }
            assertThrows<Exception> { test.store.profiles.save(HeroEdit(heroClassID = "h-smart")) }

            val profile = test.store.profiles.fetchProfile()
            assertEquals(listOf(child), profile?.children)
            assertEquals(emptyList<Child>(), profile?.removedChildren)
            assertEquals("h-chef", profile?.heroClassID)
        }

    @Test
    fun `given a stored outfit choice, when changing it fails, then the stored choice is read back`() =
        runTest {
            val test = storedSaga()
            test.refuseWrites("outfit", "UPDATE")

            assertThrows<Exception> { test.store.outfit.setChoice(OutfitChoice.Item("g-mug"), Skill.PLAY) }

            assertEquals(Outfit(mapOf(Skill.PLAY to OutfitChoice.Hidden)), test.store.outfit.fetchOutfit())
        }

    @Test
    fun `given a stored saga, when erasing it fails, then the saga is still there`() =
        runTest {
            val stored = entry()
            val test = storedSaga(listOf(stored))
            // The profile goes last: every other table's deletes have run when it fails.
            test.refuseWrites("profile", "DELETE")

            assertThrows<Exception> { test.store.wholeSaga.eraseAll() }

            assertEquals(listOf(stored), test.store.progress.fetchEvents())
            assertEquals(
                listOf(child),
                test.store.profiles
                    .fetchProfile()
                    ?.children,
            )
            assertEquals(Outfit(mapOf(Skill.PLAY to OutfitChoice.Hidden)), test.store.outfit.fetchOutfit())
        }

    /** Kotlin only: a restore whose photo rows, all but last, are refused rolls back every row (ADR-0091 §6). */
    @Test
    fun `given a stored saga, when replacing it fails on a photo row, then every row is as it was`() =
        runTest {
            val test = storedSaga(listOf(entry(note = "Πρώτα")))
            val before = test.store.wholeSaga.readAll()
            val other = Child(name = "Νίκος", birthDay = null)
            val copy =
                StoredSaga(
                    profile = PlayerProfile(id = UUID.randomUUID(), children = listOf(other), heroClassID = "h-coach"),
                    events = listOf(entry(photoID = "photo-b").copy(childID = other.id)),
                    outfit = Outfit(mapOf(Skill.CARE to OutfitChoice.Item("g-mug"))),
                    kept = KeptStanding(titleID = "t1"),
                )
            test.refuseWrites("event_photo", "INSERT")

            assertThrows<Exception> { test.store.wholeSaga.replaceAll(copy) }

            assertEquals(before, test.store.wholeSaga.readAll())
        }

    /** Kotlin only: a restore at onboarding, with nothing stored yet (ADR-0091 §6). */
    @Test
    fun `given an empty store, when a saga replaces it, then it is read back whole`() =
        runTest {
            val test = TestStore(storeFile(directory))
            val removed = Child(name = "Ίρις", birthDay = day(2022, 3, 1))
            val saga =
                StoredSaga(
                    profile =
                        PlayerProfile(
                            id = testDad,
                            children = listOf(child),
                            heroClassID = "h-chef",
                            removedChildren = listOf(removed),
                        ),
                    // The store reads events by date, then id: the second a second later, so the order expected is
                    // the one the store keeps, never the one two random ids happen to give.
                    events =
                        listOf(
                            entry(note = "Πρώτα"),
                            entry(ProgressEvent.Kind.First("f-smile"), photoID = "photo-b")
                                .let { it.copy(childID = removed.id, date = it.date.plusSeconds(1)) },
                        ),
                    outfit =
                        Outfit(
                            mapOf(Skill.PLAY to OutfitChoice.Hidden, Skill.CARE to OutfitChoice.Item("g-mug")),
                        ),
                    kept = KeptStanding(titleID = "t1", seenTitleID = "t0"),
                )

            test.store.wholeSaga.replaceAll(saga)

            assertEquals(saga, test.store.wholeSaga.readAll())
        }
}

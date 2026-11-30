package app.dadsaga.data.persistence

import app.dadsaga.application.day
import app.dadsaga.application.testDad
import app.dadsaga.domain.Child
import app.dadsaga.domain.HeroEdit
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.PlayerProfile
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** The Swift core's `TitlesStoreTests`: what the profile row keeps for titles (ADR-0055 §5). */
class TitlesStoreTests {
    @TempDir
    lateinit var directory: File

    private fun store() = LocalStore.at(storeFile(directory))

    private val profile =
        PlayerProfile(
            id = testDad,
            children = listOf(Child(name = "Ελένη", birthDay = day(2024, 3, 1))),
            heroClassID = "h-cool",
        )

    @Test
    fun `given a new saga, when the profile is saved, then nothing is kept, and edits keep the title`() =
        runTest {
            val store = store()
            assertEquals(KeptStanding(), store.standing.fetchKept())
            store.standing.keep("t1", threeTitles)
            assertEquals(KeptStanding(), store.standing.fetchKept())

            store.profiles.create(profile)
            assertEquals(KeptStanding(), store.standing.fetchKept())
            store.standing.keep("t2", threeTitles)
            store.standing.markSeen("t2")
            store.profiles.save(HeroEdit(heroClassID = "h-super"))

            assertEquals(KeptStanding(titleID = "t2", seenTitleID = "t2"), store.standing.fetchKept())
        }

    @Test
    fun `given a card closed for a title an Undo took back, when the title held is marked seen, then it goes back`() =
        runTest {
            val store = store()
            store.profiles.create(profile)
            store.standing.keep("t1", threeTitles)
            store.standing.markSeen("t2")

            store.standing.markSeen("t1")

            assertEquals(KeptStanding(titleID = "t1", seenTitleID = "t1"), store.standing.fetchKept())
        }

    @Test
    fun `given a kept title, when a lower one is kept after it, then the higher stays, and a higher one replaces it`() =
        runTest {
            val store = store()
            store.profiles.create(profile)
            store.standing.keep("t1", threeTitles)

            store.standing.keep("t0", threeTitles)
            assertEquals("t1", store.standing.fetchKept().titleID)

            store.standing.keep("t2", threeTitles)
            assertEquals("t2", store.standing.fetchKept().titleID)
        }

    @Test
    fun `given a kept title this version doesn't know, when a known one is kept, then the unknown one stays`() =
        runTest {
            val store = store()
            store.profiles.create(profile)
            store.standing.keep("t-from-a-newer-version", threeTitles)

            store.standing.keep("t2", threeTitles)

            assertEquals("t-from-a-newer-version", store.standing.fetchKept().titleID)
        }

    @Test
    fun `given no family yet, when a title is marked seen, then nothing is written`() =
        runTest {
            val store = store()

            store.standing.markSeen("t2")

            assertEquals(KeptStanding(), store.standing.fetchKept())
        }

    @Test
    fun `given a kept title, when the dad starts over, then it goes with the saga`() =
        runTest {
            val store = store()
            store.profiles.create(profile)
            store.standing.keep("t2", threeTitles)

            store.wholeSaga.eraseAll()
            store.profiles.create(profile)

            assertEquals(KeptStanding(), store.standing.fetchKept())
        }
}

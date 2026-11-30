package app.dadsaga.data.persistence

import app.dadsaga.application.day
import app.dadsaga.application.testDad
import app.dadsaga.domain.Child
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.uuidString
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.io.File

/**
 * The Swift core's `StoredBirthDayTests`: only an empty birth day means "not born yet" (ADR-0053 §1). A day the
 * calendar doesn't have is a damaged row: reading it fails, rather than quietly making a born child not born. Swift's
 * partly filled day columns can't exist here: the day is one column.
 */
class StoredBirthDayTests {
    @TempDir
    lateinit var directory: File

    private val file: File get() = storeFile(directory)

    private val child = Child(name = "Άννα", birthDay = day(2025, 3, 15))

    /** The child stored by the app, then [sql] run on the file, as a damaged or newer store could have left it. */
    private suspend fun storeChild(sql: String) {
        LocalStore.at(file).profiles.create(PlayerProfile(id = testDad, children = listOf(child), heroClassID = "h"))
        raw(file) { it.run(sql) }
    }

    @ParameterizedTest
    @ValueSource(strings = ["2024-02-30", "not a day", "2025-3-15", ""])
    fun `given a stored child with a day the calendar doesn't have, when reading, then it fails`(stored: String) =
        runTest {
            storeChild("UPDATE child SET birth_day = '$stored'")

            val thrown = assertThrows<StoredDataException> { LocalStore.at(file).profiles.fetchProfile() }

            assertEquals(StoredDataError.UnreadableBirthDay(child.id.uuidString), thrown.error)
        }

    @Test
    fun `given a stored child with no birth day, when reading, then the child is not born yet`() =
        runTest {
            storeChild("UPDATE child SET birth_day = NULL")

            val profile = checkNotNull(LocalStore.at(file).profiles.fetchProfile())

            assertEquals(false, profile.children.first().isBorn)
        }

    /** Kotlin only: ids are text, so one that isn't a UUID is a damaged row too. */
    @Test
    fun `given a stored id that isn't a UUID, when reading, then the read throws, never a guess`() =
        runTest {
            storeChild("UPDATE child SET id = '1-1-1-1-1'")

            val thrown = assertThrows<StoredDataException> { LocalStore.at(file).profiles.fetchProfile() }

            assertEquals(StoredDataError.UnreadableID("1-1-1-1-1"), thrown.error)
        }
}

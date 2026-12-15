package app.dadsaga.data.persistence

import androidx.sqlite.SQLiteConnection
import app.dadsaga.application.day
import app.dadsaga.application.testDad
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildEdit
import app.dadsaga.domain.ChildField
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.domain.HeroEdit
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.SkinTone
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/**
 * The Swift core's `StoreVersioningTests` that have an Android twin, and Android's own: a store that can't be opened
 * is refused, its file left byte for byte as it was, and nothing takes its place (ADR-0026 §1, ADR-0048 §4,
 * ADR-0088 §4).
 */
class StoreVersioningTests {
    @TempDir
    lateinit var directory: File

    private val storeFile: File get() = storeFile(directory)

    private fun SQLiteConnection.text(sql: String): String =
        prepare(sql).use { statement ->
            statement.step()
            statement.getText(0)
        }

    /** A store made by the app, then closed, as a phone leaves it. */
    private suspend fun storeMadeByTheApp() = StoreConnection(storeFile).database().close()

    @Test
    fun `given the store folder can't be made, when reading, then it throws, and once it can the same store opens`() =
        runTest {
            val folder = storeFile.parentFile
            folder.writeText("not a folder")
            val store = TestStore(storeFile)

            assertThrows<Exception> { store.store.profiles.fetchProfile() }
            assertEquals("not a folder", folder.readText())

            folder.delete()
            assertNull(store.store.profiles.fetchProfile())
            store.connection.database().close()
        }

    @Test
    fun `given a store file that is not a database, when reading, then it throws and the file is unchanged`() =
        runTest {
            storeFile.parentFile.mkdirs()
            val junk = ByteArray(4096) { 0x42 }
            storeFile.writeBytes(junk)

            assertThrows<Exception> { StoreConnection(storeFile).database() }

            assertArrayEquals(junk, storeFile.readBytes())
        }

    /** Kotlin only: a newer build's store is refused, never taken down to this version by deleting it. */
    @Test
    fun `given a store from a newer version, when opening, then it throws and the file is unchanged`() =
        runTest {
            storeMadeByTheApp()
            raw(storeFile) { it.run("PRAGMA user_version = 3") }
            val before = storeFile.readBytes()
            val driver = CountingDriver()

            assertThrows<IllegalStateException> { StoreConnection(storeFile, driver).database() }

            assertArrayEquals(before, storeFile.readBytes())
            assertEquals(0, driver.openConnections)
        }

    /** Kotlin only: a phone that ran an earlier `develop` build is refused until DadSaga is reinstalled. */
    @Test
    fun `given a store of this version with another identity, when opening, then it throws and the file stays`() =
        runTest {
            storeMadeByTheApp()
            raw(storeFile) { it.run("UPDATE room_master_table SET identity_hash = 'earlier'") }
            val before = storeFile.readBytes()
            val driver = CountingDriver()

            assertThrows<IllegalStateException> { StoreConnection(storeFile, driver).database() }

            assertArrayEquals(before, storeFile.readBytes())
            assertEquals(0, driver.openConnections)
        }

    /** Kotlin only: one of version 2's columns is already there, so the migration fails on it. */
    @Test
    fun `given a version 1 store that can't migrate, when opening, then it throws each time and the file stays`() =
        runTest {
            storeFile.parentFile.mkdirs()
            File("src/test/resources/store/v1/DadSaga.db").copyTo(storeFile)
            raw(storeFile) { it.run("ALTER TABLE child ADD COLUMN glasses TEXT") }
            val before = storeFile.readBytes()
            val driver = CountingDriver()
            val connection = StoreConnection(storeFile, driver)

            repeat(2) {
                assertThrows<Exception> { connection.database() }

                assertArrayEquals(before, storeFile.readBytes())
                assertEquals(0, driver.openConnections)
            }
        }

    /**
     * Kotlin only: an open whose caller is cancelled halfway finishes and is kept, so no connection is left on the file
     * outside the store, and the next call gets that database.
     */
    @Test
    fun `given an open whose caller is cancelled, when the next call comes, then it gets the one database opened`() =
        runTest {
            val driver = CountingDriver()
            val connection = StoreConnection(storeFile, driver)
            lateinit var caller: Job
            driver.onOpen = { caller.cancel() }
            caller = launch(Dispatchers.Default, start = CoroutineStart.LAZY) { connection.database() }

            caller.start()
            caller.join()
            driver.onOpen = {}
            val database = connection.database()

            assertTrue(caller.isCancelled)
            assertEquals(1, driver.openConnections)
            database.close()
            assertEquals(0, driver.openConnections)
        }

    /**
     * Kotlin only: the rollback journal, never write-ahead logging (ADR-0088 §3, Rejected): bytes 18 and 19 of
     * SQLite's header are 1 for it, 2 for WAL.
     */
    @Test
    fun `given a new store, when it opens, then it keeps the rollback journal`() =
        runTest {
            storeMadeByTheApp()

            val header = storeFile.readBytes()

            assertEquals(listOf<Byte>(1, 1), listOf(header[18], header[19]))
        }

    /** Kotlin only: the lock around the open. */
    @Test
    fun `given two callers at once, when the store opens, then both get one database`() =
        runTest {
            val connection = StoreConnection(storeFile)

            val first = async(Dispatchers.Default) { connection.database() }
            val second = async(Dispatchers.Default) { connection.database() }

            val database = first.await()
            assertSame(database, second.await())
            database.close()
        }

    /** Kotlin only: with CI's check that the exported schema is committed, the commit is the schema the code makes. */
    @Test
    fun `given a new store, when it opens, then its identity is the committed schema's of its version`() =
        runTest {
            storeMadeByTheApp()
            val (version, stored) =
                raw(storeFile) {
                    it.long("PRAGMA user_version") to it.text("SELECT identity_hash FROM room_master_table")
                }

            assertEquals(committedIdentity(version), stored)
        }

    /**
     * Kotlin only: schema 1 is frozen with Android 1.0 (ADR-0088 §6, ADR-0083 §4). An entity edit that records `1.json`
     * again fails here, whatever version the code is at; a change is version 2 with a migration.
     */
    @Test
    fun `given schema 1, when reading its committed identity, then it is the one 1-0 shipped`() {
        assertEquals(SCHEMA_1_IDENTITY, committedIdentity(1))
    }

    private fun committedIdentity(version: Long): String {
        val schemas = File(checkNotNull(System.getProperty(SCHEMAS_PROPERTY)) { "$SCHEMAS_PROPERTY is not set" })
        val schema = schemas.resolve("app.dadsaga.data.persistence.DadSagaDatabase/$version.json")
        return Json
            .parseToJsonElement(schema.readText())
            .jsonObject
            .getValue("database")
            .jsonObject
            .getValue("identityHash")
            .jsonPrimitive.content
    }

    private fun store() = LocalStore.at(storeFile)

    @Test
    fun `given a removed child, when an edit renames, removes or re-adds them, then their row stays as it was`() =
        runTest {
            val lena = Child(name = "Λένα", birthDay = day(2020, 1, 1))
            val iris = Child(name = "Ίρις", birthDay = null)
            val store = store()
            store.profiles.create(
                PlayerProfile(
                    id = testDad,
                    children = listOf(lena),
                    heroClassID = "chef",
                    removedChildren = listOf(iris),
                ),
            )
            val renamed = iris.copy(name = "Άλλη")

            store.profiles.save(FamilyEdit(changed = listOf(ChildEdit(renamed, setOf(ChildField.NAME)))))
            store.profiles.save(FamilyEdit(removedIDs = setOf(iris.id)))
            store.profiles.save(FamilyEdit(added = listOf(renamed)))

            assertEquals(listOf(lena), store.profiles.fetchProfile()?.children)
            assertEquals(
                listOf(iris),
                store.wholeSaga
                    .readAll()
                    ?.profile
                    ?.removedChildren,
            )
            assertEquals(2L, raw(storeFile) { it.long("SELECT COUNT(*) FROM child") })
        }

    @Test
    fun `given a dad onboarded, when his hero and family are edited and reopened, then his id is the first`() =
        runTest {
            val id = UUID.randomUUID()
            val lena = Child(name = "Λένα", birthDay = day(2020, 1, 1))
            store().profiles.create(PlayerProfile(id = id, children = listOf(lena), heroClassID = "chef"))
            store().profiles.save(HeroEdit(heroClassID = "h-cool", dadSkinTone = SkinTone.DARK))
            store().profiles.save(FamilyEdit(added = listOf(Child(name = "Νίκος", birthDay = null))))

            val reopened = checkNotNull(store().profiles.fetchProfile())

            assertEquals(id, reopened.id)
            assertEquals("h-cool", reopened.heroClassID)
            assertEquals(2, reopened.children.size)
        }

    @Test
    fun `given a family, when a child is renamed, one removed and one added, then it reads so, the removed apart`() =
        runTest {
            val store = store()
            val lena = Child(name = "Λένα", birthDay = day(2020, 1, 1))
            val nikos = Child(name = "Νίκος", birthDay = day(2020, 1, 1))
            store.profiles.create(PlayerProfile(id = testDad, children = listOf(lena, nikos), heroClassID = "chef"))
            val renamed = lena.copy(name = "Ελένη")
            val anna = Child(name = "Άννα", birthDay = CalendarDay.of(Instant.now(), ZoneOffset.UTC))

            store.profiles.save(
                FamilyEdit(
                    added = listOf(anna),
                    removedIDs = setOf(nikos.id),
                    changed = listOf(ChildEdit(renamed, setOf(ChildField.NAME))),
                ),
            )

            assertEquals(
                PlayerProfile(
                    id = testDad,
                    children = listOf(renamed, anna),
                    heroClassID = "chef",
                    removedChildren = listOf(nikos),
                ),
                store.profiles.fetchProfile(),
            )
        }

    @Test
    fun `given a child not born yet, when saved with a birth day, then the same child reads back born on it`() =
        runTest {
            val baby = Child(name = "Μπέμπης", birthDay = null)
            store().profiles.create(PlayerProfile(id = testDad, children = listOf(baby), heroClassID = "chef"))
            val born = baby.copy(birthDay = day(2026, 11, 1))

            store().profiles.save(FamilyEdit(changed = listOf(ChildEdit(born, setOf(ChildField.BIRTH_DAY)))))

            val children = store().profiles.fetchProfile()?.children
            assertEquals(listOf(born), children)
            assertEquals(baby.id, children?.first()?.id)
        }

    @Test
    fun `given a born child, when the family is saved without a birth day, then the child reads back not born yet`() =
        runTest {
            val lena = Child(name = "Λένα", birthDay = day(2025, 6, 2))
            store().profiles.create(PlayerProfile(id = testDad, children = listOf(lena), heroClassID = "chef"))
            val unborn = lena.copy(birthDay = null)

            store().profiles.save(FamilyEdit(changed = listOf(ChildEdit(unborn, setOf(ChildField.BIRTH_DAY)))))

            val child =
                store()
                    .profiles
                    .fetchProfile()
                    ?.children
                    ?.first()
            assertEquals(lena.id, child?.id)
            assertEquals(false, child?.isBorn)
        }

    @Test
    fun `given a saved dad, when his look and partner answer change, then the new ones come back after a reopen`() =
        runTest {
            val lena = Child(name = "Λένα", birthDay = day(2025, 6, 2))
            val dad =
                PlayerProfile(
                    id = testDad,
                    children = listOf(lena),
                    heroClassID = "chef",
                    dadSkinTone = SkinTone.MEDIUM,
                )
            store().profiles.create(dad)
            val look =
                DadAppearance(
                    hair = DadAppearance.Hair.CURLY,
                    hairColor = DadAppearance.HairColor.GREY,
                    beard = DadAppearance.Beard.NONE,
                    glasses = DadAppearance.Glasses.ROUND_UNDER_HEROS,
                )

            store().profiles.save(
                HeroEdit(hair = look.hair, hairColor = look.hairColor, beard = look.beard, glasses = look.glasses),
            )
            store().profiles.save(FamilyEdit(hasPartner = !dad.hasPartner))

            assertEquals(dad.copy(dadAppearance = look, hasPartner = !dad.hasPartner), store().profiles.fetchProfile())
        }

    /**
     * Kotlin only: two children at one position come in Swift's order of their ids, the uppercase `uuidString`s, never
     * `UUID.compareTo`'s, which compares signed longs and orders these two the other way round.
     */
    @Test
    fun `given two children at one position, when reading the family, then they come in Swift's order of their ids`() =
        runTest {
            val high = Child(id = UUID.fromString("80000000-0000-4000-8000-000000000000"), name = "Α", birthDay = null)
            val low = Child(id = UUID.fromString("0FFFFFFF-0000-4000-8000-000000000000"), name = "Β", birthDay = null)
            store().profiles.create(PlayerProfile(id = testDad, children = listOf(high, low), heroClassID = "chef"))
            raw(storeFile) { it.run("UPDATE child SET position = 0") }

            val children = store().profiles.fetchProfile()?.children

            assertTrue(high.id < low.id)
            assertEquals(listOf(low, high), children)
        }

    private companion object {
        /** Set by `dadsaga.room` on every test task. */
        const val SCHEMAS_PROPERTY = "dadsaga.room.schemas"

        /** Room's identity hash of schema 1, as Android 1.0 shipped it (`1.json`'s `identityHash`). */
        const val SCHEMA_1_IDENTITY = "a5e492dc086ff104ffc53d689f790e8d"
    }
}

package app.dadsaga.data.persistence

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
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
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * The Swift core's `StoreVersioningTests` that have an Android twin, and Android's own: a store that can't be opened
 * is refused, its file left byte for byte as it was, and nothing takes its place (ADR-0026 §1, ADR-0048 §4,
 * ADR-0088 §4).
 */
class StoreVersioningTests {
    @TempDir
    lateinit var directory: File

    private val storeFile: File get() = directory.resolve("databases/DadSaga.db")

    /** A connection the app never makes, for rows and versions its code can't write. */
    private fun <T> raw(block: (SQLiteConnection) -> T): T {
        val connection = BundledSQLiteDriver().open(storeFile.path)
        try {
            return block(connection)
        } finally {
            connection.close()
        }
    }

    private fun SQLiteConnection.run(sql: String) = prepare(sql).use { it.step() }

    private fun SQLiteConnection.text(sql: String): String =
        prepare(sql).use { statement ->
            statement.step()
            statement.getText(0)
        }

    /** A version 1 store made by the app, then closed, as a phone leaves it. */
    private suspend fun storeMadeByTheApp() = StoreConnection(storeFile).database().close()

    @Test
    fun `given the store folder can't be made, when reading, then it throws, and once it can the same store opens`() =
        runTest {
            val folder = storeFile.parentFile
            folder.writeText("not a folder")
            val connection = StoreConnection(storeFile)

            assertThrows<Exception> { connection.database() }
            assertEquals("not a folder", folder.readText())

            folder.delete()
            connection.database().close()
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

    /** Kotlin only: a newer build's store is refused, never taken down to version 1 by deleting it. */
    @Test
    fun `given a store from a newer version, when opening, then it throws and the file is unchanged`() =
        runTest {
            storeMadeByTheApp()
            raw { it.run("PRAGMA user_version = 2") }
            val before = storeFile.readBytes()
            val driver = CountingDriver()

            assertThrows<IllegalStateException> { StoreConnection(storeFile, driver).database() }

            assertArrayEquals(before, storeFile.readBytes())
            assertEquals(0, driver.openConnections)
        }

    /** Kotlin only: a phone that ran an earlier `develop` build is refused until DadSaga is reinstalled. */
    @Test
    fun `given a version 1 store with another identity, when opening, then it throws and the file is unchanged`() =
        runTest {
            storeMadeByTheApp()
            raw { it.run("UPDATE room_master_table SET identity_hash = 'earlier'") }
            val before = storeFile.readBytes()
            val driver = CountingDriver()

            assertThrows<IllegalStateException> { StoreConnection(storeFile, driver).database() }

            assertArrayEquals(before, storeFile.readBytes())
            assertEquals(0, driver.openConnections)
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
    fun `given a new store, when it opens, then its identity is the committed schema's`() =
        runTest {
            storeMadeByTheApp()
            val schemas = File(checkNotNull(System.getProperty(SCHEMAS_PROPERTY)) { "$SCHEMAS_PROPERTY is not set" })
            val schema = schemas.resolve("app.dadsaga.data.persistence.DadSagaDatabase/1.json")
            val committed =
                Json
                    .parseToJsonElement(schema.readText())
                    .jsonObject
                    .getValue("database")
                    .jsonObject
                    .getValue("identityHash")
                    .jsonPrimitive.content

            val stored = raw { it.text("SELECT identity_hash FROM room_master_table") }

            assertEquals(committed, stored)
        }

    private companion object {
        /** Set by `dadsaga.room` on every test task. */
        const val SCHEMAS_PROPERTY = "dadsaga.room.schemas"
    }
}

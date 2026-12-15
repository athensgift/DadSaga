package app.dadsaga.data.persistence

import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.useReaderConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files

/**
 * Opens the saga's database on first use and keeps it open (ADR-0026 §1, ADR-0088 §4). If opening fails, that call
 * throws what failed and the next one tries again. Nothing is created in its place, deleted or reset: no destructive
 * fallback, and the bundled driver, whose SQLite deletes no file it finds corrupt (§2).
 */
internal class StoreConnection(
    /** `Context.getDatabasePath(…)` in the app; a temporary folder's file in the tests. */
    private val file: File,
    /**
     * Always the bundled driver, or the tests' wrapper of it that counts connections; never `AndroidSQLiteDriver`,
     * whose error handler deletes a store it finds corrupt (ADR-0088 §2).
     */
    private val driver: SQLiteDriver = BundledSQLiteDriver(),
) {
    private val mutex = Mutex()
    private var opened: DadSagaDatabase? = null

    /**
     * Under the lock, so two callers never open the store twice. An open that has started finishes, and is kept, even
     * if its caller is cancelled (as a write that has started does, ADR-0087 §4): Room's pool loses a connection it
     * opened for a caller cancelled before it got it, and that connection would stay open on the file.
     */
    suspend fun database(): DadSagaDatabase =
        mutex.withLock {
            withContext(NonCancellable) { opened ?: open().also { opened = it } }
        }

    private suspend fun open(): DadSagaDatabase {
        withContext(Dispatchers.IO) { Files.createDirectories(file.toPath().toAbsolutePath().parent) }
        val database =
            Room
                .databaseBuilder<DadSagaDatabase>(name = file.path)
                .setDriver(driver)
                .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
                .setSingleConnectionPool()
                .setQueryCoroutineContext(Dispatchers.IO)
                .build()
        // Room opens lazily: this read creates the store, or migrates it and checks its version and identity, now.
        var isOpen = false
        try {
            database.useReaderConnection { connection ->
                connection.usePrepared("SELECT 1") { statement -> statement.step() }
            }
            isOpen = true
        } finally {
            // Off the caller's thread, which may be the main one.
            if (!isOpen) withContext(Dispatchers.IO) { database.close() }
        }
        return database
    }
}

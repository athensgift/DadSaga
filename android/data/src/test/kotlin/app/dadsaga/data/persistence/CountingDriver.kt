package app.dadsaga.data.persistence

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * The bundled driver, counting the connections it has open, so a test can see that a refused or cancelled open left
 * none behind. [onOpen] runs before each connection is opened.
 */
internal class CountingDriver(
    private val driver: SQLiteDriver = BundledSQLiteDriver(),
) : SQLiteDriver by driver {
    private val open = AtomicInteger()

    @Volatile
    var onOpen: () -> Unit = {}

    val openConnections: Int get() = open.get()

    override fun open(fileName: String): SQLiteConnection {
        onOpen()
        val connection = driver.open(fileName)
        open.incrementAndGet()
        val closed = AtomicBoolean()
        return object : SQLiteConnection by connection {
            // Room may close a connection twice; it is counted once.
            override fun close() {
                connection.close()
                if (closed.compareAndSet(false, true)) open.decrementAndGet()
            }
        }
    }
}

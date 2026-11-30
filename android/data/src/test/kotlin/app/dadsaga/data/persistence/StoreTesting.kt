package app.dadsaga.data.persistence

import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadTitle
import app.dadsaga.domain.LocalizedText
import java.io.File

// The store tests' tools (ADR-0088 §8): a store on a real file, a connection the app never makes, a write the store
// refuses, and the rows a write changed.

/** The file a test's store lives in, in JUnit's temporary folder. */
internal fun storeFile(directory: File): File = directory.resolve("databases/${LocalStore.FILE_NAME}")

/** A store on [file] with its connection, so a test can reach the database it opens. A new one is a reopened store. */
internal class TestStore(
    val file: File,
) {
    val connection = StoreConnection(file)
    val store = LocalStore(connection)

    /**
     * Every `op` (`INSERT`, `UPDATE` or `DELETE`) on [table] fails from now on, through the store's own connection:
     * the twin of the Swift tests' read-only store. `ABORT` fails the statement, and the repository's transaction
     * rolls back what it wrote before it.
     */
    suspend fun refuseWrites(
        table: String,
        op: String,
    ) = execute(
        "CREATE TRIGGER refuse_${op.lowercase()}_$table BEFORE $op ON $table BEGIN SELECT RAISE(ABORT, 'refused'); END",
    )

    /**
     * The rows [act] wrote, as `(table, op)` in the order written: Swift's `changes { }` at row level. A write rolled
     * back logs nothing, as SwiftData's history keeps only saved transactions. A write of equal values logs nothing
     * only if no statement ran.
     */
    suspend fun writes(act: suspend () -> Unit): List<RowWrite> {
        execute("CREATE TEMP TABLE IF NOT EXISTS write_log (seq INTEGER PRIMARY KEY, tbl TEXT, op TEXT)")
        for (table in TABLES) {
            for (op in OPS) {
                execute(
                    "CREATE TEMP TRIGGER IF NOT EXISTS log_${op.lowercase()}_$table AFTER $op ON main.$table " +
                        "BEGIN INSERT INTO write_log (tbl, op) VALUES ('$table', '${op.lowercase()}'); END",
                )
            }
        }
        execute("DELETE FROM write_log")
        act()
        return connection.database().useWriterConnection { transactor ->
            transactor.usePrepared("SELECT tbl, op FROM write_log ORDER BY seq") { statement ->
                buildList { while (statement.step()) add(RowWrite(statement.getText(0), statement.getText(1))) }
            }
        }
    }

    private suspend fun execute(sql: String) = connection.database().useWriterConnection { it.executeSQL(sql) }

    private companion object {
        val TABLES = listOf("profile", "child", "event", "event_photo", "outfit")
        val OPS = listOf("INSERT", "UPDATE", "DELETE")
    }
}

/** One row written: its table and `insert`, `update` or `delete`. */
internal data class RowWrite(
    val table: String,
    val op: String,
)

/**
 * A connection the app never makes, for rows and values its code can't write, and for reading columns. It waits for
 * the store's connection, which Room may still be reading on just after a write returns (its invalidation tracker).
 */
internal fun <T> raw(
    file: File,
    block: (SQLiteConnection) -> T,
): T {
    val connection = BundledSQLiteDriver().open(file.path)
    try {
        connection.run("PRAGMA busy_timeout = 5000")
        return block(connection)
    } finally {
        connection.close()
    }
}

internal fun SQLiteConnection.run(sql: String) = prepare(sql).use { it.step() }

/** The first column of the first row [sql] reads. */
internal fun SQLiteConnection.long(sql: String): Long =
    prepare(sql).use { statement ->
        check(statement.step()) { "No row: $sql" }
        statement.getLong(0)
    }

/** Each child's position, by name. */
internal fun SQLiteConnection.childPositions(): Map<String, Int> =
    prepare("SELECT name, position FROM child").use { statement ->
        buildMap { while (statement.step()) put(statement.getText(0), statement.getLong(1).toInt()) }
    }

/** Swift's `ContentCatalog.threeTitles`: `t0`, `t1` and `t2`, in that order. */
internal val threeTitles: ContentCatalog =
    ContentCatalog(
        worlds = emptyList(),
        quests = emptyList(),
        bosses = emptyList(),
        firsts = emptyList(),
        titles =
            (0..2).map { order ->
                DadTitle(
                    id = "t$order",
                    order = order,
                    minCards = order,
                    minXP = order * 20,
                    name = LocalizedText(el = "x", en = "x"),
                )
            },
    )

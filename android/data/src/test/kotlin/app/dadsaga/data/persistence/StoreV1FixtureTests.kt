package app.dadsaga.data.persistence

import androidx.sqlite.SQLiteConnection
import app.dadsaga.data.sagacopy.SagaCopyFixture
import app.dadsaga.domain.ChildEdit
import app.dadsaga.domain.ChildField
import app.dadsaga.domain.ChildLook
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.FamilyEdit
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.security.MessageDigest

/**
 * Kotlin only: the store Android 1.0 writes, opened by every later version (ADR-0088 §6, ADR-0083 §4). The file in
 * `src/test/resources/store/v1` was written on the JVM by the store code of Android 1.0.0 (1), the build promoted to
 * Play production: the copy fixture's saga (a family with a removed child, entries with photos and one by the
 * partner, an outfit, the kept title), saved whole and closed. It is never recorded again: its SHA-256 is pinned here.
 * Every later version opens it through its migrations, and these tests read it back there (ADR-0131 §4).
 * `SagaCopyFixture.copy.saga` is this file's expected value as well as the format-1 copy's: both are 1.0's, with no
 * child's look chosen.
 */
class StoreV1FixtureTests {
    @TempDir
    lateinit var directory: File

    private val fixture = File("src/test/resources/store/v1/DadSaga.db")

    @Test
    fun `given the 1-0 store, when hashing it, then it is the file the 1-0 code wrote`() {
        val digest = MessageDigest.getInstance("SHA-256").digest(fixture.readBytes())

        assertEquals(STORE_SHA256, digest.joinToString("") { "%02x".format(it) })
    }

    @Test
    fun `given the 1-0 store, when this version opens it, then it reads the whole saga back`() =
        runTest {
            // A copy: opening a store may write to it, and the committed file stays as 1.0 left it.
            val file = storeFile(directory)
            fixture.copyTo(file)

            val read = LocalStore.at(file).wholeSaga.readAll()

            assertEquals(SagaCopyFixture.copy.saga, read)
        }

    /**
     * The migration at row level: each column 1.0 wrote holds what it held, in every row of every table, a child's look
     * is not chosen, and the dad's `round` is still the pair Cool Dad's shades stay over (ADR-0131 §1).
     */
    @Test
    fun `given the 1-0 store, when this version opens it, then every row is as it was and no one's look changes`() =
        runTest {
            val file = storeFile(directory)
            fixture.copyTo(file)
            val before = raw(file) { store -> columnsOf1.mapValues { (table, columns) -> store.rows(table, columns) } }

            val test = TestStore(file)
            val profile = checkNotNull(test.store.profiles.fetchProfile())
            test.connection.database().close()

            val after = raw(file) { store -> columnsOf1.mapValues { (table, columns) -> store.rows(table, columns) } }
            assertEquals(before, after)
            assertTrue(before.values.all { it.isNotEmpty() })
            val looks = raw(file) { it.rows("child", listOf("hair", "hair_color", "accessory", "glasses")) }
            assertEquals(List(looks.size) { List(4) { "NULL" } }, looks)
            assertEquals(3, looks.size)
            assertTrue((profile.children + profile.removedChildren).all { it.look == ChildLook() })
            assertEquals(DadAppearance.Glasses.ROUND_UNDER_HEROS, profile.dadAppearance.glasses)
        }

    @Test
    fun `given the 1-0 store migrated, when comparing it with a new store, then their schemas and versions agree`() =
        runTest {
            val migrated = storeFile(directory)
            fixture.copyTo(migrated)
            val new = directory.resolve("new/DadSaga.db")
            for (file in listOf(migrated, new)) StoreConnection(file).database().close()

            val (theirs, ours) =
                listOf(migrated, new).map { file ->
                    raw(file) { store ->
                        Triple(
                            store.long("PRAGMA user_version"),
                            store.rows("room_master_table", listOf("identity_hash")),
                            columnsOf1.keys.associateWith { table ->
                                store
                                    .rows("pragma_table_info('$table')", listOf("name", "type", "\"notnull\"", "pk"))
                                    .toSet()
                            },
                        )
                    }
                }

            assertEquals(ours, theirs)
        }

    /** The migrated store is an ordinary one: a look chosen in it is kept, and the rest of the row with it. */
    @Test
    fun `given the 1-0 store, when a look is chosen for a child, then it is there at the next opening`() =
        runTest {
            val file = storeFile(directory)
            fixture.copyTo(file)
            val eleni = SagaCopyFixture.eleni
            val styled = eleni.copy(look = ChildLook(hair = ChildLook.Hair.AFRO, accessory = ChildLook.Accessory.OFF))
            val fields = setOf(ChildField.HAIR, ChildField.ACCESSORY)

            val first = TestStore(file)
            first.store.profiles.save(FamilyEdit(changed = listOf(ChildEdit(styled, fields))))
            first.connection.database().close()

            val children =
                LocalStore
                    .at(file)
                    .profiles
                    .fetchProfile()
                    ?.children
            assertEquals(listOf(styled, SagaCopyFixture.baby), children)
        }

    /** Every row of [table], each value as SQLite writes it out, in an order of their own. */
    private fun SQLiteConnection.rows(
        table: String,
        columns: List<String>,
    ): List<List<String>> =
        prepare(
            "SELECT ${columns.joinToString {
                "quote($it)"
            }} FROM $table ORDER BY ${columns.indices.joinToString { "${it + 1}" }}",
        ).use { statement ->
            buildList { while (statement.step()) add(columns.indices.map(statement::getText)) }
        }

    private companion object {
        /** Schema 1's tables and columns, by hand: what 1.0 wrote. */
        val columnsOf1 =
            mapOf(
                "profile" to
                    listOf(
                        "id",
                        "hero_class_id",
                        "skin_tone",
                        "hair",
                        "hair_color",
                        "beard",
                        "glasses",
                        "has_partner",
                        "held_title_id",
                        "seen_title_id",
                    ),
                "child" to listOf("id", "name", "birth_day", "gender", "skin_tone", "position", "is_removed"),
                "event" to
                    listOf("id", "author_id", "kind", "content_id", "child_id", "date_second", "date_nano", "note"),
                "event_photo" to listOf("event_id", "position", "photo_id"),
                "outfit" to listOf("skill", "choice"),
            )

        /** `shasum -a 256 DadSaga.db` of the file Android 1.0.0 (1)'s store code wrote. */
        const val STORE_SHA256 = "f5c9994e16d3a7f86336f73b1ab476847d2367b4cd5df8671a6b20a47c3e4b9c"
    }
}
